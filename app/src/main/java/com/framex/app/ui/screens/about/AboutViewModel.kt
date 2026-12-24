package com.framex.app.ui.screens.about

import com.framex.app.R
import com.framex.app.ui.components.UiText
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.framex.app.BuildConfig
import com.framex.app.device.DeviceDiagnosticManager
import com.framex.app.gaming.GamingModeEngine
import com.framex.app.gaming.catalog.GamingCommandCatalog
import com.framex.app.privilege.DeviceCapabilityProbe
import com.framex.app.repository.CrashLogRepository
import com.framex.app.repository.SettingsRepository
import com.framex.app.update.AppUpdateInfo
import com.framex.app.update.DownloadState
import com.framex.app.update.UpdateCoordinator
import com.framex.app.update.UpdateInstallEffect
import com.framex.app.update.UpdateRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AboutViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val crashLogRepository: CrashLogRepository,
    private val deviceDiagnosticManager: DeviceDiagnosticManager,
    private val updateRepository: UpdateRepository,
    private val updateCoordinator: UpdateCoordinator,
    private val gamingModeEngine: GamingModeEngine,
    private val capabilityProbe: DeviceCapabilityProbe
) : ViewModel() {

    private val _effectChannel = Channel<AboutUiEffect>(Channel.BUFFERED)
    val effect = _effectChannel.receiveAsFlow()

    fun openUnknownAppSourcesSettings() = updateCoordinator.openUnknownAppSourcesSettings()

    private val _versionName = MutableStateFlow(BuildConfig.VERSION_NAME)
    private val _versionCode = MutableStateFlow(BuildConfig.VERSION_CODE.toLong())

    private val _selectedExecutionTab = MutableStateFlow(ExecutionCenterTab.COMMON)
    private val _isCheckingUpdate = MutableStateFlow(false)
    private val _statusMessage = MutableStateFlow<UiText?>(null)
    private val _updateInfoState = MutableStateFlow<AppUpdateInfo?>(null)
    private val _hasCrashLog = MutableStateFlow(false)
    private val _capableCommandIds = MutableStateFlow<Set<String>>(emptySet())
    private val _isRescanningDevice = MutableStateFlow(false)

    private val baseSettingsStream = combine(
        settingsRepository.autoUpdateCheckEnabled,
        settingsRepository.seasonalEffectsEnabled,
        settingsRepository.startOnBootEnabled,
        settingsRepository.recentSessionsEnabled,
        settingsRepository.recentSessionMetrics
    ) { auto, seasonal, onBoot, recent, metrics -> SettingsSnapshot(auto, seasonal, onBoot, recent, metrics) }

    private val settingsStream = combine(
        baseSettingsStream,
        settingsRepository.overlayTapToCollapse,
        settingsRepository.overlayLongPressSwitch,
        settingsRepository.thermalHistoryInGaming
    ) { base, tap, longPress, thermalHistory ->
        base.copy(overlayTapToCollapse = tap, overlayLongPressSwitch = longPress, thermalHistory = thermalHistory)
    }

    private val executionCenterCommonStream = combine(
        _selectedExecutionTab,
        settingsRepository.disableThermalThrottling,
        settingsRepository.ramCachePreTrimEnabled,
        settingsRepository.disablePhantomProcKiller,
        settingsRepository.cpuPriorityLock
    ) { tab, thermal, ram, phantom, cpu ->
        CommonSnapshot(tab, thermal, ram, phantom, cpu)
    }

    private val executionCenterGenericStream = combine(
        settingsRepository.fixedPerformanceMode,
        settingsRepository.networkFirewall,
        settingsRepository.refreshRateLock,
        settingsRepository.touchBoost
    ) { perf, net, refresh, touch ->
        GenericSnapshot(perf, net, refresh, touch)
    }

    private val executionCenterStream = combine(
        executionCenterCommonStream,
        executionCenterGenericStream
    ) { common, generic ->
        ExecutionCenterSnapshot(
            selectedTab = common.tab,
            disableThermal = common.thermal,
            ramCachePreTrim = common.ram,
            disablePhantom = common.phantom,
            cpuPriority = common.cpu,
            fixedPerf = generic.perf,
            networkFirewall = generic.net,
            refreshRateLock = generic.refresh,
            touchBoost = generic.touch
        )
    }

    private val updateActionStream = combine(
        combine(_isCheckingUpdate, _statusMessage) { c, m -> Pair(c, m) },
        _updateInfoState,
        _hasCrashLog,
        updateCoordinator.state
    ) { (isChecking, statusMsg), updateInfo, crashLog, install ->
        UpdateActionSnapshot(
            isChecking = isChecking,
            statusMsg = statusMsg,
            updateInfo = updateInfo,
            signatureError = install.signatureError,
            hasCrashLog = crashLog,
            pendingApk = install.pendingApk,
            waitingForInstall = install.waitingForPermission
        )
    }

    val uiState: StateFlow<AboutUiState> = combine(
        settingsStream,
        executionCenterStream,
        updateRepository.downloadState,
        updateActionStream,
        combine(_versionName, _versionCode) { name, code -> Pair(name, code) }
    ) { settings, exec, downloadState, actions, (versionName, versionCode) ->
        Tuple6(settings, exec, downloadState, actions, versionName, versionCode)
    }.combine(
        combine(_capableCommandIds, _isRescanningDevice) { caps, rescanning -> Pair(caps, rescanning) }
    ) { partial, (caps, rescanning) ->
        val (settings, exec, downloadState, actions, versionName, versionCode) = partial
        AboutUiState(
            versionName = versionName,
            versionCode = versionCode,
            autoUpdateEnabled = settings.autoUpdate,
            seasonalEffectsEnabled = settings.seasonalEffects,
            startOnBootEnabled = settings.startOnBoot,
            overlayTapToCollapse = settings.overlayTapToCollapse,
            thermalHistoryInGaming = settings.thermalHistory,
            overlayLongPressSwitch = settings.overlayLongPressSwitch,
            recentSessionsEnabled = settings.recentSessions,
            recentSessionMetrics = settings.recentSessionMetrics,
            isCheckingUpdate = actions.isChecking,
            statusMessage = actions.statusMsg,
            updateInfoState = actions.updateInfo,
            signatureErrorMessage = actions.signatureError,
            downloadState = downloadState,
            selectedExecutionTab = exec.selectedTab,
            disableThermalThrottling = exec.disableThermal,
            ramCachePreTrimEnabled = exec.ramCachePreTrim,
            disablePhantomProcKiller = exec.disablePhantom,
            cpuPriorityLock = exec.cpuPriority,
            fixedPerformanceMode = exec.fixedPerf,
            networkFirewall = exec.networkFirewall,
            refreshRateLock = exec.refreshRateLock,
            touchBoost = exec.touchBoost,
            capableCommandIds = caps,
            isRescanningDevice = rescanning,
            maxRefreshRate = deviceDiagnosticManager.getMaxHardwareRefreshRate().toInt().coerceAtLeast(60),
            hasCrashLog = actions.hasCrashLog,
            pendingInstallApk = actions.pendingApk,
            waitingForInstallPermission = actions.waitingForInstall
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AboutUiState())

    init {
        loadPackageAndCrashInfo()
        observeToastEvents()
        observeInstallEffects()
        observeSignatureError()
        refreshCapableCommandIds()
    }

    /** A finished download is installed again directly; its state would not change to re-trigger. */
    private fun resumeOrDownloadUpdate() {
        val info = _updateInfoState.value ?: return
        val done = updateRepository.downloadState.value as? DownloadState.Completed
        if (done != null) {
            viewModelScope.launch { updateCoordinator.install(done.apkFile) }
        } else {
            updateRepository.requestDownloadOrResume(info)
        }
    }

    /** A rejected install replaces the update prompt, so the prompt must not stay underneath. */
    private fun observeSignatureError() {
        viewModelScope.launch {
            updateCoordinator.state.map { it.signatureError }.filterNotNull().collect {
                _updateInfoState.value = null
            }
        }
    }

    private fun observeInstallEffects() {
        viewModelScope.launch {
            updateCoordinator.effects.collect { effect ->
                _effectChannel.send(
                    when (effect) {
                        UpdateInstallEffect.OpenUnknownSources -> AboutUiEffect.OpenUnknownSourcesSettings
                        is UpdateInstallEffect.Failed -> AboutUiEffect.InstallFailed(effect.reason)
                    }
                )
            }
        }
    }

    private fun observeToastEvents() {
        viewModelScope.launch {
            gamingModeEngine.toastEvents.collect { msg ->
                _effectChannel.send(AboutUiEffect.ShowToast(msg))
            }
        }
    }

    private fun refreshCapableCommandIds() {
        _capableCommandIds.value = GamingCommandCatalog.entries
            .map { it.id }
            .filter { capabilityProbe.isCapable(it) }
            .toSet()
    }

    private fun loadPackageAndCrashInfo() {
        _versionName.value = BuildConfig.VERSION_NAME
        _versionCode.value = BuildConfig.VERSION_CODE.toLong()
        viewModelScope.launch(Dispatchers.IO) {
            _hasCrashLog.value = crashLogRepository.hasCrashLog()
        }
    }

    fun onEvent(event: AboutUiEvent) {
        when (event) {
            is AboutUiEvent.SetAutoUpdateCheck -> settingsRepository.setAutoUpdateCheckEnabled(event.enabled)
            is AboutUiEvent.SetSeasonalEffects -> settingsRepository.setSeasonalEffectsEnabled(event.enabled)
            is AboutUiEvent.SetStartOnBoot -> settingsRepository.setStartOnBootEnabled(event.enabled)
            is AboutUiEvent.SetThermalHistory -> settingsRepository.setThermalHistoryInGaming(event.enabled)
            is AboutUiEvent.SetOverlayTapToCollapse ->
                settingsRepository.setOverlayTapToCollapse(event.enabled)
            is AboutUiEvent.SetOverlayLongPressSwitch ->
                settingsRepository.setOverlayLongPressSwitch(event.enabled)
            is AboutUiEvent.SetRecentSessions -> settingsRepository.setRecentSessionsEnabled(event.enabled)
            is AboutUiEvent.SetRecentSessionMetric -> settingsRepository.setRecentSessionMetric(event.metricId, event.enabled)
            is AboutUiEvent.SelectExecutionCenterTab -> _selectedExecutionTab.value = event.tab
            is AboutUiEvent.SetDisableThermalThrottling -> settingsRepository.setDisableThermalThrottling(event.enabled)
            is AboutUiEvent.SetRamCachePreTrim -> settingsRepository.setRamCachePreTrimEnabled(event.enabled)
            is AboutUiEvent.SetDisablePhantomProcKiller -> settingsRepository.setDisablePhantomProcKiller(event.enabled)
            is AboutUiEvent.SetCpuPriorityLock -> settingsRepository.setCpuPriorityLock(event.enabled)
            is AboutUiEvent.SetFixedPerformanceMode -> settingsRepository.setFixedPerformanceMode(event.enabled)
            is AboutUiEvent.SetNetworkFirewall -> settingsRepository.setNetworkFirewall(event.enabled)
            is AboutUiEvent.SetRefreshRateLock -> settingsRepository.setRefreshRateLock(event.enabled)
            is AboutUiEvent.SetTouchBoost -> settingsRepository.setTouchBoost(event.enabled)
            AboutUiEvent.RescanDevice -> rescanDevice()
            AboutUiEvent.CheckForUpdates -> performUpdateCheck()
            is AboutUiEvent.SetUpdateInfo -> _updateInfoState.value = event.info
            AboutUiEvent.DismissSignatureError -> updateCoordinator.dismissSignatureError()
            is AboutUiEvent.InstallDownloadedApk -> viewModelScope.launch { updateCoordinator.install(event.apkFile) }
            AboutUiEvent.ResumeOrDownloadUpdate -> resumeOrDownloadUpdate()
            AboutUiEvent.CancelOrResetDownload -> {
                updateRepository.resetDownloadState()
                updateCoordinator.reset()
            }
            AboutUiEvent.HandleSignatureMismatchUninstall -> viewModelScope.launch {
                updateCoordinator.uninstallToFixSignature(_updateInfoState.value) { _updateInfoState.value = null }
            }
            AboutUiEvent.OnResumeCheckInstallPermission -> {
                viewModelScope.launch { updateCoordinator.onScreenResumed() }
                checkCrashLog()
            }
            AboutUiEvent.ShareCrashLog -> crashLogRepository.shareCrashLog()
            AboutUiEvent.ClearCrashLog -> {
                crashLogRepository.clearCrashLog()
                _hasCrashLog.value = false
            }
        }
    }

    /** Manual "Rescan Device" action (Section B): OEM updates can change which keys exist
     *  without a reconnect, so this is offered alongside the automatic on-connect probe. */
    private fun rescanDevice() {
        if (_isRescanningDevice.value) return
        viewModelScope.launch {
            _isRescanningDevice.value = true
            settingsRepository.clearUnsuspendablePackages()
            capabilityProbe.runProbe()
            refreshCapableCommandIds()
            _isRescanningDevice.value = false
        }
    }

    fun checkCrashLog() {
        viewModelScope.launch(Dispatchers.IO) {
            _hasCrashLog.value = crashLogRepository.hasCrashLog()
        }
    }

    private fun performUpdateCheck() {
        _isCheckingUpdate.value = true
        _statusMessage.value = UiText.Res(R.string.about_update_checking)
        viewModelScope.launch {
            val result = updateRepository.checkForUpdates()
            _isCheckingUpdate.value = false
            result.onSuccess { info ->
                if (info.isUpdateAvailable) {
                    _updateInfoState.value = info
                    _statusMessage.value = UiText.Res(R.string.about_update_available, listOf(info.versionName))
                } else {
                    _statusMessage.value = UiText.Res(R.string.about_up_to_date, listOf(_versionName.value))
                }
            }.onFailure { err ->
                _statusMessage.value = err.localizedMessage?.let { UiText.Raw(it) } ?: UiText.Res(R.string.about_check_failed)
            }
        }
    }
}
