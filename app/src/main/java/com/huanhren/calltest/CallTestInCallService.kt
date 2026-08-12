package com.huanhren.calltest

import android.content.Intent
import android.telecom.Call
import android.telecom.InCallService

class CallTestInCallService : InCallService() {

    companion object {
        @Volatile
        var currentCall: Call? = null
            private set
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        currentCall = call
        launchInCallUi()
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        if (currentCall === call) {
            currentCall = calls.firstOrNull()
        }
    }

    private fun launchInCallUi() {
        startActivity(
            Intent(this, InCallActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
        )
    }
}
