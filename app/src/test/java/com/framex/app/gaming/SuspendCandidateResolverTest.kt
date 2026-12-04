package com.framex.app.gaming

import android.content.pm.ApplicationInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SuspendCandidateResolverTest {

    private val appUid = 10_123
    private val systemUid = 1_000

    @Test
    fun userInstalledAppIsAlwaysAUserApp() {
        val kind = SuspendCandidateResolver.classify(flags = 0, uid = appUid, isLaunchable = false)
        assertEquals(AppKind.USER, kind)
    }

    @Test
    fun launchableSystemAppIsOfferedToTheOemToggle() {
        val kind = SuspendCandidateResolver.classify(ApplicationInfo.FLAG_SYSTEM, appUid, isLaunchable = true)
        assertEquals(AppKind.SYSTEM_LAUNCHABLE, kind)
    }

    @Test
    fun updatedSystemAppCountsAsSystem() {
        val kind = SuspendCandidateResolver.classify(
            ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP,
            appUid,
            isLaunchable = true
        )
        assertEquals(AppKind.SYSTEM_LAUNCHABLE, kind)
    }

    @Test
    fun systemAppWithoutLauncherIconIsNeverTouched() {
        val kind = SuspendCandidateResolver.classify(ApplicationInfo.FLAG_SYSTEM, appUid, isLaunchable = false)
        assertEquals(AppKind.OTHER, kind)
    }

    @Test
    fun persistentSystemAppIsNeverTouched() {
        val flags = ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_PERSISTENT
        assertEquals(AppKind.OTHER, SuspendCandidateResolver.classify(flags, appUid, isLaunchable = true))
    }

    @Test
    fun systemUidAppIsNeverTouchedEvenWithLauncherIcon() {
        val kind = SuspendCandidateResolver.classify(ApplicationInfo.FLAG_SYSTEM, systemUid, isLaunchable = true)
        assertEquals(AppKind.OTHER, kind)
    }

    @Test
    fun systemAppsOnlyBecomeEligibleWithTheOemToggle() {
        assertTrue(SuspendCandidateResolver.isEligible(AppKind.USER, includeSystemApps = false))
        assertFalse(SuspendCandidateResolver.isEligible(AppKind.SYSTEM_LAUNCHABLE, includeSystemApps = false))
        assertTrue(SuspendCandidateResolver.isEligible(AppKind.SYSTEM_LAUNCHABLE, includeSystemApps = true))
        assertFalse(SuspendCandidateResolver.isEligible(AppKind.OTHER, includeSystemApps = true))
    }
}
