package com.framex.app.ui.screens.dashboard

import com.framex.app.sessions.GameSessionSummary
import androidx.compose.runtime.Immutable

@Immutable
data class FpsStatsSummary(
    val currentFps: Int = 0,
    val avgFps: Int = 0,
    val onePercentLow: Int = 0,
    val frametimeMs: Int = 0
)

enum class OverlayActionState {
    RUNNING,
    READY,
    MISSING_PERMISSIONS
}

@Immutable
data class DashboardUiState(
    val isOverlayRunning: Boolean = false,
    /** Shared readiness rule from [com.framex.app.permissions.PermissionsManager]. */
    val isReady: Boolean = false,
    /** The overlay's permissions are granted but Shizuku or root is not connected. */
    val canStartWithoutPrivilege: Boolean = false,
    val isPrivilegeReady: Boolean = true,
    val fpsHistory: List<Int> = emptyList(),
    val fpsStats: FpsStatsSummary = FpsStatsSummary(),
    /** True only under Root; write-locking sysfs nodes needs Root, Shizuku support is partial. */
    val canShowHardwareTuning: Boolean = false,
    /** The newest few saved sessions; null while recording sessions is switched off. */
    val recentSessions: List<GameSessionSummary>? = null
)

sealed interface DashboardUiEvent {
    data object StartOverlay : DashboardUiEvent
    data object StopOverlay : DashboardUiEvent
}
