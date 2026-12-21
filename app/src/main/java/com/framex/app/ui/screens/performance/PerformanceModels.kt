package com.framex.app.ui.screens.performance

import com.framex.app.ui.components.UiText
import androidx.compose.runtime.Immutable
import com.framex.app.gaming.AppInfo
import com.framex.app.gaming.GamingModeState
import com.framex.app.gaming.ProtectionRole
import com.framex.app.gaming.ledger.LedgerSummary
import com.framex.app.metrics.MetricsState
import com.framex.app.permissions.AppPermission

/**
 * Immutable UI model representing the live state of an active gaming session,
 * backed dynamically by real command executions in ExecutionLedger.
 */
@Immutable
data class ActiveGamingSession(
    val title: UiText,
    val activeGamePackage: String?,
    val suspendedAppsCount: Int,
    val summary: LedgerSummary
)

/**
 * Consolidated Single Source of Truth for the Performance Screen ecosystem.
 */
@Immutable
data class PerformanceUiState(
    val gamingState: GamingModeState = GamingModeState.Idle,
    val isShizukuAvailable: Boolean = false,
    val hasShizukuPermission: Boolean = false,
    val whitelist: Set<String> = emptySet(),
    val launcherGames: Set<String> = emptySet(),
    val userApps: List<AppInfo> = emptyList(),
    val systemApps: List<AppInfo> = emptyList(),

    /** Apps FrameX holds suspended right now; only meaningful while Gaming Mode is active. */
    val suspendedPackages: Set<String> = emptySet(),

    /** Apps that hold a default role; kept running unless the user overrides it. */
    val protectedRoles: Map<String, ProtectionRole> = emptyMap(),
    val roleOverrides: Set<String> = emptySet(),

    /** Whether per-app switches flipped during a session are saved to the whitelist. */
    val rememberLiveAppChoices: Boolean = false,
    val metricsState: MetricsState = MetricsState(),
    val fixedPerformanceMode: Boolean = false,
    val deepFreezeEnabled: Boolean = false,
    val hasSeenDeepFreezeNotice: Boolean = false,
    val activeGamingSession: ActiveGamingSession? = null,
    val maxRefreshRate: Int = 60,

    /** Read-only copy of the central permission state; granting happens on System Status. */
    val permissions: Map<AppPermission, Boolean> = emptyMap(),

    // Banner message
    val bannerMessage: UiText? = null,

    // Optimization Sliders state
    val isBoostingRam: Boolean = false,
    val showRamResult: Boolean = false,
    val isOptimizingNet: Boolean = false,
    val showPingResult: Boolean = false,
    val isResettingDefaults: Boolean = false,
    val showResetResult: Boolean = false,
    val activeLatencyDiagnostic: Int? = null,

    /** Apps Android reports as suspended; offered for restore when no session runs. */
    val suspendedAppsCount: Int = 0,
    val isRestoringSuspended: Boolean = false,

    // Dialog & Modal visibility states
    val showAddGameSheet: Boolean = false,
    val configGamePkg: String? = null,
    val activeDeployingGamePkg: String? = null
)

/**
 * Everything the per-app switches need. A switch that is on means the app keeps running: while
 * Gaming Mode is active that is the live state, otherwise it is the saved whitelist.
 */
@Immutable
data class AppSwitchState(
    val whitelist: Set<String>,
    val suspendedPackages: Set<String>,
    val protectedRoles: Map<String, ProtectionRole>,
    val roleOverrides: Set<String>,
    val sessionActive: Boolean,
    val rememberChoice: Boolean
) {
    /** Outside a session an app keeps running if whitelisted, or if it holds a role and was not overridden. */
    fun keepRunning(apps: List<AppInfo>): Set<String> =
        if (sessionActive) {
            apps.mapNotNullTo(HashSet()) { app -> app.packageName.takeIf { it !in suspendedPackages } }
        } else {
            apps.mapNotNullTo(HashSet()) { app ->
                val pkg = app.packageName
                pkg.takeIf { it in whitelist || (it in protectedRoles && it !in roleOverrides) }
            }
        }

    fun suspendedCount(apps: List<AppInfo>): Int = apps.count { it.packageName in suspendedPackages }
}

/**
 * Unidirectional UI events for Performance screen interactions.
 */
sealed interface PerformanceUiEvent {
    data class ToggleLauncherGame(val packageName: String) : PerformanceUiEvent
    data class ToggleDeepFreeze(val enabled: Boolean) : PerformanceUiEvent
    data object DismissDeepFreezeNotice : PerformanceUiEvent

    /** One app's switch: suspends or restores it live during a session, else edits the saved choice. */
    data class SetAppSwitch(val packageName: String, val keepRunning: Boolean) : PerformanceUiEvent
    data class SetRememberLiveAppChoices(val remember: Boolean) : PerformanceUiEvent

    data object EnableGamingMode : PerformanceUiEvent
    data object DisableGamingMode : PerformanceUiEvent
    data class LaunchGame(val packageName: String) : PerformanceUiEvent

    data object BoostRam : PerformanceUiEvent
    data object CheckPing : PerformanceUiEvent
    data object ResetDefaults : PerformanceUiEvent
    data object RestoreSuspendedApps : PerformanceUiEvent

    data object RefreshInstalledApps : PerformanceUiEvent
    data class SetAddGameSheetVisible(val visible: Boolean) : PerformanceUiEvent
    data class SetConfigGamePkg(val packageName: String?) : PerformanceUiEvent
    data class SetDeployingGamePkg(val packageName: String?) : PerformanceUiEvent
    data class SetGameConfigBoostRam(val packageName: String, val enabled: Boolean) : PerformanceUiEvent
}

/**
 * One-shot UI effects.
 */
sealed interface PerformanceUiEffect {
    data class ShowToast(
        @androidx.annotation.StringRes val messageResId: Int,
        val formatArgs: List<Any> = emptyList()
    ) : PerformanceUiEffect

    /** Brings the Game Launcher section into view, e.g. when activation needs a game first. */
    data object ScrollToGameLauncher : PerformanceUiEffect
}

data class SystemSettingsGroup(
    val fixedPerformanceMode: Boolean,
    val deepFreezeEnabled: Boolean,
    val hasSeenDeepFreezeNotice: Boolean,
    val rememberLiveAppChoices: Boolean
)

data class LiveAppsGroup(
    val suspendedPackages: Set<String>,
    val protectedRoles: Map<String, ProtectionRole>,
    val roleOverrides: Set<String>
)

data class ShizukuAndGamingGroup(
    val gamingState: GamingModeState,
    val isShizukuAvailable: Boolean,
    val hasShizukuPermission: Boolean,
    val whitelist: Set<String>,
    val launcherGames: Set<String>
)

data class Tuple4<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)

data class DialogStateGroup(
    val showAddGameSheet: Boolean,
    val configGamePkg: String?,
    val activeDeployingGamePkg: String?
)

data class ActionStateGroup(
    val isBoostingRam: Boolean,
    val showRamResult: Boolean,
    val isOptimizingNet: Boolean,
    val showPingResult: Boolean,
    val isResettingDefaults: Boolean,
    val showResetResult: Boolean,
    val activeLatencyDiagnostic: Int?
)

@Immutable
data class RecoveryStateGroup(
    val suspendedAppsCount: Int,
    val isRestoring: Boolean
)

@Immutable
data class IntermediateUiState(
    val userApps: List<AppInfo>,
    val systemApps: List<AppInfo>,
    val activeSession: ActiveGamingSession?,
    val bannerMessage: UiText?,
    val actions: ActionStateGroup,
    val dialogs: DialogStateGroup,
    val permissions: Map<AppPermission, Boolean>,
    val recovery: RecoveryStateGroup
)
