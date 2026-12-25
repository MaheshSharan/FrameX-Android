package com.framex.app.metrics

import android.os.SystemClock
import com.framex.app.gaming.LogStatus
import com.framex.app.gaming.SystemAuditLogRepository
import com.framex.app.metrics.monitors.BatteryMonitor
import com.framex.app.metrics.monitors.CpuMonitor
import com.framex.app.metrics.monitors.FpsMonitor
import com.framex.app.metrics.monitors.NetworkMonitor
import com.framex.app.metrics.monitors.PingMonitor
import com.framex.app.metrics.monitors.RamMonitor
import com.framex.app.metrics.monitors.ThermalMonitor
import com.framex.app.metrics.monitors.TopProcessMonitor
import com.framex.app.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MetricsEngine @Inject constructor(
    private val fpsMonitor: FpsMonitor,
    private val cpuMonitor: CpuMonitor,
    private val ramMonitor: RamMonitor,
    private val networkMonitor: NetworkMonitor,
    private val batteryMonitor: BatteryMonitor,
    private val thermalMonitor: ThermalMonitor,
    private val pingMonitor: PingMonitor,
    private val topProcessMonitor: TopProcessMonitor,
    private val settingsRepository: SettingsRepository,
    private val auditLogRepository: SystemAuditLogRepository,
    private val screenState: ScreenState
) {
    private val _metricsState = MutableStateFlow(MetricsState())
    val metricsState: StateFlow<MetricsState> = _metricsState.asStateFlow()

    private val _fpsHistory = MutableStateFlow<List<Int>>(emptyList())
    val fpsHistory: StateFlow<List<Int>> = _fpsHistory.asStateFlow()

    data class MetricsSnapshot(val timestampMs: Long, val state: MetricsState)
    private val _snapshotHistory = MutableStateFlow<List<MetricsSnapshot>>(emptyList())
    val snapshotHistory: StateFlow<List<MetricsSnapshot>> = _snapshotHistory.asStateFlow()

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val moduleJobs = ConcurrentHashMap<String, Job>()
    private var batteryJobWithPower = false
    private var snapshotTickJob: Job? = null
    private var firstFpsLogged = false
    private var lastThermalStatus = NO_THERMAL_STATUS
    private var sessionStartTimeMs: Long = SystemClock.elapsedRealtime()

    private val fpsRing = ArrayDeque<Int>(MAX_FPS_HISTORY_SIZE + 1)
    private val snapshotRing = ArrayDeque<MetricsSnapshot>(MAX_SNAPSHOTS + 1)
    private val ringLock = Any()

    // Tracks whether the floating overlay window is actively visible on screen.
    // Prevents polling overlay modules when the overlay service is stopped/hidden.
    private val _isOverlayActive = MutableStateFlow(false)

    private val screenOverrideRequests = MutableStateFlow<Map<String, Set<String>>>(emptyMap())

    fun setOverlayActive(active: Boolean) {
        _isOverlayActive.value = active
    }

    private val overlayView = MutableStateFlow(OverlayView())

    fun setOverlayHidden(hidden: Boolean) {
        overlayView.update { it.copy(hidden = hidden) }
    }

    fun setOverlayCollapsed(collapsed: Boolean) {
        overlayView.update { it.copy(collapsed = collapsed) }
    }

    fun resetSessionTimer() {
        sessionStartTimeMs = SystemClock.elapsedRealtime()
        _metricsState.update { it.copy(sessionElapsedSec = 0L) }
    }

    private fun getCurrentFormattedTime(): String {
        val now = LocalTime.now()
        return String.format(Locale.US, "%02d:%02d", now.hour, now.minute)
    }

    /**
     * Request that [modules] poll while a screen or recording session is active,
     * under [requesterKey] so independent callers never clobber one another.
     */
    fun setScreenOverrideModules(modules: Set<String>, requesterKey: String = "default") {
        screenOverrideRequests.update { requests ->
            if (modules.isEmpty()) requests - requesterKey else requests + (requesterKey to modules)
        }
    }

    init {
        engineScope.launch {
            val overlay = combine(
                _isOverlayActive,
                settingsRepository.enabledModules,
                settingsRepository.moduleOrder,
                overlayView,
                settingsRepository.batterySaver
            ) { active, enabled, order, view, saver ->
                if (active) overlayModules(enabled, order, view, saver) else emptySet()
            }
            combine(
                screenState.isOn,
                overlay,
                screenOverrideRequests,
                combine(
                    settingsRepository.isGamingModeActiveFlow,
                    settingsRepository.batterySaver
                ) { gaming, saver -> gaming && !saver },
                ::activeModules
            )
                .distinctUntilChanged()
                .collect { enabled ->
                    updateActiveCollectors(enabled)
                }
        }
    }

    private suspend fun updateActiveCollectors(enabled: Set<String>) {
        toggleModule(MODULE_FPS, enabled) { collectFps() }
        updateCpuCollector(enabled)
        toggleModule(MODULE_RAM, enabled) { collectRam() }
        toggleModule(MODULE_NET, enabled) { collectNetwork() }
        updateBatteryCollector(enabled)
        toggleModule(MODULE_THERMAL, enabled) { collectThermal() }
        toggleModule(MODULE_PING, enabled) { collectPing() }
        toggleModule(MODULE_TOP_PROCESS, enabled) { collectTopProcess() }
        updateSnapshotTicker(enabled.isNotEmpty())
    }

    private suspend fun collectFps() {
        fpsMonitor.fpsState.collect { state ->
            _metricsState.update {
                it.copy(
                    fps = state.fps,
                    jankyFrames = state.jankyFrames,
                    totalFrames = state.totalFrames,
                    frameTimeMs = state.maxFrameTimeMs,
                    fpsReadStatus = state.readStatus
                )
            }
            if (!firstFpsLogged && state.fps > 0) {
                firstFpsLogged = true
                auditLogRepository.addLog(
                    "Telemetry: FPS Polling Active",
                    "SurfaceFlinger stream initialized (first reading: ${state.fps} FPS)",
                    LogStatus.SUCCESS
                )
            }
            val updatedHistory = synchronized(ringLock) {
                fpsRing.addLast(state.fps)
                if (fpsRing.size > MAX_FPS_HISTORY_SIZE) fpsRing.removeFirst()
                ArrayList(fpsRing)
            }
            _fpsHistory.value = updatedHistory
        }
    }

    /** CPU frequency and cluster readings share one telemetry read, so they share one job. */
    private suspend fun updateCpuCollector(enabled: Set<String>) {
        if (MODULE_CPU in enabled || MODULE_CPU_CLUSTER in enabled) {
            if (moduleJobs[CPU_JOB]?.isActive == true) return
            moduleJobs[CPU_JOB] = engineScope.launch {
                cpuMonitor.cpuSnapshot.collect { snap ->
                    _metricsState.update {
                        it.copy(
                            cpuMhz = snap.peakMhz,
                            cpuPercentage = snap.totalUsagePercent,
                            cpuClusterEffMhz = snap.effMhz,
                            cpuClusterPerfMhz = snap.perfMhz,
                            cpuClusterUltraMhz = snap.ultraMhz,
                            cpuClusters = snap.clusters,
                            cpuReadStatus = snap.readStatus
                        )
                    }
                }
            }
        } else {
            moduleJobs.remove(CPU_JOB)?.cancelAndJoin()
            _metricsState.update {
                it.copy(
                    cpuMhz = 0,
                    cpuPercentage = null,
                    cpuClusterEffMhz = null,
                    cpuClusterPerfMhz = null,
                    cpuClusterUltraMhz = null,
                    cpuClusters = emptyList(),
                    cpuReadStatus = MetricReadStatus.Loading
                )
            }
        }
    }

    private suspend fun collectRam() {
        ramMonitor.ramUsage.collect { ram ->
            _metricsState.update { it.copy(ramUsedGb = ram.usedGb, ramTotalGb = ram.totalGb) }
        }
    }

    private suspend fun collectNetwork() {
        networkMonitor.networkSpeed.collect { net ->
            _metricsState.update {
                it.copy(networkRxKbps = net.rxSpeedKbps, networkTxKbps = net.txSpeedKbps)
            }
        }
    }

    private suspend fun collectThermal() {
        thermalMonitor.thermalState.collect { t ->
            // Read before the update: the update block may run more than once.
            val batteryActive = moduleJobs[BATTERY_JOB]?.isActive == true
            _metricsState.update {
                it.copy(
                    thermalCpuC = t.cpuC,
                    thermalGpuC = t.gpuC,
                    thermalNpuC = t.npuC,
                    thermalSkinC = t.skinC,
                    thermalStatus = t.status,
                    thermalReadStatus = t.readStatus,
                    hasThermalCpu = t.hasCpu,
                    hasThermalGpu = t.hasGpu,
                    hasThermalNpu = t.hasNpu,
                    hasThermalSkin = t.hasSkin,
                    hasThermalBattery = t.hasBattery,
                    thermalBatteryC = t.batteryC,
                    batteryTempC = if (batteryActive) {
                        resolveBatteryTempC(it.batteryTempC, t.batteryC)
                    } else {
                        it.batteryTempC
                    },
                    isThrottling = t.isThrottling
                )
            }
            if (t.status != lastThermalStatus) {
                val previous = lastThermalStatus
                lastThermalStatus = t.status
                logThermalStatus(t, previous)
            }
        }
    }

    /** Logs a status change; "restored" is only news after a throttling status. */
    private fun logThermalStatus(t: ThermalMonitor.ThermalState, previous: Int) {
        if (t.status >= 1) {
            auditLogRepository.addLog(
                "Thermal Alert",
                "${t.statusLabel} (CPU: ${t.cpuC}°C, GPU: ${t.gpuC}°C, Skin: ${t.skinC}°C)",
                LogStatus.FAILED
            )
        } else if (previous >= 1) {
            auditLogRepository.addLog(
                "Thermal Status",
                "Normal operating temperature restored",
                LogStatus.SUCCESS
            )
        }
    }

    private suspend fun collectPing() {
        pingMonitor.ping.collect { p ->
            _metricsState.update { it.copy(pingMs = p.pingMs, pingReadStatus = p.readStatus) }
        }
    }

    private suspend fun collectTopProcess() {
        topProcessMonitor.topProcess.collect { top ->
            val ok = top.readStatus == MetricReadStatus.Ok
            _metricsState.update {
                it.copy(
                    topProcessName = if (ok) top.name else null,
                    topProcessCpuPercent = top.cpuPercent,
                    topProcesses = if (ok) top.topProcesses else emptyList(),
                    topProcessReadStatus = top.readStatus
                )
            }
        }
    }

    /** Keeps the clock, session timer and snapshot timeline running only while a consumer is active. */
    private fun updateSnapshotTicker(hasConsumers: Boolean) {
        if (!hasConsumers) {
            snapshotTickJob?.cancel()
            snapshotTickJob = null
            return
        }
        if (snapshotTickJob?.isActive == true) return
        snapshotTickJob = engineScope.launch {
            while (true) {
                val elapsed = (SystemClock.elapsedRealtime() - sessionStartTimeMs) / 1000L
                val timeStr = getCurrentFormattedTime()
                val current = _metricsState.updateAndGet {
                    it.copy(currentTime = timeStr, sessionElapsedSec = elapsed.coerceAtLeast(0L))
                }
                // The ring always grows, but the full copy is only made while someone collects
                // the history; a collector that starts between ticks sees it on the next tick.
                val snapList = synchronized(ringLock) {
                    snapshotRing.addLast(MetricsSnapshot(System.currentTimeMillis(), current))
                    if (snapshotRing.size > MAX_SNAPSHOTS) snapshotRing.removeFirst()
                    if (_snapshotHistory.subscriptionCount.value > 0) ArrayList(snapshotRing) else null
                }
                if (snapList != null) _snapshotHistory.value = snapList
                delay(1000L)
            }
        }
    }

    /**
     * Battery sampling runs only while a consumer needs it: an overlay showing a battery module,
     * a screen that asked for it, or a recording session. Power is a costlier read, so the job
     * restarts without it when no consumer shows power.
     */
    private suspend fun updateBatteryCollector(enabled: Set<String>) {
        val needsBattery = MODULE_TEMP in enabled || MODULE_BATTERY_LEVEL in enabled || MODULE_POWER in enabled
        if (!needsBattery) {
            moduleJobs.remove(BATTERY_JOB)?.cancelAndJoin()
            _metricsState.update {
                it.copy(
                    batteryTempC = 0f,
                    batteryLevel = -1,
                    batteryVoltageMv = 0,
                    batteryCurrentMa = 0f,
                    powerWatts = 0f
                )
            }
            return
        }
        val withPower = MODULE_POWER in enabled
        if (moduleJobs[BATTERY_JOB]?.isActive == true && withPower == batteryJobWithPower) return
        moduleJobs[BATTERY_JOB]?.cancelAndJoin()
        batteryJobWithPower = withPower
        moduleJobs[BATTERY_JOB] = engineScope.launch {
            batteryMonitor.batteryState(withPower).collect { b ->
                _metricsState.update {
                    it.copy(
                        batteryTempC = resolveBatteryTempC(b.tempC, it.thermalBatteryC),
                        batteryLevel = b.level,
                        batteryVoltageMv = b.voltageMv,
                        batteryCurrentMa = b.currentMa,
                        powerWatts = b.powerWatts
                    )
                }
            }
        }
    }

    private suspend fun toggleModule(key: String, enabled: Set<String>, block: suspend () -> Unit) {
        if (key in enabled) {
            if (moduleJobs[key]?.isActive == true) return
            moduleJobs[key] = engineScope.launch { block() }
        } else {
            // Join first: a collector still inside its update would otherwise write after the reset.
            moduleJobs.remove(key)?.cancelAndJoin()
            _metricsState.update { it.withModuleCleared(key) }
        }
    }

    companion object {
        private const val MAX_FPS_HISTORY_SIZE = 60
        private const val MAX_SNAPSHOTS = 3600
        private const val BATTERY_JOB = "battery_combined"
        private const val CPU_JOB = "cpu_combined"
        private const val NO_THERMAL_STATUS = -1
    }
}
