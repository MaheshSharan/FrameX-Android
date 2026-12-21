package com.framex.app.gaming

import android.content.pm.ApplicationInfo
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SuspendedAppsRecoveryTest {

    @Test
    fun restoreOnlyWhileTheEngineIsIdle() {
        assertTrue(restoreAllowed(GamingModeState.Idle))
        assertFalse(restoreAllowed(GamingModeState.Active))
        assertFalse(restoreAllowed(GamingModeState.Enabling()))
        assertFalse(restoreAllowed(GamingModeState.Disabling))
        assertFalse(restoreAllowed(GamingModeState.Error("x")))
    }

    @Test
    fun scannerFlagCheck_readsTheSuspendedBit() {
        assertTrue(SuspendedAppsScanner.isSuspended(ApplicationInfo.FLAG_SUSPENDED or ApplicationInfo.FLAG_SYSTEM))
        assertFalse(SuspendedAppsScanner.isSuspended(ApplicationInfo.FLAG_SYSTEM))
    }
}
