package com.framex.app.ui.screens.performance

import com.framex.app.ui.components.UiText
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.framex.app.R
import com.framex.app.gaming.AppInfo
import com.framex.app.gaming.GamingDeviceReset
import com.framex.app.gaming.GamingModeEngine
import com.framex.app.gaming.GamingModeState
import com.framex.app.gaming.GamingServiceController
import com.framex.app.gaming.ProtectionRole
import com.framex.app.gaming.RamBooster
import com.framex.app.gaming.SuspendedAppsRecovery
import com.framex.app.gaming.ledger.ExecutionLedger
import com.framex.app.metrics.MODULE_CPU
import com.framex.app.metrics.MODULE_FPS
import com.framex.app.metrics.MODULE_RAM
import com.framex.app.metrics.MetricsEngine
import com.framex.app.permissions.PermissionsManager
import com.framex.app.repository.SettingsRepository
import com.framex.app.privilege.PrivilegeManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import com.framex.app.gaming.ResetOutcome
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class PerformanceViewModel @Inject constructor(
    private val gamingModeEngine: GamingModeEngine,
    private val privilegeManager: PrivilegeManager,
    private val settingsRepository: SettingsRepository,
    private val metricsEngine: MetricsEngine,
    private val permissionsManager: PermissionsManager,
    private val executionLedger: ExecutionLedger,
    private val gamingServiceController: GamingServiceController,
    private val gamingDeviceReset: GamingDeviceReset,
    private val suspendedAppsRecovery: SuspendedAppsRecovery,
    private val ramBooster: RamBooster
) : ViewModel() {

    private val _effectChannel = Channel<PerformanceUiEffect>(Channel.BUFFERED)
    val effect = _effectChannel.receiveAsFlow()


    // Dynamic state streams
    private val _userApps = MutableStateFlow<List<AppInfo>>(emptyList())

    private val _systemApps = MutableStateFlow<List<AppInfo>>(emptyList())

    private val _protectedRoles = MutableStateFlow<Map<String, ProtectionRole>>(emptyMap())

    // Banner message state
    private val _bannerMessage = MutableStateFlow<UiText?>(null)

    // Optimization Sliders state
    private val _isBoostingRam = MutableStateFlow(false)
    private val _showRamResult = MutableStateFlow(false)
    private val _isOptimizingNet = MutableStateFlow(false)
    private val _showPingResult = MutableStateFlow(false)
    private val _isResettingDefaults = MutableStateFlow(false)
    private val _showResetResult = MutableStateFlow(false)
    private val _activeLatencyDiagnostic = MutableStateFlow<Int?>(null)

    private val _suspendedAppsCount = MutableStateFlow(0)
    private val _isRestoringSuspended = MutableStateFlow(false)

    // Dialog & Modal visibility states
    private val _showAddGameSheet = MutableStateFlow(false)
    private val _configGamePkg = MutableStateFlow<String?>(null)
    private val _activeDeployingGamePkg = MutableStateFlow<String?>(null)

    // Active session stream
    val activeGamingSession: StateFlow<ActiveGamingSession?> = combine(
        gamingModeEngine.state,
        gamingModeEngine.activeGamePackage,
        gamingModeEngine.suspendedPackagesCount,
        executionLedger.ops
    ) { state, activePkg, suspendedCount, _ ->
        if (state !is GamingModeState.Active) {
            null
        } else {
            ActiveGamingSession(
                title = UiText.Res(R.string.perf_session_active_title),
                activeGamePackage = activePkg,
                suspendedAppsCount = suspendedCount,
                summary = executionLedger.getSummary()
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    // Grouped streams to stay strictly within combine limits
    private val shizukuAndGamingStream = combine(
        gamingModeEngine.state,
        privilegeManager.isAvailable,
        privilegeManager.isReady,
        settingsRepository.gamingModeWhitelist,
        settingsRepository.launcherGames
    ) { state, available, perm, wl, games ->
        ShizukuAndGamingGroup(state, available, perm, wl, games)
    }

    private val systemSettingsStream = combine(
        settingsRepository.fixedPerformanceMode,
        settingsRepository.deepFreezeEnabled,
        settingsRepository.hasSeenDeepFreezeNotice,
        settingsRepository.rememberLiveAppChoices
    ) { fixedPerf, deepFreeze, hasSeenNotice, remember ->
        SystemSettingsGroup(fixedPerf, deepFreeze, hasSeenNotice, remember)
    }

    private val liveAppsStream = combine(
        gamingModeEngine.suspendedPackages,
        _protectedRoles,
        settingsRepository.roleOverrides
    ) { suspended, roles, overrides -> LiveAppsGroup(suspended, roles, overrides) }

    private val actionStateStream = combine(
        combine(_isBoostingRam, _showRamResult, _isOptimizingNet) { bRam, sRam, oNet -> Triple(bRam, sRam, oNet) },
        combine(_showPingResult, _isResettingDefaults, _showResetResult, _activeLatencyDiagnostic) { sPing, rDef, sReset, lat ->
            Tuple4(sPing, rDef, sReset, lat)
        }
    ) { (bRam, sRam, oNet), (sPing, rDef, sReset, lat) ->
        ActionStateGroup(bRam, sRam, oNet, sPing, rDef, sReset, lat)
    }

    private val dialogStateStream = combine(
        _showAddGameSheet,
        _configGamePkg,
        _activeDeployingGamePkg
    ) { addGame, configPkg, deployingPkg ->
        DialogStateGroup(addGame, configPkg, deployingPkg)
    }

    private val recoveryStream = combine(_suspendedAppsCount, _isRestoringSuspended) { count, restoring ->
        RecoveryStateGroup(count, restoring)
    }

    val autoModeEnabled: StateFlow<Boolean> = settingsRepository.autoGameModeEnabled

    private val loadSamples = LoadHistory()

    /** The last minute of load, sampled once a second and only while the screen collects it. */
    val loadHistory: StateFlow<List<LoadSample>> = flow {
        while (true) {
            val metrics = metricsEngine.metricsState.value
            if (metrics.cpuPercentage != null || metrics.ramTotalGb > 0f) {
                val sample = LoadSample(metrics.cpuPercentage, metrics.ramUsedGb, metrics.ramTotalGb)
                emit(loadSamples.add(sample, SystemClock.elapsedRealtime()))
            }
            delay(LOAD_SAMPLE_MS)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyList())

    val uiState: StateFlow<PerformanceUiState> = combine(
        shizukuAndGamingStream,
        systemSettingsStream,
        metricsEngine.metricsState,
        liveAppsStream,
        combine(
            _userApps,
            _systemApps,
            activeGamingSession,
            _bannerMessage,
            combine(dialogStateStream, permissionsManager.status, actionStateStream, recoveryStream) {
                dialogs, access, actions, recovery -> Tuple4(dialogs, access, actions, recovery)
            }
        ) { user, google, session, banner, (dialogs, access, actions, recovery) ->
            IntermediateUiState(user, google, session, banner, actions, dialogs, access, recovery)
        }
    ) { sg, sys, metrics, live, inter ->
        PerformanceUiState(
            gamingState = sg.gamingState,
            isShizukuAvailable = sg.isShizukuAvailable,
            hasShizukuPermission = sg.hasShizukuPermission,
            whitelist = sg.whitelist,
            launcherGames = sg.launcherGames,
            userApps = inter.userApps,
            systemApps = inter.systemApps,
            suspendedPackages = live.suspendedPackages,
            protectedRoles = live.protectedRoles,
            roleOverrides = live.roleOverrides,
            rememberLiveAppChoices = sys.rememberLiveAppChoices,
            metricsState = metrics,
            fixedPerformanceMode = sys.fixedPerformanceMode,
            deepFreezeEnabled = sys.deepFreezeEnabled,
            hasSeenDeepFreezeNotice = sys.hasSeenDeepFreezeNotice,
            activeGamingSession = inter.activeSession,
            permissions = inter.permissions,
            bannerMessage = inter.bannerMessage,
            isBoostingRam = inter.actions.isBoostingRam,
            showRamResult = inter.actions.showRamResult,
            isOptimizingNet = inter.actions.isOptimizingNet,
            showPingResult = inter.actions.showPingResult,
            isResettingDefaults = inter.actions.isResettingDefaults,
            showResetResult = inter.actions.showResetResult,
            activeLatencyDiagnostic = inter.actions.activeLatencyDiagnostic,
            suspendedAppsCount = inter.recovery.suspendedAppsCount,
            isRestoringSuspended = inter.recovery.isRestoring,
            showAddGameSheet = inter.dialogs.showAddGameSheet,
            configGamePkg = inter.dialogs.configGamePkg,
            activeDeployingGamePkg = inter.dialogs.activeDeployingGamePkg
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), createInitialUiState())

    private fun createInitialUiState(): PerformanceUiState {
        val activeSession = if (gamingModeEngine.state.value is GamingModeState.Active) {
            ActiveGamingSession(
                title = UiText.Res(R.string.perf_session_active_title),
                activeGamePackage = gamingModeEngine.activeGamePackage.value,
                suspendedAppsCount = gamingModeEngine.suspendedPackagesCount.value,
                summary = executionLedger.getSummary()
            )
        } else null

        return PerformanceUiState(
            gamingState = gamingModeEngine.state.value,
            isShizukuAvailable = privilegeManager.isAvailable.value,
            hasShizukuPermission = privilegeManager.isReady.value,
            whitelist = settingsRepository.gamingModeWhitelist.value,
            launcherGames = settingsRepository.launcherGames.value,
            userApps = emptyList(),
            systemApps = emptyList(),
            suspendedPackages = gamingModeEngine.suspendedPackages.value,
            rememberLiveAppChoices = settingsRepository.rememberLiveAppChoices.value,
            metricsState = metricsEngine.metricsState.value,
            fixedPerformanceMode = settingsRepository.fixedPerformanceMode.value,
            deepFreezeEnabled = settingsRepository.deepFreezeEnabled.value,
            hasSeenDeepFreezeNotice = settingsRepository.hasSeenDeepFreezeNotice.value,
            activeGamingSession = activeSession,
            permissions = permissionsManager.status.value,
            bannerMessage = null,
            showAddGameSheet = false,
            configGamePkg = null,
            activeDeployingGamePkg = null
        )
    }

    init {
        loadUserApps()
        observeSessionEnd()
    }

    /** Polls only while the screen is on display, so a backgrounded app costs no shell calls. */
    fun setScreenPolling(active: Boolean) {
        metricsEngine.setScreenOverrideModules(
            if (active) setOf(MODULE_CPU, MODULE_RAM, MODULE_FPS) else emptySet(),
            requesterKey = POLLING_REQUESTER
        )
    }

    fun onEvent(event: PerformanceUiEvent) {
        when (event) {
            is PerformanceUiEvent.ToggleLauncherGame -> settingsRepository.toggleLauncherGame(event.packageName)
            is PerformanceUiEvent.ToggleDeepFreeze -> settingsRepository.setDeepFreezeEnabled(event.enabled)
            PerformanceUiEvent.DismissDeepFreezeNotice -> settingsRepository.setHasSeenDeepFreezeNotice(true)
            is PerformanceUiEvent.SetAppSwitch -> setAppSwitch(event.packageName, event.keepRunning)
            is PerformanceUiEvent.SetRememberLiveAppChoices ->
                settingsRepository.setRememberLiveAppChoices(event.remember)
            PerformanceUiEvent.EnableGamingMode -> enableGamingMode()
            PerformanceUiEvent.DisableGamingMode -> disableGamingMode()
            is PerformanceUiEvent.LaunchGame -> launchGameWithOptimizations(event.packageName)
            PerformanceUiEvent.BoostRam -> boostRamAction()
            PerformanceUiEvent.CheckPing -> checkPingAction()
            PerformanceUiEvent.ResetDefaults -> resetDefaultsAction()
            PerformanceUiEvent.RestoreSuspendedApps -> restoreSuspendedApps()
            PerformanceUiEvent.RefreshInstalledApps -> loadUserApps()
            is PerformanceUiEvent.SetAddGameSheetVisible -> _showAddGameSheet.value = event.visible
            is PerformanceUiEvent.SetConfigGamePkg -> _configGamePkg.value = event.packageName
            is PerformanceUiEvent.SetDeployingGamePkg -> _activeDeployingGamePkg.value = event.packageName
            is PerformanceUiEvent.SetGameConfigBoostRam -> settingsRepository.setGameConfigBoostRam(event.packageName, event.enabled)
        }
    }

    /** A session that ends can leave apps suspended, so the count is read again each time. */
    private fun observeSessionEnd() {
        viewModelScope.launch {
            // The first value is the current state, which loadUserApps already covers.
            gamingModeEngine.state.drop(1).collect { state ->
                if (state is GamingModeState.Idle) refreshSuspendedCount()
            }
        }
    }

    private suspend fun refreshSuspendedCount() {
        _suspendedAppsCount.value = suspendedAppsRecovery.suspendedCount() ?: 0
    }

    private fun restoreSuspendedApps() {
        if (_isRestoringSuspended.value) return
        viewModelScope.launch {
            _isRestoringSuspended.value = true
            val result = try {
                suspendedAppsRecovery.restoreAll().also { refreshSuspendedCount() }
            } finally {
                _isRestoringSuspended.value = false
            }
            val effect = if (result == null) {
                PerformanceUiEffect.ShowToast(R.string.perf_suspended_unavailable)
            } else {
                PerformanceUiEffect.ShowToast(
                    R.string.perf_suspended_result,
                    listOf(result.restored, result.remaining)
                )
            }
            _effectChannel.trySend(effect)
        }
    }

    fun loadUserApps() {
        viewModelScope.launch {
            val installedUser = withContext(Dispatchers.IO) {
                gamingModeEngine.getInstalledUserApps()
            }
            val installedSystem = withContext(Dispatchers.IO) { gamingModeEngine.getSystemApps() }
            _protectedRoles.value = withContext(Dispatchers.IO) { gamingModeEngine.getProtectedRoles() }
            _userApps.value = installedUser
            _systemApps.value = installedSystem
            refreshSuspendedCount()

            val installedPkgs = installedUser.map { it.packageName }.toSet()
            if (installedPkgs.isNotEmpty()) {
                val currentLauncher = settingsRepository.launcherGames.value
                val validLauncher = currentLauncher.filter { it in installedPkgs }.toSet()
                if (validLauncher.size != currentLauncher.size) {
                    settingsRepository.setLauncherGames(validLauncher)
                }
            }
        }
    }

    /**
     * One app's switch. During a session it suspends or restores the app now, and saves the
     * choice only when the user asked to remember it. Outside a session it saves the choice for
     * the next activation, which is the only effect it can have.
     */
    private fun setAppSwitch(packageName: String, keepRunning: Boolean) {
        viewModelScope.launch {
            if (gamingModeEngine.state.value !is GamingModeState.Active) {
                saveAppChoice(packageName, keepRunning)
                return@launch
            }
            val applied = gamingModeEngine.setAppSuspended(packageName, suspended = !keepRunning)
            if (applied && settingsRepository.rememberLiveAppChoices.value) {
                saveAppChoice(packageName, keepRunning)
            }
        }
    }

    /** A role app is kept by default, so its saved choice is an override, not a whitelist entry. */
    private fun saveAppChoice(packageName: String, keepRunning: Boolean) {
        if (packageName in _protectedRoles.value) {
            settingsRepository.setRoleOverride(packageName, allowSuspend = !keepRunning)
            if (!keepRunning) settingsRepository.setGamingWhitelistApp(packageName, false)
        } else {
            settingsRepository.setGamingWhitelistApp(packageName, keepRunning)
        }
    }

    fun enableGamingMode() {
        if (settingsRepository.launcherGames.value.isEmpty()) {
            _effectChannel.trySend(PerformanceUiEffect.ShowToast(R.string.perf_toast_add_one_game))
            _effectChannel.trySend(PerformanceUiEffect.ScrollToGameLauncher)
            return
        }
        // The service start belongs to the activation, so leaving the screen must not skip it.
        viewModelScope.launch {
            withContext(NonCancellable) {
                val currentWhitelist = settingsRepository.gamingModeWhitelist.value
                gamingModeEngine.enableGamingMode(currentWhitelist)
                if (gamingModeEngine.state.value == GamingModeState.Active) {
                    gamingServiceController.startGamingService()
                }
            }
        }
    }

    fun disableGamingMode() {
        viewModelScope.launch {
            withContext(NonCancellable) {
                gamingModeEngine.disableGamingMode()
                gamingServiceController.stopGamingService()
            }
        }
    }

    /** Launches the game, then attaches the per-game catalog entries once it is known to be live. */
    fun launchGameWithOptimizations(packageName: String, onLaunched: ((Long) -> Unit)? = null) {
        viewModelScope.launch {
            val isGamingModeActive = gamingModeEngine.state.value is GamingModeState.Active
            val shouldBoostRam = settingsRepository.getGameConfigBoostRam(packageName)

            var freedMb = 0L
            if (shouldBoostRam) {
                val currentWhitelist = settingsRepository.gamingModeWhitelist.value
                freedMb = ramBooster.boost(currentWhitelist + packageName).freedMb
            }

            val launched = gamingServiceController.launchApp(packageName)
            if (launched && isGamingModeActive) {
                viewModelScope.launch(Dispatchers.IO) {
                    gamingModeEngine.promoteGamePid(packageName)
                }
            }

            onLaunched?.invoke(freedMb)
        }
    }

    fun getGameConfigBoostRam(pkg: String): Boolean = settingsRepository.getGameConfigBoostRam(pkg)
    fun setGameConfigBoostRam(pkg: String, enabled: Boolean) = settingsRepository.setGameConfigBoostRam(pkg, enabled)

    private fun boostRamAction() {
        viewModelScope.launch {
            _isBoostingRam.value = true
            val keep = settingsRepository.gamingModeWhitelist.value + listOfNotNull(gamingModeEngine.activeGamePackage.value)
            val (freed, closed) = ramBooster.boost(keep)
            _isBoostingRam.value = false
            _showRamResult.value = true
            _bannerMessage.value = UiText.Plural(R.plurals.perf_banner_boosted, closed, listOf(freed, closed))
            delay(2500)
            _showRamResult.value = false
            delay(300)
            _bannerMessage.value = null
        }
    }

    private fun checkPingAction() {
        viewModelScope.launch {
            _isOptimizingNet.value = true
            val pingRes = measureNetworkLatency()
            _isOptimizingNet.value = false
            _showPingResult.value = true
            _activeLatencyDiagnostic.value = pingRes ?: 0
            _bannerMessage.value = if (pingRes != null) {
                UiText.Res(R.string.perf_banner_latency_ok, listOf(pingRes))
            } else {
                UiText.Res(R.string.perf_banner_latency_failed)
            }
            delay(2500)
            _showPingResult.value = false
            delay(300)
            _bannerMessage.value = null
        }
    }

    private fun resetDefaultsAction() {
        viewModelScope.launch {
            _isResettingDefaults.value = true
            val outcome = withContext(NonCancellable) { endSessionAndReset() }
            _isResettingDefaults.value = false
            _showResetResult.value = true
            _bannerMessage.value = when {
                outcome.usedLegacyFallback ->
                    UiText.Res(R.string.perf_banner_reset_generic)
                outcome.success -> UiText.Res(R.string.perf_banner_reset_ok)
                else -> UiText.Res(R.string.perf_banner_reset_partial)
            }
            delay(2500)
            _showResetResult.value = false
            delay(300)
            _bannerMessage.value = null
        }
    }

    suspend fun measureNetworkLatency(): Int? =
        PerformanceUtils.measureNetworkLatency(privilegeManager)

    /** A reset under a live session would pull its changes out from under it, so it ends first. */
    private suspend fun endSessionAndReset(): ResetOutcome {
        val hadSession = settingsRepository.getGamingBaselines().isNotEmpty()
        if (gamingModeEngine.state.value != GamingModeState.Idle) {
            gamingModeEngine.disableGamingMode()
            gamingServiceController.stopGamingService()
        }
        return gamingModeEngine.runExclusive {
            gamingDeviceReset.resetToDeviceDefaults(forceReset = true, sessionRestored = hadSession)
        }
    }

    private companion object {
        const val LOAD_SAMPLE_MS = 1_000L
        const val POLLING_REQUESTER = "performance_screen"
    }
}
