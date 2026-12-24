package com.framex.app.ui.screens.about

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.framex.app.ui.components.SignatureMismatchDialog
import com.framex.app.ui.components.UpdateDialog
import com.framex.app.ui.screens.about.components.AboutHeroCard
import com.framex.app.ui.screens.about.components.AppUpdatesCard
import com.framex.app.ui.screens.about.components.CrashDiagnosticsCard
import com.framex.app.ui.screens.about.components.CreatorCard
import com.framex.app.ui.screens.about.components.LanguageCard
import com.framex.app.ui.screens.about.components.LegalDialogType
import com.framex.app.ui.screens.about.components.LegalInfoDialog
import com.framex.app.ui.screens.about.components.LegalListCard
import com.framex.app.ui.screens.about.components.PrivacyCommitmentCard
import com.framex.app.ui.screens.about.components.OverlaySettingsCard
import com.framex.app.ui.screens.about.components.SeasonalEffectsCard
import com.framex.app.ui.screens.about.components.RecentSessionsCard
import com.framex.app.ui.screens.about.components.StartOnBootCard
import com.framex.app.ui.seasonal.SeasonalConfig
import com.framex.app.ui.theme.FrameXSpacing

/**
 * About & Legal root screen.
 * Contains Hero section, Application Updates, Creator info,
 * Hardware Optimizations, Execution Center, and Legal resources with in-app dialogs.
 */
@Composable
fun AboutScreen(
    state: AboutUiState,
    onEvent: (AboutUiEvent) -> Unit,
    onNavigateBack: () -> Unit,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
    gameFeatures: @Composable () -> Unit = {}
) {
    var activeLegalDialog by remember { mutableStateOf<LegalDialogType?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = FrameXSpacing.MaxContentWidth)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            AboutHeroCard(
                versionName = state.versionName,
                versionCode = state.versionCode,
                onNavigateBack = onNavigateBack,
                onOpenUrl = onOpenUrl
            )

            Spacer(modifier = Modifier.height(20.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                AppUpdatesCard(
                    autoUpdateEnabled = state.autoUpdateEnabled,
                    isCheckingUpdate = state.isCheckingUpdate,
                    statusMessage = state.statusMessage,
                    versionName = state.versionName,
                    versionCode = state.versionCode,
                    onAutoUpdateToggled = { onEvent(AboutUiEvent.SetAutoUpdateCheck(it)) },
                    onCheckForUpdates = { onEvent(AboutUiEvent.CheckForUpdates) }
                )

                Spacer(modifier = Modifier.height(24.dp))

                CreatorCard(
                    onOpenUrl = onOpenUrl
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Hosted by the caller so this screen stays free of view models.
                gameFeatures()

                Spacer(modifier = Modifier.height(24.dp))

                LanguageCard()

                Spacer(modifier = Modifier.height(24.dp))
                StartOnBootCard(
                    enabled = state.startOnBootEnabled,
                    onToggle = { onEvent(AboutUiEvent.SetStartOnBoot(it)) }
                )

                Spacer(modifier = Modifier.height(24.dp))
                OverlaySettingsCard(
                    tapToCollapse = state.overlayTapToCollapse,
                    longPressSwitch = state.overlayLongPressSwitch,
                    onTapToCollapse = { onEvent(AboutUiEvent.SetOverlayTapToCollapse(it)) },
                    onLongPressSwitch = { onEvent(AboutUiEvent.SetOverlayLongPressSwitch(it)) }
                )

                Spacer(modifier = Modifier.height(24.dp))
                RecentSessionsCard(
                    enabled = state.recentSessionsEnabled,
                    selectedMetricIds = state.recentSessionMetrics,
                    onToggle = { onEvent(AboutUiEvent.SetRecentSessions(it)) },
                    onToggleMetric = { id, on -> onEvent(AboutUiEvent.SetRecentSessionMetric(id, on)) }
                )

                if (SeasonalConfig.isChristmasSeason()) {
                    Spacer(modifier = Modifier.height(24.dp))
                    SeasonalEffectsCard(
                        enabled = state.seasonalEffectsEnabled,
                        onToggle = { onEvent(AboutUiEvent.SetSeasonalEffects(it)) }
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                ExecutionCenterSection(
                    state = state,
                    onEvent = onEvent
                )

                Spacer(modifier = Modifier.height(24.dp))

                PrivacyCommitmentCard()

                Spacer(modifier = Modifier.height(24.dp))

                LegalListCard(
                    onSelectLegalItem = { type -> activeLegalDialog = type }
                )

                if (state.hasCrashLog) {
                    Spacer(modifier = Modifier.height(24.dp))
                    CrashDiagnosticsCard(
                        onShareCrashLog = { onEvent(AboutUiEvent.ShareCrashLog) },
                        onClearCrashLog = { onEvent(AboutUiEvent.ClearCrashLog) }
                    )
                }

                Spacer(modifier = Modifier.height(36.dp))
                Spacer(modifier = Modifier.navigationBarsPadding())
            }
        }

        AboutScreenDialogs(
            state = state,
            onEvent = onEvent
        )

        activeLegalDialog?.let { legalType ->
            LegalInfoDialog(
                type = legalType,
                onDismiss = { activeLegalDialog = null },
                onOpenUrl = onOpenUrl
            )
        }
    }
}

@Composable
private fun AboutScreenDialogs(
    state: AboutUiState,
    onEvent: (AboutUiEvent) -> Unit
) {
    state.updateInfoState?.let { info ->
        UpdateDialog(
            updateInfo = info,
            downloadState = state.downloadState,
            onDownloadAndInstallClicked = {
                onEvent(AboutUiEvent.ResumeOrDownloadUpdate)
            },
            onCancelDownload = {
                onEvent(AboutUiEvent.CancelOrResetDownload)
            },
            onRemindLaterClicked = {
                onEvent(AboutUiEvent.SetUpdateInfo(null))
                onEvent(AboutUiEvent.CancelOrResetDownload)
            }
        )
    }

    state.signatureErrorMessage?.let { msg ->
        SignatureMismatchDialog(
            errorMessage = msg,
            onUninstallClicked = {
                onEvent(AboutUiEvent.HandleSignatureMismatchUninstall)
            },
            onDismiss = {
                onEvent(AboutUiEvent.DismissSignatureError)
            }
        )
    }
}
