package com.framex.app.testing

import com.framex.app.gaming.AppRoleResolver
import com.framex.app.gaming.BackgroundAppSuspender
import com.framex.app.gaming.GamingDeviceReset
import com.framex.app.gaming.GamingModeEngine
import com.framex.app.gaming.GamingSuspendPipeline
import com.framex.app.gaming.QueuedScanner
import com.framex.app.gaming.SuspendCandidateResolver
import com.framex.app.gaming.SuspendedAppsScanner
import com.framex.app.gaming.SystemAuditLogRepository
import com.framex.app.gaming.catalog.GamingCommandExecutor
import com.framex.app.gaming.catalog.GamingCommandRestorer
import com.framex.app.gaming.catalog.ResolveContextFactory
import com.framex.app.gaming.ledger.ExecutionLedger
import com.framex.app.gaming.ledger.LedgerExecutor
import com.framex.app.privilege.DeviceCapabilityProbe
import com.framex.app.privilege.FakePrivilegeBackend
import com.framex.app.privilege.PrivilegeManager
import com.framex.app.privilege.PrivilegeMode
import com.framex.app.privilege.root.RootShell
import com.framex.app.repository.SettingsRepository
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking

/**
 * The real gaming stack over a [StubDevice]. [seed] is what the device holds before the
 * capability probe runs; a setting that is absent there reads as unsupported. Every optional
 * switch starts off, so a test turns on exactly what it exercises.
 */
internal class GamingHarness(
    root: File,
    seed: Map<String, String>,
    scanner: SuspendedAppsScanner = QueuedScanner(emptySet())
) : AutoCloseable {

    val device = StubDevice(root).also { device -> seed.forEach { (key, value) -> device.put(key, value) } }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val shell = RootShell(listOf(device.command), scope, expectedUid = TestShell.uid(device.command))
    val backend = ShellPrivilegeBackend(shell)

    val settings = SettingsRepository.inMemory().apply {
        setRamCachePreTrimEnabled(false)
        setDisableThermalThrottling(false)
        setCpuPriorityLock(false)
        setNetworkFirewall(false)
        setDisablePhantomProcKiller(false)
        setFixedPerformanceMode(false)
        setRefreshRateLock(false)
        setTouchBoost(false)
    }
    val manager = PrivilegeManager(settings, backend, FakePrivilegeBackend(PrivilegeMode.ROOT), scope)
        .also { it.start() }
    val restorer = GamingCommandRestorer(manager, settings)
    val ledger = ExecutionLedger()
    private val auditLog = SystemAuditLogRepository(settings)
    private val ledgerExecutor = LedgerExecutor(manager, ledger, auditLog)
    private val probe = DeviceCapabilityProbe(manager, settings)
    val executor = GamingCommandExecutor(ledgerExecutor, restorer, probe, settings)
    val deviceReset = GamingDeviceReset(manager, settings)

    val engine: GamingModeEngine

    init {
        runBlocking { probe.awaitFirstProbe() }
        device.clearCalls()
        val context = TestContext(root)
        val resolver = SuspendCandidateResolver(AppRoleResolver())
        engine = GamingModeEngine(
            context, manager, executor, restorer, deviceReset, settings, resolver,
            GamingSuspendPipeline(manager, scanner),
            BackgroundAppSuspender(context, resolver, manager, settings, scanner, auditLog),
            ledger, ledgerExecutor, auditLog,
            ResolveContextFactory(refreshRateHz = { REFRESH_HZ })
        )
    }

    override fun close() {
        runBlocking { shell.close() }
        scope.cancel()
    }

    companion object {
        const val REFRESH_HZ = 120
        const val PEAK = "system.peak_refresh_rate"
        const val MIN = "system.min_refresh_rate"
        const val TOUCH = "system.touch_response_speed"
        const val PHANTOM = "global.settings_enable_monitor_phantom_procs"
        const val DISPLAY_MODE = "secure.user_preferred_display_mode_id"
    }
}
