package com.framex.app.ui.screens.performance.sections

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.SettingsInputAntenna
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.framex.app.R
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.framex.app.ui.screens.performance.components.SliderEffects
import com.framex.app.ui.screens.performance.components.SwipeToActivate

@Composable
fun OptimizationSlidersSection(
    isBoostingRam: Boolean,
    showRamResult: Boolean,
    isOptimizingNet: Boolean,
    showPingResult: Boolean,
    isResettingDefaults: Boolean,
    showResetResult: Boolean,
    onBoostRam: () -> Unit,
    onCheckPing: () -> Unit,
    onResetDefaults: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.padding(horizontal = 24.dp)) {
        Text(
            stringResource(R.string.perf_opt_section),
            style = MaterialTheme.typography.labelSmall,
            color = Color.Gray,
            modifier = Modifier.padding(bottom = 12.dp, start = 4.dp)
        )

        SwipeToActivate(
            text = stringResource(R.string.perf_swipe_boost_ram),
            icon = Icons.Default.Bolt,
            palette = SliderEffects.SliderPalette.fromPrimary(MaterialTheme.colorScheme.primary),
            isBusy = isBoostingRam,
            showResult = showRamResult,
            onActivated = onBoostRam
        )

        Spacer(modifier = Modifier.height(14.dp))

        SwipeToActivate(
            text = stringResource(R.string.perf_swipe_check_ping),
            icon = Icons.Default.SettingsInputAntenna,
            palette = SliderEffects.SliderPalette.NetworkPing,
            isBusy = isOptimizingNet,
            showResult = showPingResult,
            busyText = stringResource(R.string.perf_swipe_checking),
            resultText = stringResource(R.string.perf_swipe_checked),
            onActivated = onCheckPing
        )

        Spacer(modifier = Modifier.height(14.dp))

        SwipeToActivate(
            text = stringResource(R.string.perf_swipe_reset_defaults),
            icon = Icons.Default.RestoreFromTrash,
            palette = SliderEffects.SliderPalette.ResetDefaults,
            isBusy = isResettingDefaults,
            showResult = showResetResult,
            busyText = stringResource(R.string.perf_swipe_resetting),
            resultText = stringResource(R.string.perf_swipe_reset_done),
            onActivated = onResetDefaults
        )

        Spacer(modifier = Modifier.height(24.dp))
    }
}
