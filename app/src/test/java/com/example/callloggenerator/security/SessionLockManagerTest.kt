package com.example.callloggenerator.security

import org.junit.Assert.assertEquals
import org.junit.Test

class SessionLockManagerTest {
    private var now = 1_000L
    private val manager = SessionLockManager(clockMillis = { now }, initialTimeoutMillis = 30_000)

    @Test fun coldStartIsLocked() {
        assertEquals(SessionLockState.LOCKED, manager.state.value)
    }

    @Test fun successfulAuthenticationUnlocks() {
        manager.unlock()
        assertEquals(SessionLockState.UNLOCKED, manager.state.value)
    }

    @Test fun manualLockLocksImmediately() {
        manager.unlock()
        manager.lock()
        assertEquals(SessionLockState.LOCKED, manager.state.value)
    }

    @Test fun timeoutLocksButShortBackgroundDoesNot() {
        manager.unlock()
        manager.onBackground()
        now += 29_999
        manager.onForeground()
        assertEquals(SessionLockState.UNLOCKED, manager.state.value)
        manager.onBackground()
        now += 30_000
        manager.onForeground()
        assertEquals(SessionLockState.LOCKED, manager.state.value)
    }

    @Test fun immediateTimeoutLocksOnBackground() {
        manager.setTimeout(0)
        manager.unlock()
        manager.onBackground()
        assertEquals(SessionLockState.LOCKED, manager.state.value)
    }
}
