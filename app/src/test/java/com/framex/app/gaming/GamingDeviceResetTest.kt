package com.framex.app.gaming

import com.framex.app.gaming.catalog.GamingCommandRestorer
import com.framex.app.gaming.catalog.ResolveContextFactory
import com.framex.app.privilege.FakePrivilegeBackend
import com.framex.app.privilege.PrivilegeManager
import com.framex.app.privilege.PrivilegeMode
import com.framex.app.privilege.PrivilegedOutcome
import com.framex.app.privilege.SuspendOutcome
import com.framex.app.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class GamingDeviceResetTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val settings = SettingsRepository.inMemory()
    private val shizuku = FakePrivilegeBackend(PrivilegeMode.SHIZUKU)
    private val manager = PrivilegeManager(settings, shizuku, FakePrivilegeBackend(PrivilegeMode.ROOT), scope)
        .also { it.start() }

    @After
    fun tearDown() {
        scope.cancel()
    }

    private fun reset(scanner: SuspendedAppsScanner) = GamingDeviceReset(
        manager,
        settings,
        GamingCommandRestorer(manager, settings),
        GamingSuspendPipeline(manager, scanner),
        ResolveContextFactory { 120 }
    )

    @Test
    fun legacyCleanup_neverRunsWhenBaselinesAreRecorded() = runBlocking {
        settings.setGamingBaselines(mapOf("settings:system:peak_refresh_rate" to "120.0"))

        val ran = mutableListOf<String>()
        shizuku.handler = { ran += it; PrivilegedOutcome.Success("") }

        reset(QueuedScanner(emptySet())).performLegacyCleanupIfNeeded()

        assertEquals(emptyList<String>(), ran.filter { "settings delete" in it })
        assertEquals(false, settings.needsLegacySettingsCleanup())
    }

    @Test
    fun resetRightAfterASessionWasRestored_neverGuesses() = runBlocking {
        val ran = mutableListOf<String>()
        shizuku.handler = { ran += it; PrivilegedOutcome.Success("") }

        val outcome = reset(QueuedScanner(emptySet()))
            .resetToDeviceDefaults(forceReset = true, sessionRestored = true)

        assertEquals(false, outcome.usedLegacyFallback)
        assertEquals(emptyList<String>(), ran.filter { "settings delete" in it })
    }

    @Test
    fun appsThatStaySuspended_remainInTheRecord() = runBlocking {
        settings.setGamingAffectedPackages(setOf("a.b", "c.d"))
        shizuku.suspendHandler = { pkgs, _ -> SuspendOutcome(emptyList(), pkgs.size) }

        reset(QueuedScanner(setOf("c.d"))).resetToDeviceDefaults(forceReset = true)

        assertEquals(setOf("c.d"), settings.getGamingAffectedPackages())
    }

    @Test
    fun everyAppRestored_clearsTheRecord() = runBlocking {
        settings.setGamingAffectedPackages(setOf("a.b"))
        shizuku.suspendHandler = { pkgs, _ -> SuspendOutcome(emptyList(), pkgs.size) }

        reset(QueuedScanner(emptySet())).resetToDeviceDefaults(forceReset = true)

        assertEquals(emptySet<String>(), settings.getGamingAffectedPackages())
    }
}
