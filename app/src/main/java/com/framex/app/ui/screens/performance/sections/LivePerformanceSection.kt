package com.framex.app.ui.screens.performance.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.framex.app.R
import com.framex.app.metrics.MetricReadStatus
import com.framex.app.metrics.MetricsState
import com.framex.app.ui.screens.performance.CpuMinute
import com.framex.app.ui.screens.performance.components.CpuClockCard
import com.framex.app.ui.screens.performance.components.FpsLineCard
import com.framex.app.ui.screens.performance.components.RamTankCard
import com.framex.app.ui.theme.FrameXSpacing

private val CardGap = 12.dp
private val SquareCardHeight = 160.dp
private val WideCardHeight = 124.dp
private const val MAX_FONT_GROWTH = 1.6f

/** CPU, RAM and FPS as three separate cards, each drawn from real readings. */
@Composable
fun LivePerformanceSection(
    metrics: MetricsState,
    cpuMinute: CpuMinute,
    fpsHistory: List<Int>,
    modifier: Modifier = Modifier
) {
    // The cards hold text over drawings, so they grow with the font size instead of clipping it.
    val growth = LocalDensity.current.fontScale.coerceIn(1f, MAX_FONT_GROWTH)
    Column(
        modifier = modifier.padding(horizontal = FrameXSpacing.XLarge),
        verticalArrangement = Arrangement.spacedBy(CardGap)
    ) {
        Text(
            text = stringResource(R.string.perf_live_performance),
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
            modifier = Modifier.padding(start = 4.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(CardGap)) {
            CpuClockCard(minute = cpuMinute, modifier = Modifier.weight(1f).height(SquareCardHeight * growth))
            RamTankCard(
                usedGb = metrics.ramUsedGb,
                totalGb = metrics.ramTotalGb,
                modifier = Modifier.weight(1f).height(SquareCardHeight * growth)
            )
        }
        // Time runs left to right in every language.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            FpsLineCard(
                fps = metrics.fps,
                isStale = metrics.fpsReadStatus == MetricReadStatus.Stale,
                history = fpsHistory,
                modifier = Modifier.fillMaxWidth().height(WideCardHeight * growth)
            )
        }
    }
}
