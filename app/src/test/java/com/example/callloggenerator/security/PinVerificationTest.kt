package com.example.callloggenerator.security

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinVerificationTest {
    private val store = MemoryPinStore()
    private val repository = SecurePinRepository(
        store = store,
        protector = XorProtector(),
        hasher = PinHasher(iterations = 1_000),
        randomBytes = { size -> ByteArray(size) { index -> (index + 1).toByte() } }
    )

    @Test fun correctPinVerifies() {
        repository.setPin("123456".toCharArray())
        assertTrue(repository.verify("123456".toCharArray()))
    }

    @Test fun wrongPinFails() {
        repository.setPin("123456".toCharArray())
        assertFalse(repository.verify("654321".toCharArray()))
    }

    @Test fun pinIsNotStoredInPlaintext() {
        repository.setPin("123456".toCharArray())
        val persisted = store.values.values.joinToString("|")
        assertFalse(persisted.contains("123456"))
        assertFalse(persisted.toByteArray().containsSequence("123456".toByteArray()))
    }
}

private class MemoryPinStore : PinValueStore {
    val values = mutableMapOf<String, String>()
    override fun get(key: String): String? = values[key]
    override fun put(values: Map<String, String>) { this.values.putAll(values) }
}

private class XorProtector : SecretProtector {
    override fun encrypt(value: ByteArray): ProtectedValue =
        ProtectedValue(value.map { (it.toInt() xor 0x5A).toByte() }.toByteArray(), byteArrayOf(1))
    override fun decrypt(value: ProtectedValue): ByteArray =
        value.ciphertext.map { (it.toInt() xor 0x5A).toByte() }.toByteArray()
}

private fun ByteArray.containsSequence(sequence: ByteArray): Boolean =
    indices.any { start -> start + sequence.size <= size && sequence.indices.all { this[start + it] == sequence[it] } }
