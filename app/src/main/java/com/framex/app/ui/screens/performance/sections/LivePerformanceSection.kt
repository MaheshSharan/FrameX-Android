package com.framex.app.ui.screens.performance.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.framex.app.R
import com.framex.app.metrics.MetricReadStatus
import com.framex.app.metrics.MetricsState
import com.framex.app.ui.screens.performance.LoadSample
import com.framex.app.ui.screens.performance.components.CoreCells
import com.framex.app.ui.screens.performance.components.LoadTrace
import com.framex.app.ui.theme.FrameXBorders
import com.framex.app.ui.theme.FrameXShapes
import com.framex.app.ui.theme.FrameXSpacing
import java.util.Locale
import kotlin.math.roundToInt

private const val IDLE_FPS_CEILING = 5
private const val NO_READING = "\u2014"
private const val DIMMED = 0.35f
private val CardColor = Color(0xFF0F1015)

/**
 * One instrument for the whole device: processor figures sit above the half of the trace they
 * belong to, memory figures below the other half. Every mark comes from a real reading.
 */
@Composable
fun LivePerformanceSection(metrics: MetricsState, history: List<LoadSample>, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    var secondsAgo by remember { mutableStateOf<Int?>(null) }
    val shown = history.getOrNull(history.lastIndex - (secondsAgo ?: 0))
    // Clock speeds and frame time have no history here, so they step back while the past is shown.
    val liveOnlyAlpha = if (secondsAgo == null) 1f else DIMMED

    Column(modifier = modifier.padding(horizontal = FrameXSpacing.XLarge)) {
        SectionHeader(secondsAgo)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(FrameXShapes.Card)
                .background(CardColor)
                .border(1.dp, FrameXBorders.CardStroke, FrameXShapes.Card)
                .padding(FrameXSpacing.Standard)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Reading(label = "CPU", value = shown?.cpuPercent?.let { "$it%" } ?: NO_READING)
                CoreCells(metrics.cpuClusters, accent, Modifier.alpha(liveOnlyAlpha))
            }
            // Time runs left to right in every language.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                LoadTrace(
                    samples = history,
                    selectedSecondsAgo = secondsAgo,
                    onSelect = { secondsAgo = it },
                    accent = accent,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp).height(128.dp)
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MemoryReading(shown)
                FrameTimeReading(metrics, Modifier.alpha(liveOnlyAlpha))
            }
        }
    }
}

@Composable
private fun SectionHeader(secondsAgo: Int?) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.perf_live_performance),
            style = MaterialTheme.typography.titleMedium,
            color = Color.White
        )
        Text(
            text = if (secondsAgo == null) {
                stringResource(R.string.perf_last_minute)
            } else {
                stringResource(R.string.perf_seconds_ago, secondsAgo)
            },
            style = MaterialTheme.typography.labelSmall,
            color = if (secondsAgo == null) Color.Gray else Color.White
        )
    }
}

@Composable
private fun MemoryReading(sample: LoadSample?) {
    val hasReading = sample != null && sample.ramTotalGb > 0f
    Reading(
        label = "RAM",
        value = if (hasReading) String.format(Locale.US, "%.1f GB", sample?.ramUsedGb) else NO_READING,
        detail = if (hasReading) String.format(Locale.US, "/ %.0f GB", sample?.ramTotalGb) else null
    )
}

/** FrameX's own screen hardly redraws, so a few frames a second is not a frame time to show. */
@Composable
private fun FrameTimeReading(metrics: MetricsState, modifier: Modifier = Modifier) {
    val hasReading = metrics.fps > IDLE_FPS_CEILING
    val isOld = metrics.fpsReadStatus == MetricReadStatus.Stale
    val milliseconds = if (hasReading) 1000f / metrics.fps else 0f
    Reading(
        label = stringResource(R.string.perf_frame_time_title),
        value = when {
            !hasReading -> NO_READING
            milliseconds < 10f -> String.format(Locale.US, "%.1f ms", milliseconds)
            else -> "${milliseconds.roundToInt()} ms"
        },
        detail = if (hasReading) stringResource(R.string.perf_approx_fps, metrics.fps) else null,
        alignment = Alignment.End,
        modifier = modifier.alpha(if (isOld) DIMMED else 1f)
    )
}

@Composable
private fun Reading(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    alignment: Alignment.Horizontal = Alignment.Start
) {
    Column(modifier = modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = alignment) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = Color.Gray, maxLines = 1)
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = Color.White,
            maxLines = 1
        )
        if (detail != null) {
            Text(text = detail, style = MaterialTheme.typography.labelSmall, color = Color.Gray, maxLines = 1)
        }
    }
}
