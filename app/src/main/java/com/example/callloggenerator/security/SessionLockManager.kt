package com.example.callloggenerator.security

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class SessionLockState { LOCKED, UNLOCKED }

class SessionLockManager(
    private val clockMillis: () -> Long = System::currentTimeMillis,
    initialTimeoutMillis: Long = DEFAULT_TIMEOUT_MILLIS
) {
    private val mutableState = MutableStateFlow(SessionLockState.LOCKED)
    val state: StateFlow<SessionLockState> = mutableState.asStateFlow()
    var timeoutMillis: Long = initialTimeoutMillis
        private set
    private var backgroundAt: Long? = null

    fun unlock() {
        backgroundAt = null
        mutableState.value = SessionLockState.UNLOCKED
    }

    fun lock() {
        backgroundAt = null
        mutableState.value = SessionLockState.LOCKED
    }

    fun setTimeout(value: Long) {
        require(value in ALLOWED_TIMEOUTS) { "不支持的自动锁定时长" }
        timeoutMillis = value
    }

    fun onBackground() {
        if (state.value == SessionLockState.UNLOCKED) {
            backgroundAt = clockMillis()
            if (timeoutMillis == 0L) lock()
        }
    }

    fun onForeground() {
        val leftAt = backgroundAt ?: return
        backgroundAt = null
        if (clockMillis() - leftAt >= timeoutMillis) lock()
    }

    companion object {
        const val DEFAULT_TIMEOUT_MILLIS = 30_000L
        val ALLOWED_TIMEOUTS = setOf(0L, 30_000L, 60_000L, 300_000L)
    }
}

class PrivacyPreferences(context: Context) {
    private val preferences = context.getSharedPreferences("privacy_settings", Context.MODE_PRIVATE)
    var lockTimeoutMillis: Long
        get() = preferences.getLong("lock_timeout", SessionLockManager.DEFAULT_TIMEOUT_MILLIS)
        set(value) { preferences.edit().putLong("lock_timeout", value).apply() }
    var blockScreenshots: Boolean
        get() = preferences.getBoolean("block_screenshots", true)
        set(value) { preferences.edit().putBoolean("block_screenshots", value).apply() }
}
