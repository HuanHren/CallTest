package com.huanhren.calltest

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.telecom.Call
import android.telecom.VideoProfile
import android.widget.Button
import android.widget.TextView

class InCallActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var numberText: TextView
    private lateinit var stateText: TextView
    private lateinit var answerButton: Button
    private lateinit var rejectButton: Button
    private lateinit var hangupButton: Button

    private val refreshRunnable = object : Runnable {
        override fun run() {
            renderCall()
            handler.postDelayed(this, 500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_in_call)

        numberText = findViewById(R.id.inCallNumberText)
        stateText = findViewById(R.id.inCallStateText)
        answerButton = findViewById(R.id.answerButton)
        rejectButton = findViewById(R.id.rejectButton)
        hangupButton = findViewById(R.id.hangupButton)

        answerButton.setOnClickListener {
            CallTestInCallService.currentCall?.answer(VideoProfile.STATE_AUDIO_ONLY)
        }
        rejectButton.setOnClickListener {
            CallTestInCallService.currentCall?.reject(false, null)
        }
        hangupButton.setOnClickListener {
            CallTestInCallService.currentCall?.disconnect()
        }
    }

    override fun onResume() {
        super.onResume()
        handler.post(refreshRunnable)
    }

    override fun onPause() {
        handler.removeCallbacks(refreshRunnable)
        super.onPause()
    }

    private fun renderCall() {
        val call = CallTestInCallService.currentCall
        if (call == null) {
            finish()
            return
        }

        val state = call.state
        numberText.text = call.details.handle?.schemeSpecificPart ?: "未知号码"
        stateText.text = stateLabel(state)
        answerButton.isEnabled = state == Call.STATE_RINGING
        rejectButton.isEnabled = state == Call.STATE_RINGING
        hangupButton.isEnabled = state != Call.STATE_DISCONNECTED
    }

    private fun stateLabel(state: Int): String = when (state) {
        Call.STATE_NEW -> "准备中"
        Call.STATE_CONNECTING -> "正在连接"
        Call.STATE_DIALING -> "正在拨号"
        Call.STATE_RINGING -> "来电"
        Call.STATE_ACTIVE -> "通话中"
        Call.STATE_HOLDING -> "保持中"
        Call.STATE_DISCONNECTED -> "已结束"
        Call.STATE_DISCONNECTING -> "正在结束"
        else -> "状态 $state"
    }
}
