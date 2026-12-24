package com.framex.app.ui.screens.sessiondetail

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.framex.app.R
import com.framex.app.sessions.GameSessionSummary
import com.framex.app.ui.components.FrameXTopBar
import com.framex.app.ui.screens.sessiondetail.components.KpiCell
import com.framex.app.ui.screens.sessiondetail.components.SessionHero
import com.framex.app.ui.screens.sessiondetail.components.SessionKpiCards
import com.framex.app.ui.screens.sessiondetail.components.oneDecimal
import com.framex.app.ui.screens.sessionhistory.components.GameIcon
import com.framex.app.ui.screens.sessionhistory.formatSessionStart
import com.framex.app.ui.screens.thermal.SessionKpiSummary
import com.framex.app.ui.screens.thermal.components.SynchronizedMetricCharts
import com.framex.app.ui.screens.thermal.formatDurationMinSec
import com.framex.app.ui.screens.thermal.rememberDurationFormats
import java.util.Locale

/**
 * One saved session: who and when, a verdict hero, performance and thermal cards, then the
 * Thermal screen's synchronized charts read from the session's stored timeline.
 */
@Composable
fun SessionDetailScreen(
    uiState: SessionDetailUiState,
    onNavigateBack: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val summary = uiState.summary
    val hasTimeline = uiState.timeline.isNotEmpty()

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        FrameXTopBar(
            title = stringResource(R.string.session_history_title),
            onNavigateBack = onNavigateBack,
            actions = {
                IconButton(onClick = onShare, enabled = hasTimeline, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.Outlined.IosShare,
                        contentDescription = stringResource(R.string.session_detail_share),
                        tint = if (hasTimeline) Color.White else Color.White.copy(alpha = 0.3f)
                    )
                }
            }
        )

        when {
            uiState.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.tertiary)
            }
            summary != null -> SessionDetailContent(uiState, summary, hasTimeline, Modifier.weight(1f))
            // Cleared or unknown session: there is nothing to show, so go back once loading ends.
            else -> LaunchedEffect(Unit) { onNavigateBack() }
        }
    }
}

@Composable
private fun SessionDetailContent(
    uiState: SessionDetailUiState,
    summary: GameSessionSummary,
    hasTimeline: Boolean,
    modifier: Modifier = Modifier
) {
    val kpi = uiState.kpi
    val durationFormats = rememberDurationFormats()
    val headerLine = "${formatSessionStart(summary.startedAtMs, Locale.getDefault())} \u00B7 " +
        formatDurationMinSec(summary.durationSec, durationFormats)
    val avgFps = if (hasTimeline) kpi.avgFps else summary.avgFps.toFloat()
    val peakTemp = if (hasTimeline) kpi.maxSocTempC else summary.peakTempC.toFloat()

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "header") { SessionHeader(summary, headerLine, uiState.deviceLine) }
        item(key = "hero") {
            SessionHero(
                avgFps = avgFps,
                refreshRateHz = fpsTarget(if (hasTimeline) kpi.maxFps else avgFps, uiState.maxRefreshRateHz),
                minFps = if (hasTimeline) kpi.minFps.oneDecimal() else "\u2014",
                peakTemp = peakTemp.oneDecimal()
            )
        }
        item(key = "kpis") {
            SessionKpiCards(
                performance = performanceCells(kpi, hasTimeline),
                thermal = thermalCells(kpi, summary, hasTimeline)
            )
        }
        if (hasTimeline) {
            item(key = "charts") {
                SynchronizedMetricCharts(
                    history = uiState.timeline,
                    selectedMetrics = uiState.metrics,
                    maxRefreshRateHz = uiState.maxRefreshRateHz,
                    elapsedAxis = true
                )
            }
        } else {
            item(key = "no_timeline") {
                Text(
                    text = stringResource(R.string.session_detail_no_timeline),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF9E9E9E),
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun SessionHeader(summary: GameSessionSummary, headerLine: String, deviceLine: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
        GameIcon(summary.packageName, size = 48)
        Spacer(modifier = Modifier.width(14.dp))
        Column {
            Text(
                text = summary.label.ifEmpty { summary.packageName },
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(text = headerLine, color = Color(0xFF9E9E9E), fontSize = 12.sp)
            if (deviceLine.isNotEmpty()) Text(text = deviceLine, color = Color(0xFF9E9E9E), fontSize = 12.sp)
        }
    }
}

private const val NO_VALUE = "\u2014"

/**
 * The frame rate the game was aiming for: the first common cap at or above what it reached, so a
 * 60 FPS game on a 120 Hz screen is judged against 60, never above the display's own rate.
 */
private fun fpsTarget(reachedFps: Float, displayHz: Int): Int =
    listOf(30, 60, 90, 120, 144, 165).firstOrNull { it >= reachedFps * 0.95f }?.coerceAtMost(displayHz) ?: displayHz

@Composable
private fun performanceCells(kpi: SessionKpiSummary, hasTimeline: Boolean): List<KpiCell> {
    fun v(x: Float) = if (hasTimeline) x.oneDecimal() else NO_VALUE
    return listOf(
        KpiCell(stringResource(R.string.session_kpi_max), v(kpi.maxFps), "FPS"),
        KpiCell(stringResource(R.string.session_kpi_min), v(kpi.minFps), "FPS"),
        KpiCell(stringResource(R.string.session_kpi_low), v(kpi.onePercentLowFps), "FPS", highlight = true),
        KpiCell(stringResource(R.string.session_kpi_jitter), v(kpi.jitterPercent), "%")
    )
}

@Composable
private fun thermalCells(kpi: SessionKpiSummary, summary: GameSessionSummary, hasTimeline: Boolean): List<KpiCell> {
    fun v(x: Float) = if (hasTimeline) x.oneDecimal() else NO_VALUE
    val avgPower = if (hasTimeline && kpi.avgPowerWatts > 0f) String.format(Locale.US, "%.2f", kpi.avgPowerWatts) else NO_VALUE
    return listOf(
        KpiCell(stringResource(R.string.session_kpi_soc_avg), v(kpi.avgSocTempC), "\u00B0C"),
        KpiCell(stringResource(R.string.session_kpi_battery_max), v(kpi.maxBatteryTempC), "\u00B0C"),
        KpiCell(stringResource(R.string.session_kpi_power_avg), avgPower, "W"),
        KpiCell(stringResource(R.string.session_fact_battery_used), summary.batteryDropPercent?.toString() ?: NO_VALUE, "%")
    )
}
