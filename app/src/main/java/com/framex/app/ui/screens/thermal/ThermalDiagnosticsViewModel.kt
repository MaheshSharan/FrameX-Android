package com.framex.app.ui.screens.thermal

import android.content.Context
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.framex.app.device.DeviceDiagnosticManager
import com.framex.app.metrics.MODULE_BATTERY_LEVEL
import com.framex.app.metrics.MODULE_CPU
import com.framex.app.metrics.MODULE_CPU_CLUSTER
import com.framex.app.metrics.MODULE_FPS
import com.framex.app.metrics.MODULE_POWER
import com.framex.app.metrics.MODULE_TEMP
import com.framex.app.metrics.MODULE_THERMAL
import com.framex.app.metrics.MODULE_TOP_PROCESS
import com.framex.app.metrics.MetricsEngine
import com.framex.app.metrics.MetricsState
import com.framex.app.metrics.RecordableMetric
import com.framex.app.metrics.SessionLogger
import com.framex.app.metrics.SessionRecordingConfig
import com.framex.app.repository.SettingsRepository
import com.framex.app.privilege.PrivilegeManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

@HiltViewModel
class ThermalDiagnosticsViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val metricsEngine: MetricsEngine,
    private val sessionLogger: SessionLogger,
    private val privilegeManager: PrivilegeManager,
    private val settingsRepository: SettingsRepository,
    private val deviceDiagnosticManager: DeviceDiagnosticManager
) : ViewModel() {

    val metricsState = metricsEngine.metricsState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MetricsState())

    val snapshotHistory = metricsEngine.snapshotHistory
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recordedSnapshots = sessionLogger.recordedSnapshots
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isRecording = sessionLogger.isRecording
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val recordingConfig = sessionLogger.config
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SessionRecordingConfig())

    val lastMetadata = sessionLogger.lastMetadata
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val isShizukuAvailable = privilegeManager.isAvailable
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val hasShizukuPermission = privilegeManager.isReady
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _installedApps = MutableStateFlow<List<TargetAppOption>>(
        listOf(TargetAppOption(packageName = null, label = SYSTEM_WIDE_TARGET, versionName = ""))
    )
    val installedApps: StateFlow<List<TargetAppOption>> = _installedApps.asStateFlow()

    val maxRefreshRateHz: Int = deviceDiagnosticManager.getMaxHardwareRefreshRate().toInt().coerceAtLeast(60)

    private val _platformInfo = MutableStateFlow(
        DevicePlatformInfo(
            socName = (deviceDiagnosticManager.buildSocName() ?: Build.HARDWARE).uppercase(),
            modelName = Build.MODEL,
            osVersion = "Android ${Build.VERSION.RELEASE}",
            displayRefreshHz = maxRefreshRateHz
        )
    )

    /** Starts with what the build knows; below Android 12 the exact SoC name follows from a property. */
    val platformInfo: StateFlow<DevicePlatformInfo> = _platformInfo.asStateFlow()

    init {
        observeLauncherGames()
        if (deviceDiagnosticManager.buildSocName() == null) {
            viewModelScope.launch(Dispatchers.IO) {
                val soc = deviceDiagnosticManager.socIdentifier().uppercase()
                _platformInfo.update { it.copy(socName = soc) }
            }
        }
    }

    /** Polls only while the screen is on display; a running recording keeps its own request. */
    fun setScreenPolling(active: Boolean) {
        metricsEngine.setScreenOverrideModules(
            if (active) SCREEN_MODULES else emptySet(),
            requesterKey = POLLING_REQUESTER
        )
    }

    private fun observeLauncherGames() {
        settingsRepository.launcherGames
            .onEach { gamePackages ->
                val options = withContext(Dispatchers.IO) {
                    val pm = appContext.packageManager
                    val gameOptions = gamePackages.mapNotNull { pkg ->
                        runCatching {
                            val appInfo = pm.getApplicationInfo(pkg, 0)
                            val label = pm.getApplicationLabel(appInfo).toString()
                            val ver = pm.getPackageInfo(pkg, 0).versionName.orEmpty()
                            TargetAppOption(
                                packageName = pkg,
                                label = label,
                                versionName = ver
                            )
                        }.getOrNull()
                    }.sortedBy { it.label.lowercase() }
                    listOf(TargetAppOption(null, SYSTEM_WIDE_TARGET, "")) + gameOptions
                }
                _installedApps.value = options
            }
            .launchIn(viewModelScope)
    }

    fun selectTargetApp(option: TargetAppOption) {
        val current = sessionLogger.config.value
        sessionLogger.updateConfig(
            current.copy(
                targetPackageName = option.packageName,
                targetAppLabel = option.label,
                targetAppVersion = option.versionName
            )
        )
    }

    fun toggleRecordedMetric(metric: RecordableMetric) {
        val current = sessionLogger.config.value
        val nextSet = if (metric in current.selectedMetrics) {
            if (current.selectedMetrics.size > 1) current.selectedMetrics - metric else current.selectedMetrics
        } else {
            current.selectedMetrics + metric
        }
        sessionLogger.updateConfig(current.copy(selectedMetrics = nextSet))
    }

    fun toggleRecording() {
        if (sessionLogger.isRecording.value) {
            sessionLogger.stopRecording()
        } else {
            sessionLogger.startRecording()
        }
    }

    fun recordedSampleCount(snapshots: List<MetricsEngine.MetricsSnapshot>): Int {
        val recorded = sessionLogger.recordedSnapshots.value
        if (recorded.isNotEmpty()) return recorded.size
        val startMs = sessionLogger.recordingStartTimestampMs
        if (startMs == 0L) return 0
        return snapshots.count { it.timestampMs >= startMs }
    }

    fun requestShizukuPermission() {
        viewModelScope.launch { privilegeManager.requestAccess() }
    }

    fun refreshShizukuState() {
        privilegeManager.refresh()
    }

    fun exportSession(onReady: (File) -> Unit, onEmpty: () -> Unit) {
        viewModelScope.launch {
            val file = sessionLogger.exportToFile()
            if (file == null) {
                onEmpty()
            } else {
                onReady(file)
            }
        }
    }

    private companion object {
        const val POLLING_REQUESTER = "thermal_diagnostics_screen"
        val SCREEN_MODULES = setOf(
            MODULE_FPS, MODULE_THERMAL, MODULE_TEMP, MODULE_CPU, MODULE_CPU_CLUSTER,
            MODULE_POWER, MODULE_BATTERY_LEVEL, MODULE_TOP_PROCESS
        )
    }
}
