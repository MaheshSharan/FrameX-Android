package com.framex.app.gaming

import android.app.Notification
import android.app.NotificationManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GamingPoliciesTest {

    private val priority = NotificationManager.INTERRUPTION_FILTER_PRIORITY
    private val none = NotificationManager.INTERRUPTION_FILTER_NONE

    @Test
    fun dnd_restoresTheSavedFilter_whileStillOnPriority() {
        assertEquals(none, GamingDnd.restoreTarget(saved = none, current = priority))
    }

    @Test
    fun dnd_doesNothing_whenNothingWasSaved() {
        assertNull(GamingDnd.restoreTarget(saved = null, current = priority))
    }

    @Test
    fun dnd_keepsAFilterTheUserChangedDuringTheSession() {
        assertNull(GamingDnd.restoreTarget(saved = NotificationManager.INTERRUPTION_FILTER_ALL, current = none))
    }

    @Test
    fun dnd_onlyTightensAFilterThatLetsEverythingThrough() {
        assertTrue(GamingDnd.shouldTighten(NotificationManager.INTERRUPTION_FILTER_ALL))
        assertFalse(GamingDnd.shouldTighten(priority))
        assertFalse(GamingDnd.shouldTighten(NotificationManager.INTERRUPTION_FILTER_ALARMS))
        assertFalse(GamingDnd.shouldTighten(none))
    }

    @Test
    fun dnd_rejectsAnUnknownFilter() {
        assertFalse(GamingDnd.isRestorable(NotificationManager.INTERRUPTION_FILTER_UNKNOWN))
        assertNull(GamingDnd.restoreTarget(saved = NotificationManager.INTERRUPTION_FILTER_UNKNOWN, current = priority))
        assertTrue(GamingDnd.isRestorable(NotificationManager.INTERRUPTION_FILTER_ALARMS))
    }

    @Test
    fun notifications_ownCallAlarmNavigationMediaAndOngoingStay() {
        val own = "com.framex.app"
        assertTrue(keepNotificationDuringGaming(own, own, null, 0))
        listOf(
            Notification.CATEGORY_CALL, Notification.CATEGORY_ALARM, Notification.CATEGORY_NAVIGATION,
            Notification.CATEGORY_TRANSPORT, Notification.CATEGORY_PROGRESS
        ).forEach { assertTrue(keepNotificationDuringGaming("a.b", own, it, 0)) }
        assertTrue(keepNotificationDuringGaming("a.b", own, null, Notification.FLAG_ONGOING_EVENT))
        assertTrue(keepNotificationDuringGaming("a.b", own, null, Notification.FLAG_FOREGROUND_SERVICE))
    }

    @Test
    fun notifications_ordinaryMessagesAreCleared() {
        assertFalse(keepNotificationDuringGaming("a.b", "com.framex.app", Notification.CATEGORY_MESSAGE, 0))
        assertFalse(keepNotificationDuringGaming("a.b", "com.framex.app", null, 0))
    }

    @Test
    fun ramBoost_readsPackagesFromProcessList() {
        val ps = """
            NAME
            com.tencent.uc
            com.whatsapp:service
            system_server
            com.whatsapp
            com.chrome:sandboxed_process0:org.chromium.content.app.SandboxedProcessService0
        """.trimIndent()
        assertEquals(
            setOf("com.tencent.uc", "com.whatsapp", "com.chrome"),
            RamBooster.parseRunningPackages(ps)
        )
        assertEquals(emptySet<String>(), RamBooster.parseRunningPackages(""))
    }

    @Test
    fun ramBoost_closesOnlyRunningAppsThatAreNotKept() {
        val installed = listOf("a.game", "b.chat", "c.idle", "d.keep", "e.role")
        val closable = RamBooster.closableApps(
            installed = installed,
            keep = setOf("d.keep", "e.role", "a.game"),
            running = setOf("a.game", "b.chat", "d.keep", "e.role", "system.only")
        )
        assertEquals(listOf("b.chat"), closable)
    }

    @Test
    fun ramBoost_neverPassesAnUnsafeNameToTheShell() {
        assertEquals(emptyList<String>(), RamBooster.closableApps(listOf("a.b; reboot"), emptySet(), setOf("a.b; reboot")))
    }
}
