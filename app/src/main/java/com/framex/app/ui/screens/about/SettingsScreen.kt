package com.framex.app.ui.screens.about

import com.framex.app.ui.seasonal.FrameXLogo
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.DeviceThermostat
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.framex.app.R
import com.framex.app.ui.components.FrameXTopBar
import com.framex.app.ui.screens.about.components.CrashDiagnosticsCard
import com.framex.app.ui.screens.about.components.LanguageCard
import com.framex.app.ui.screens.about.components.OverlaySettingsCard
import com.framex.app.ui.screens.about.components.RecentSessionsCard
import com.framex.app.ui.screens.about.components.SeasonalEffectsCard
import com.framex.app.ui.screens.about.components.StartOnBootCard
import com.framex.app.ui.screens.about.components.ToggleSettingCard
import com.framex.app.ui.seasonal.SeasonalConfig
import com.framex.app.ui.theme.FrameXSpacing

private val SectionGap = 24.dp

/** Every switch in one place, grouped by what it affects. */
@Composable
fun SettingsScreen(
    state: AboutUiState,
    onEvent: (AboutUiEvent) -> Unit,
    onNavigateBack: () -> Unit,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier,
    gamingFirst: Boolean = false,
    gameFeatures: @Composable () -> Unit = {}
) {
    Box(
        modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(modifier = Modifier.widthIn(max = FrameXSpacing.MaxContentWidth).fillMaxSize()) {
            FrameXTopBar(title = stringResource(R.string.settings_title), onNavigateBack = onNavigateBack)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                AboutRow(versionName = state.versionName, onClick = onOpenAbout)
                Spacer(modifier = Modifier.height(SectionGap))
                if (gamingFirst) {
                    // Hosted by the caller so this screen stays free of view models.
                    gameFeatures()
                    Spacer(modifier = Modifier.height(SectionGap))
                    GamingSettings(state, onEvent)
                    Spacer(modifier = Modifier.height(SectionGap))
                    GeneralSettings(state, onEvent)
                } else {
                    GeneralSettings(state, onEvent)
                    Spacer(modifier = Modifier.height(SectionGap))
                    gameFeatures()
                    Spacer(modifier = Modifier.height(SectionGap))
                    GamingSettings(state, onEvent)
                }
                Spacer(modifier = Modifier.height(SectionGap))
                Spacer(modifier = Modifier.height(SectionGap).navigationBarsPadding())
            }
        }
    }
}

@Composable
private fun GeneralSettings(state: AboutUiState, onEvent: (AboutUiEvent) -> Unit) {
    LanguageCard()
    Spacer(modifier = Modifier.height(SectionGap))
    StartOnBootCard(
        enabled = state.startOnBootEnabled,
        onToggle = { onEvent(AboutUiEvent.SetStartOnBoot(it)) }
    )
    Spacer(modifier = Modifier.height(SectionGap))
    OverlaySettingsCard(
        tapToCollapse = state.overlayTapToCollapse,
        longPressSwitch = state.overlayLongPressSwitch,
        onTapToCollapse = { onEvent(AboutUiEvent.SetOverlayTapToCollapse(it)) },
        onLongPressSwitch = { onEvent(AboutUiEvent.SetOverlayLongPressSwitch(it)) }
    )
    if (SeasonalConfig.isChristmasSeason()) {
        Spacer(modifier = Modifier.height(SectionGap))
        SeasonalEffectsCard(
            enabled = state.seasonalEffectsEnabled,
            onToggle = { onEvent(AboutUiEvent.SetSeasonalEffects(it)) }
        )
    }
}

@Composable
private fun GamingSettings(state: AboutUiState, onEvent: (AboutUiEvent) -> Unit) {
    RecentSessionsCard(
        enabled = state.recentSessionsEnabled,
        selectedMetricIds = state.recentSessionMetrics,
        onToggle = { onEvent(AboutUiEvent.SetRecentSessions(it)) },
        onToggleMetric = { id, on -> onEvent(AboutUiEvent.SetRecentSessionMetric(id, on)) }
    )
    Spacer(modifier = Modifier.height(SectionGap))
    ToggleSettingCard(
        sectionTitleRes = R.string.thermal_history_section,
        titleRes = R.string.thermal_history_title,
        descriptionRes = R.string.thermal_history_desc,
        icon = Icons.Default.DeviceThermostat,
        enabled = state.thermalHistoryInGaming,
        onToggle = { onEvent(AboutUiEvent.SetThermalHistory(it)) }
    )
    Spacer(modifier = Modifier.height(SectionGap))
    ExecutionCenterSection(state = state, onEvent = onEvent)
    if (state.hasCrashLog) {
        Spacer(modifier = Modifier.height(SectionGap))
        CrashDiagnosticsCard(
            onShareCrashLog = { onEvent(AboutUiEvent.ShareCrashLog) },
            onClearCrashLog = { onEvent(AboutUiEvent.ClearCrashLog) }
        )
    }
}

@Composable
private fun AboutRow(versionName: String, onClick: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF0F1015)),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(accent.copy(alpha = 0.12f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                FrameXLogo(contentDescription = null, vectorScale = 1.4f, modifier = Modifier.size(32.dp))
            }
            Column(modifier = Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text(
                    text = stringResource(R.string.settings_about_row),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Text(text = "v$versionName", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
            }
            Icon(Icons.AutoMirrored.Filled.NavigateNext, contentDescription = null, tint = Color.Gray)
        }
    }
}
