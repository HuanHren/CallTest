package com.example.callloggenerator.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

interface PinRepository {
    fun hasPin(): Boolean
    fun setPin(pin: CharArray)
    fun verify(pin: CharArray): Boolean
}

interface PinValueStore {
    fun get(key: String): String?
    fun put(values: Map<String, String>)
}

interface SecretProtector {
    fun encrypt(value: ByteArray): ProtectedValue
    fun decrypt(value: ProtectedValue): ByteArray
}

data class ProtectedValue(val ciphertext: ByteArray, val iv: ByteArray)

class PinHasher(private val iterations: Int = DEFAULT_ITERATIONS) {
    fun derive(pin: CharArray, salt: ByteArray): ByteArray =
        PBEKeySpec(pin, salt, iterations, KEY_BITS).let { spec ->
            try {
                SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            } finally {
                spec.clearPassword()
            }
        }

    companion object {
        const val DEFAULT_ITERATIONS = 210_000
        const val KEY_BITS = 256
    }
}

class SecurePinRepository(
    private val store: PinValueStore,
    private val protector: SecretProtector,
    private val hasher: PinHasher = PinHasher(),
    private val randomBytes: (Int) -> ByteArray = { size ->
        ByteArray(size).also(SecureRandom()::nextBytes)
    }
) : PinRepository {
    override fun hasPin(): Boolean = listOf(KEY_SALT, KEY_CIPHER, KEY_IV).all { store.get(it) != null }

    override fun setPin(pin: CharArray) {
        require(pin.size == 6 && pin.all(Char::isDigit)) { "PIN 必须为 6 位数字" }
        val salt = randomBytes(SALT_BYTES)
        val derived = try { hasher.derive(pin, salt) } finally { pin.fill('\u0000') }
        val protected = try { protector.encrypt(derived) } finally { derived.fill(0) }
        store.put(
            mapOf(
                KEY_SALT to salt.encode(),
                KEY_CIPHER to protected.ciphertext.encode(),
                KEY_IV to protected.iv.encode()
            )
        )
    }

    override fun verify(pin: CharArray): Boolean {
        return try {
            val salt = store.get(KEY_SALT)?.decode() ?: return false
            val encrypted = store.get(KEY_CIPHER)?.decode() ?: return false
            val iv = store.get(KEY_IV)?.decode() ?: return false
            val expected = protector.decrypt(ProtectedValue(encrypted, iv))
            val actual = try { hasher.derive(pin, salt) } finally { pin.fill('\u0000') }
            try { MessageDigest.isEqual(expected, actual) }
            finally { expected.fill(0); actual.fill(0) }
        } catch (_: Exception) {
            pin.fill('\u0000')
            false
        }
    }

    private fun ByteArray.encode() = Base64.getEncoder().encodeToString(this)
    private fun String.decode() = Base64.getDecoder().decode(this)

    private companion object {
        const val SALT_BYTES = 16
        const val KEY_SALT = "pin_salt"
        const val KEY_CIPHER = "pin_ciphertext"
        const val KEY_IV = "pin_iv"
    }
}

class AndroidPinValueStore(context: Context) : PinValueStore {
    private val preferences = context.getSharedPreferences("privacy_credentials", Context.MODE_PRIVATE)
    override fun get(key: String): String? = preferences.getString(key, null)
    override fun put(values: Map<String, String>) {
        preferences.edit().apply { values.forEach(::putString) }.commit()
    }
}

class AndroidKeystoreProtector : SecretProtector {
    override fun encrypt(value: ByteArray): ProtectedValue {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        return ProtectedValue(cipher.doFinal(value), cipher.iv)
    }

    override fun decrypt(value: ProtectedValue): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, value.iv))
        return cipher.doFinal(value.ciphertext)
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE).run {
            init(
                KeyGenParameterSpec.Builder(
                    ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
            generateKey()
        }
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "call_log_generator_privacy_pin_v1"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
