package com.framex.app.ui.screens.performance

import com.framex.app.gaming.AppInfo
import com.framex.app.gaming.ProtectionRole
import org.junit.Assert.assertEquals
import org.junit.Test

class AppSwitchStateTest {

    private val apps = listOf(
        AppInfo("a.one", "One"),
        AppInfo("b.two", "Two"),
        AppInfo("c.three", "Three"),
        AppInfo("d.sms", "Sms")
    )

    private fun state(sessionActive: Boolean, roleOverrides: Set<String> = emptySet()) = AppSwitchState(
        whitelist = setOf("a.one"),
        suspendedPackages = setOf("b.two"),
        protectedRoles = mapOf("d.sms" to ProtectionRole.SMS),
        roleOverrides = roleOverrides,
        sessionActive = sessionActive,
        rememberChoice = false
    )

    @Test
    fun outsideASessionTheSwitchesShowTheWhitelistAndRoleApps() {
        assertEquals(setOf("a.one", "d.sms"), state(sessionActive = false).keepRunning(apps))
    }

    @Test
    fun anOverriddenRoleAppIsNoLongerKept() {
        val kept = state(sessionActive = false, roleOverrides = setOf("d.sms")).keepRunning(apps)
        assertEquals(setOf("a.one"), kept)
    }

    @Test
    fun duringASessionTheSwitchesShowEveryAppThatIsStillRunning() {
        assertEquals(setOf("a.one", "c.three", "d.sms"), state(sessionActive = true).keepRunning(apps))
    }

    @Test
    fun suspendedCountOnlyCountsAppsInTheGivenList() {
        assertEquals(1, state(sessionActive = true).suspendedCount(apps))
        assertEquals(0, state(sessionActive = true).suspendedCount(apps.filter { it.packageName != "b.two" }))
    }
}
