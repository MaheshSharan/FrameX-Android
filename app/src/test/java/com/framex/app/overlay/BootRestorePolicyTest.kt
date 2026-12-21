package com.framex.app.overlay

import android.content.Intent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BootRestorePolicyTest {

    private fun restore(action: String?, wasRunning: Boolean = true, canDraw: Boolean = true, onBoot: Boolean = true) =
        shouldRestoreOverlay(action, wasRunning, canDraw, onBoot)

    @Test
    fun bootCompletedRestoresWhenOptedInAndWasRunning() {
        assertTrue(restore(Intent.ACTION_BOOT_COMPLETED))
    }

    @Test
    fun bootCompletedDoesNothingByDefault() {
        assertFalse(restore(Intent.ACTION_BOOT_COMPLETED, onBoot = false))
    }

    @Test
    fun packageReplacedRestoresAfterAppUpdateRegardlessOfBootSetting() {
        assertTrue(restore(Intent.ACTION_MY_PACKAGE_REPLACED, onBoot = false))
    }

    @Test
    fun lockedBootAndQuickBootAreIgnored() {
        assertFalse(restore("android.intent.action.LOCKED_BOOT_COMPLETED"))
        assertFalse(restore("android.intent.action.QUICKBOOT_POWERON"))
    }

    @Test
    fun doesNotRestoreWhenNotRunningBefore() {
        assertFalse(restore(Intent.ACTION_BOOT_COMPLETED, wasRunning = false))
    }

    @Test
    fun doesNotRestoreWithoutOverlayPermission() {
        assertFalse(restore(Intent.ACTION_BOOT_COMPLETED, canDraw = false))
    }

    @Test
    fun nullActionIsIgnored() {
        assertFalse(restore(null))
    }
}
