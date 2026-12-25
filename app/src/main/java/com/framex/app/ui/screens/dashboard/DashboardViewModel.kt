package com.framex.app.ui.screens.dashboard

import com.framex.app.permissions.AppPermission
import com.framex.app.sessions.SessionHistoryRepository
import com.framex.app.repository.SettingsRepository
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.framex.app.metrics.MODULE_FPS
import com.framex.app.metrics.MetricsEngine
import com.framex.app.overlay.OverlayService
import com.framex.app.overlay.OverlayServiceController
import com.framex.app.permissions.PermissionsManager
import com.framex.app.privilege.PrivilegeManager
import com.framex.app.privilege.PrivilegeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val overlayServiceController: OverlayServiceController,
    private val permissionsManager: PermissionsManager,
    private val privilegeManager: PrivilegeManager,
    private val metricsEngine: MetricsEngine,
    settingsRepository: SettingsRepository,
    sessionHistory: SessionHistoryRepository
) : ViewModel() {

    /** Polls only while the screen is on display, so a backgrounded app costs no shell calls. */
    fun setScreenPolling(active: Boolean) {
        metricsEngine.setScreenOverrideModules(
            if (active) setOf(MODULE_FPS) else emptySet(),
            requesterKey = POLLING_REQUESTER
        )
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        OverlayService.isRunning,
        permissionsManager.isReady,
        privilegeManager.currentMode,
        metricsEngine.fpsHistory
    ) { isRunning, isReady, mode, history ->
        DashboardUiState(
            isOverlayRunning = isRunning,
            isReady = isReady,
            fpsHistory = history,
            fpsStats = DashboardUtils.computeFpsStats(history),
            canShowHardwareTuning = mode == PrivilegeMode.ROOT
        )
    }
    .flowOn(Dispatchers.Default)
    .combine(combine(permissionsManager.status, privilegeManager.isReady, ::Pair)) { state, (status, connected) ->
        val essentials = AppPermission.ESSENTIAL.all { status[it] == true }
        state.copy(isPrivilegeReady = connected, canStartWithoutPrivilege = essentials && !connected)
    }
    .combine(
        combine(settingsRepository.recentSessionsEnabled, sessionHistory.sessions) { enabled, sessions ->
            if (enabled) sessions.take(RECENT_SESSIONS_SHOWN) else null
        }
    ) { state, recent -> state.copy(recentSessions = recent) }
    .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DashboardUiState(
            isOverlayRunning = OverlayService.isRunning.value,
            isReady = permissionsManager.isReady.value,
            canShowHardwareTuning = privilegeManager.currentMode.value == PrivilegeMode.ROOT
        )
    )

    fun onEvent(event: DashboardUiEvent) {
        when (event) {
            DashboardUiEvent.StartOverlay -> overlayServiceController.startOverlayService()
            DashboardUiEvent.StopOverlay -> overlayServiceController.stopOverlayService()
        }
    }

    private companion object {
        const val POLLING_REQUESTER = "dashboard_screen"
        const val RECENT_SESSIONS_SHOWN = 3
    }
}
