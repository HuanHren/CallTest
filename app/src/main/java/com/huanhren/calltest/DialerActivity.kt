package com.huanhren.calltest

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.telecom.TelecomManager
import android.widget.Button
import android.widget.EditText
import android.widget.Toast

class DialerActivity : Activity() {

    companion object {
        private const val REQUEST_CALL_PHONE = 3001
    }

    private lateinit var numberInput: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dialer)

        numberInput = findViewById(R.id.dialNumberInput)
        numberInput.setText(intent?.data?.schemeSpecificPart.orEmpty())

        findViewById<Button>(R.id.placeCallButton).setOnClickListener {
            placeCall()
        }
    }

    private fun placeCall() {
        val number = numberInput.text.toString().trim()
        if (number.isBlank()) {
            toast("请输入号码")
            return
        }

        if (checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.CALL_PHONE), REQUEST_CALL_PHONE)
            toast("授权后再次点击拨号")
            return
        }

        runCatching {
            val telecomManager = checkNotNull(getSystemService(TelecomManager::class.java))
            telecomManager.placeCall(Uri.fromParts("tel", number, null), Bundle())
        }.onFailure {
            toast("拨号失败：${it.message.orEmpty()}")
        }
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
}
