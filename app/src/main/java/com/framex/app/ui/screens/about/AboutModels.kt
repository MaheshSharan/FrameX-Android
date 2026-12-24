package com.framex.app.ui.screens.about

import com.framex.app.ui.components.UiText
import androidx.compose.runtime.Immutable
import com.framex.app.R
import com.framex.app.update.AppUpdateInfo
import com.framex.app.update.DownloadState
import java.io.File

@Immutable
data class AboutUiState(
    val versionName: String = "",
    val versionCode: Long = 0L,
    val autoUpdateEnabled: Boolean = false,
    val seasonalEffectsEnabled: Boolean = true,
    val startOnBootEnabled: Boolean = false,
    val overlayTapToCollapse: Boolean = true,
    val thermalHistoryInGaming: Boolean = true,
    val overlayLongPressSwitch: Boolean = true,
    val recentSessionsEnabled: Boolean = false,
    val recentSessionMetrics: Set<String> = emptySet(),
    val isCheckingUpdate: Boolean = false,
    val statusMessage: UiText? = null,
    val updateInfoState: AppUpdateInfo? = null,
    val signatureErrorMessage: String? = null,
    val downloadState: DownloadState = DownloadState.Idle,
    val disableThermalThrottling: Boolean = false,
    val ramCachePreTrimEnabled: Boolean = true,
    val disablePhantomProcKiller: Boolean = true,
    val cpuPriorityLock: Boolean = true,
    val fixedPerformanceMode: Boolean = false,
    val networkFirewall: Boolean = false,
    val refreshRateLock: Boolean = false,
    val touchBoost: Boolean = false,
    /** Ids from [com.framex.app.gaming.catalog.GamingCommandCatalog] the device probe found
     *  both existing and writable. A toggle with none of its entries here is hidden entirely. */
    val capableCommandIds: Set<String> = emptySet(),
    val isRescanningDevice: Boolean = false,
    val maxRefreshRate: Int = 60,
    val hasCrashLog: Boolean = false,
    val pendingInstallApk: File? = null,
    val waitingForInstallPermission: Boolean = false
)

sealed interface AboutUiEvent {
    data class SetAutoUpdateCheck(val enabled: Boolean) : AboutUiEvent
    data class SetSeasonalEffects(val enabled: Boolean) : AboutUiEvent
    data class SetStartOnBoot(val enabled: Boolean) : AboutUiEvent
    data class SetOverlayTapToCollapse(val enabled: Boolean) : AboutUiEvent
    data class SetThermalHistory(val enabled: Boolean) : AboutUiEvent
    data class SetOverlayLongPressSwitch(val enabled: Boolean) : AboutUiEvent
    data class SetRecentSessions(val enabled: Boolean) : AboutUiEvent
    data class SetRecentSessionMetric(val metricId: String, val enabled: Boolean) : AboutUiEvent
    data object CheckForUpdates : AboutUiEvent
    data class SetDisableThermalThrottling(val enabled: Boolean) : AboutUiEvent
    data class SetRamCachePreTrim(val enabled: Boolean) : AboutUiEvent
    data class SetDisablePhantomProcKiller(val enabled: Boolean) : AboutUiEvent
    data class SetCpuPriorityLock(val enabled: Boolean) : AboutUiEvent
    data class SetFixedPerformanceMode(val enabled: Boolean) : AboutUiEvent
    data class SetNetworkFirewall(val enabled: Boolean) : AboutUiEvent
    data class SetRefreshRateLock(val enabled: Boolean) : AboutUiEvent
    data class SetTouchBoost(val enabled: Boolean) : AboutUiEvent
    data object RescanDevice : AboutUiEvent
    data object ShareCrashLog : AboutUiEvent
    data object ClearCrashLog : AboutUiEvent
    data class SetUpdateInfo(val info: AppUpdateInfo?) : AboutUiEvent
    data object DismissSignatureError : AboutUiEvent
    data class InstallDownloadedApk(val apkFile: File) : AboutUiEvent
    data object ResumeOrDownloadUpdate : AboutUiEvent
    data object CancelOrResetDownload : AboutUiEvent
    data object HandleSignatureMismatchUninstall : AboutUiEvent
    data object OnResumeCheckInstallPermission : AboutUiEvent
}

sealed interface AboutUiEffect {
    data class ShowToast(val message: String) : AboutUiEffect
    data object OpenUnknownSourcesSettings : AboutUiEffect
    data class InstallFailed(val reason: String) : AboutUiEffect
    data class OpenBrowser(val url: String) : AboutUiEffect
}
