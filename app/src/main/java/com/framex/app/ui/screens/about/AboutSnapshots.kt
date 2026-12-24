package com.framex.app.ui.screens.about

import com.framex.app.ui.components.UiText
import com.framex.app.update.AppUpdateInfo
import com.framex.app.update.DownloadState
import java.io.File

/** Intermediate groups the About view model combines into one [AboutUiState]. */
internal data class SettingsSnapshot(
    val autoUpdate: Boolean,
    val seasonalEffects: Boolean,
    val startOnBoot: Boolean,
    val recentSessions: Boolean,
    val recentSessionMetrics: Set<String>,
    val overlayTapToCollapse: Boolean = true,
    val thermalHistory: Boolean = true,
    val overlayLongPressSwitch: Boolean = true
)

internal data class CommonSnapshot(
    val tab: ExecutionCenterTab,
    val thermal: Boolean,
    val ram: Boolean,
    val phantom: Boolean,
    val cpu: Boolean
)

internal data class GenericSnapshot(
    val perf: Boolean,
    val net: Boolean,
    val refresh: Boolean,
    val touch: Boolean
)

internal data class ExecutionCenterSnapshot(
    val selectedTab: ExecutionCenterTab,
    val disableThermal: Boolean,
    val ramCachePreTrim: Boolean,
    val disablePhantom: Boolean,
    val cpuPriority: Boolean,
    val fixedPerf: Boolean,
    val networkFirewall: Boolean,
    val refreshRateLock: Boolean,
    val touchBoost: Boolean
)

internal data class Tuple6(
    val settings: SettingsSnapshot,
    val exec: ExecutionCenterSnapshot,
    val downloadState: DownloadState,
    val actions: UpdateActionSnapshot,
    val versionName: String,
    val versionCode: Long
)

internal data class UpdateActionSnapshot(
    val isChecking: Boolean,
    val statusMsg: UiText?,
    val updateInfo: AppUpdateInfo?,
    val signatureError: String?,
    val hasCrashLog: Boolean,
    val pendingApk: File?,
    val waitingForInstall: Boolean
)
