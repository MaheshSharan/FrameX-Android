package com.framex.app.ui.screens.performance

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.framex.app.R
import com.framex.app.gaming.GamingModeState
import com.framex.app.ui.components.FrameXTopBar
import com.framex.app.ui.components.DeepFreezeSafeguardDialog
import com.framex.app.ui.screens.performance.dialogs.AddGameModal
import com.framex.app.ui.screens.performance.dialogs.DeployingGameModal
import com.framex.app.ui.screens.performance.dialogs.GameConfigModal
import com.framex.app.ui.screens.performance.dialogs.RamSuccessBanner
import com.framex.app.ui.screens.performance.sections.AppWhitelistSection
import com.framex.app.ui.screens.performance.sections.GameLauncherSection
import com.framex.app.ui.screens.performance.sections.SuspendedAppsSection
import com.framex.app.ui.screens.performance.sections.SystemAppsSection
import com.framex.app.ui.screens.performance.sections.HeroGamingCard
import com.framex.app.ui.screens.performance.sections.RequirementsSection
import com.framex.app.ui.screens.performance.sections.SystemHealthGaugesSection
import com.framex.app.ui.theme.FrameXSpacing
import com.framex.app.ui.theme.StatusGreen

@Composable
fun PerformanceScreen(
    uiState: PerformanceUiState,
    onEvent: (PerformanceUiEvent) -> Unit,
    getGameConfigBoostRam: (String) -> Boolean,
    setGameConfigBoostRam: (String, Boolean) -> Unit,
    onNavigateToPermissions: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState()
) {
    val shizukuReady = uiState.isShizukuAvailable && uiState.hasShizukuPermission
    val canActivate = shizukuReady
    var showDeepFreezeNotice by rememberSaveable { mutableStateOf(false) }

    val isActive = uiState.gamingState is GamingModeState.Active
    val isBusy = uiState.gamingState is GamingModeState.Enabling || uiState.gamingState is GamingModeState.Disabling

    val switchState = remember(
        uiState.whitelist,
        uiState.suspendedPackages,
        uiState.protectedRoles,
        uiState.roleOverrides,
        isActive,
        uiState.rememberLiveAppChoices
    ) {
        AppSwitchState(
            whitelist = uiState.whitelist,
            suspendedPackages = uiState.suspendedPackages,
            protectedRoles = uiState.protectedRoles,
            roleOverrides = uiState.roleOverrides,
            sessionActive = isActive,
            rememberChoice = uiState.rememberLiveAppChoices
        )
    }
    val onAppSwitch: (String, Boolean) -> Unit = { pkg, keepRunning ->
        onEvent(PerformanceUiEvent.SetAppSwitch(pkg, keepRunning))
    }

    val activeColor = StatusGreen
    val primaryRed = MaterialTheme.colorScheme.primary

    val progressTarget = when (val s = uiState.gamingState) {
        is GamingModeState.Enabling -> s.progress
        is GamingModeState.Disabling -> 0.5f
        else -> 0f
    }
    val animatedProgress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = tween(300),
        label = "progress"
    )

    val ramPercentage = if (uiState.metricsState.ramTotalGb > 0f) {
        (uiState.metricsState.ramUsedGb / uiState.metricsState.ramTotalGb * 100f).coerceIn(0f, 100f)
    } else {
        0f
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .widthIn(max = FrameXSpacing.MaxContentWidth)
                .fillMaxSize()
                .navigationBarsPadding()
        ) {
            // Header with statusBarsPadding
            item(key = "performance_header") {
                FrameXTopBar(
                    title = stringResource(R.string.performance_title),
                    onNavigateBack = onNavigateBack
                )
            }

            // Hero Gaming Mode card
            item(key = "hero_gaming_card") {
                HeroGamingCard(
                    gamingState = uiState.gamingState,
                    animatedProgress = animatedProgress,
                    canActivate = canActivate,
                    onCompleteSetup = onNavigateToPermissions,
                    isActive = isActive,
                    isBusy = isBusy,
                    activeColor = activeColor,
                    primaryRed = primaryRed,
                    activeSession = uiState.activeGamingSession,
                    onActivate = { if (canActivate) onEvent(PerformanceUiEvent.EnableGamingMode) },
                    onDeactivate = { onEvent(PerformanceUiEvent.DisableGamingMode) }
                )
                TextButton(onClick = onNavigateToSettings, modifier = Modifier.padding(horizontal = FrameXSpacing.XLarge)) {
                    Text(stringResource(R.string.gamefeatures_auto_title))
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Requirements & Status section
            item(key = "requirements_section") {
                RequirementsSection(
                    privilegeReady = shizukuReady,
                    permissions = uiState.permissions,
                    onOpenSystemStatus = onNavigateToPermissions
                )
                Spacer(modifier = Modifier.height(24.dp))
            }

            // System Health Gauges
            item(key = "system_health_gauges_section") {
                SystemHealthGaugesSection(
                    ramPercentage = ramPercentage,
                    cpuPercentage = uiState.metricsState.cpuPercentage?.toFloat(),
                    ramUsedGb = uiState.metricsState.ramUsedGb,
                    ramTotalGb = uiState.metricsState.ramTotalGb,
                    fps = uiState.metricsState.fps
                )
                Spacer(modifier = Modifier.height(24.dp))
            }

            // Optimization sliders
            item(key = "optimization_sliders_section") {
                com.framex.app.ui.screens.performance.sections.OptimizationSlidersSection(
                    isBoostingRam = uiState.isBoostingRam,
                    showRamResult = uiState.showRamResult,
                    isOptimizingNet = uiState.isOptimizingNet,
                    showPingResult = uiState.showPingResult,
                    isResettingDefaults = uiState.isResettingDefaults,
                    showResetResult = uiState.showResetResult,
                    onBoostRam = { onEvent(PerformanceUiEvent.BoostRam) },
                    onCheckPing = { onEvent(PerformanceUiEvent.CheckPing) },
                    onResetDefaults = { onEvent(PerformanceUiEvent.ResetDefaults) }
                )
            }

            // Game Launcher
            item(key = "game_launcher_section") {
                GameLauncherSection(
                    launcherGames = uiState.launcherGames,
                    userApps = uiState.userApps,
                    onAddGameClicked = { onEvent(PerformanceUiEvent.SetAddGameSheetVisible(true)) },
                    onGameConfigClicked = { pkg -> onEvent(PerformanceUiEvent.SetConfigGamePkg(pkg)) },
                    onRemoveGame = { pkg -> onEvent(PerformanceUiEvent.ToggleLauncherGame(pkg)) }
                )
                Spacer(modifier = Modifier.height(24.dp))
            }

            // Recovery for apps left suspended outside a session
            SuspendedAppsSection(
                suspendedCount = uiState.suspendedAppsCount,
                isRestoring = uiState.isRestoringSuspended,
                sessionBusy = uiState.gamingState !is GamingModeState.Idle,
                onRestore = { onEvent(PerformanceUiEvent.RestoreSuspendedApps) }
            )

            // App Whitelist
            AppWhitelistSection(
                userApps = uiState.userApps,
                switchState = switchState,
                onToggle = onAppSwitch,
                onRememberChoiceChange = { onEvent(PerformanceUiEvent.SetRememberLiveAppChoices(it)) }
            )

            // Deep Freeze and system apps
            SystemAppsSection(
                systemApps = uiState.systemApps,
                switchState = switchState,
                onToggle = onAppSwitch,
                onRememberChoiceChange = { onEvent(PerformanceUiEvent.SetRememberLiveAppChoices(it)) },
                deepFreezeEnabled = uiState.deepFreezeEnabled,
                onToggleDeepFreeze = { enabled ->
                    // The first time it is switched on, the safeguard notice asks first.
                    if (enabled && !uiState.hasSeenDeepFreezeNotice) {
                        showDeepFreezeNotice = true
                    } else {
                        onEvent(PerformanceUiEvent.ToggleDeepFreeze(enabled))
                    }
                }
            )
        }

        // Deep Freeze Safeguard Notice Dialog
        if (showDeepFreezeNotice) {
            DeepFreezeSafeguardDialog(
                onDismiss = { showDeepFreezeNotice = false },
                onConfirmEnable = {
                    onEvent(PerformanceUiEvent.ToggleDeepFreeze(true))
                    onEvent(PerformanceUiEvent.DismissDeepFreezeNotice)
                    showDeepFreezeNotice = false
                }
            )
        }

        // Floating Success Banner
        RamSuccessBanner(bannerText = uiState.bannerMessage)

        // Add Game Modal
        if (uiState.showAddGameSheet) {
            AddGameModal(
                userApps = uiState.userApps,
                launcherGames = uiState.launcherGames,
                onDismiss = { onEvent(PerformanceUiEvent.SetAddGameSheetVisible(false)) },
                onToggleLauncherGame = { pkg -> onEvent(PerformanceUiEvent.ToggleLauncherGame(pkg)) }
            )
        }

        // Per-Game Config Modal
        uiState.configGamePkg?.let { targetPkg ->
            GameConfigModal(
                pkg = targetPkg,
                userApps = uiState.userApps,
                getGameConfigBoostRam = getGameConfigBoostRam,
                setGameConfigBoostRam = setGameConfigBoostRam,
                onBoostClicked = { tPkg ->
                    onEvent(PerformanceUiEvent.SetConfigGamePkg(null))
                    onEvent(PerformanceUiEvent.SetDeployingGamePkg(tPkg))
                },
                onDismiss = { onEvent(PerformanceUiEvent.SetConfigGamePkg(null)) }
            )
        }

        // Deploying Game Modal
        uiState.activeDeployingGamePkg?.let { pkg ->
            DeployingGameModal(
                pkg = pkg,
                onAnimationComplete = { tPkg ->
                    onEvent(PerformanceUiEvent.SetDeployingGamePkg(null))
                    onEvent(PerformanceUiEvent.LaunchGame(tPkg))
                }
            )
        }
    }
}

/** Position of [game_launcher_section] in the list above: header, hero, requirements, gauges, sliders. */
internal const val GAME_LAUNCHER_ITEM_INDEX = 5
