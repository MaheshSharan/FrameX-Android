package com.framex.app.gaming

import com.framex.app.gaming.catalog.GamingCommandRestorer
import com.framex.app.gaming.catalog.ResolveContextFactory
import com.framex.app.privilege.FakePrivilegeBackend
import com.framex.app.privilege.PrivilegeManager
import com.framex.app.privilege.PrivilegeMode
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
