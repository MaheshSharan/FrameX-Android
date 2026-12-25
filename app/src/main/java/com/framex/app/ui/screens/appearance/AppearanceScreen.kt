package com.framex.app.ui.screens.appearance

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.framex.app.R
import com.framex.app.ui.components.FrameXTopBar
import com.framex.app.ui.screens.appearance.components.AppearancePreviewCard
import com.framex.app.ui.screens.appearance.components.ContainerStyleCard
import com.framex.app.ui.screens.appearance.components.OpacityCard
import com.framex.app.ui.screens.appearance.components.ThemeCard
import com.framex.app.ui.screens.appearance.components.TypographyCard
import com.framex.app.ui.theme.FrameXSpacing
import com.framex.app.ui.theme.PresetAccentColors

@Composable
fun AppearanceScreen(
    uiState: AppearanceUiState,
    onEvent: (AppearanceUiEvent) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    appThemeContent: @Composable () -> Unit = {}
) {
    val accentColors = PresetAccentColors
    val currentAccent = accentColors.getOrElse(uiState.colorIndex) { Color.White }
    val hasChanges = uiState.hasChanges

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
        ) {
            // Header with statusBarsPadding
            FrameXTopBar(
                title = stringResource(R.string.appearance_title),
                onNavigateBack = onNavigateBack
            )

            // Side by side when wide, so a landscape phone still has room for the options.
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                if (maxWidth > maxHeight) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        Column(modifier = Modifier.weight(1f).padding(start = 24.dp).verticalScroll(rememberScrollState())) {
                            Preview(uiState, onEvent, Modifier)
                            Spacer(modifier = Modifier.height(112.dp))
                        }
                        Options(uiState, onEvent, appThemeContent, Modifier.weight(1f))
                    }
                } else {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Preview(uiState, onEvent, Modifier.padding(horizontal = 24.dp))
                        Spacer(modifier = Modifier.height(20.dp))
                        Options(uiState, onEvent, appThemeContent)
                    }
                }
            }
        }

        // Bottom Sticky Action Bar with navigationBarsPadding
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.95f))
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            com.framex.app.ui.components.FrameXApplyButton(
                hasChanges = hasChanges,
                accentColor = currentAccent,
                onClick = { onEvent(AppearanceUiEvent.SaveChanges) },
                applyText = stringResource(R.string.appearance_apply_changes),
                appliedText = stringResource(R.string.appearance_applied),
                modifier = Modifier.widthIn(max = FrameXSpacing.MaxContentWidth)
            )
        }
    }
}

@Composable
private fun Preview(uiState: AppearanceUiState, onEvent: (AppearanceUiEvent) -> Unit, modifier: Modifier) {
    AppearancePreviewCard(
        uiState = uiState,
        onCycleBackground = { onEvent(AppearanceUiEvent.CyclePreviewBackground) },
        modifier = modifier
    )
}

@Composable
private fun Options(
    uiState: AppearanceUiState,
    onEvent: (AppearanceUiEvent) -> Unit,
    appThemeContent: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
    ) {
        appThemeContent()

        // Visibility / Opacity
        OpacityCard(
            opacity = uiState.opacity,
            colorIndex = uiState.colorIndex,
            onOpacityChange = { onEvent(AppearanceUiEvent.SetOpacity(it)) }
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Container Background & Border
        ContainerStyleCard(
            selectedBgColorIndex = uiState.bgColorIndex,
            selectedBorderColorIndex = uiState.borderColorIndex,
            accentColorIndex = uiState.colorIndex,
            onBgColorSelect = { onEvent(AppearanceUiEvent.SetBgColorIndex(it)) },
            onBorderColorSelect = { onEvent(AppearanceUiEvent.SetBorderColorIndex(it)) }
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Typography & Scale
        TypographyCard(
            textSizeIndex = uiState.textSize,
            scale = uiState.scale,
            useMonospace = uiState.useMonospace,
            accentColorIndex = uiState.colorIndex,
            onTextSizeSelect = { onEvent(AppearanceUiEvent.SetTextSize(it)) },
            onScaleChange = { onEvent(AppearanceUiEvent.SetScale(it)) },
            onMonospaceToggle = { onEvent(AppearanceUiEvent.SetMonospace(it)) }
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Theme Colors & Alerts
        ThemeCard(
            selectedColorIndex = uiState.colorIndex,
            selectedTextColorIndex = uiState.textColorIndex,
            cpuHotWarning = uiState.cpuHotWarning,
            onColorSelect = { onEvent(AppearanceUiEvent.SetColorIndex(it)) },
            onTextColorSelect = { onEvent(AppearanceUiEvent.SetTextColorIndex(it)) },
            onCpuHotWarningToggle = { onEvent(AppearanceUiEvent.SetCpuHotWarning(it)) }
        )

        Spacer(modifier = Modifier.height(112.dp)) // Extra clearance for sticky button
    }
}
