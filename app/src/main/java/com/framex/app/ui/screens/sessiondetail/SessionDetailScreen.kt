package com.framex.app.ui.screens.sessiondetail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.framex.app.R
import com.framex.app.metrics.SessionRecordingConfig
import com.framex.app.ui.components.FrameXTopBar
import com.framex.app.ui.screens.sessiondetail.components.SessionFactsRow
import com.framex.app.ui.screens.sessionhistory.formatSessionStart
import com.framex.app.ui.screens.thermal.components.SessionSummaryMatrixCard
import com.framex.app.ui.screens.thermal.components.SynchronizedMetricCharts
import java.util.Locale

/**
 * One saved session: the same KPI card and synchronized charts the Thermal screen uses, read
 * from the session's stored timeline, with the axis counting from the start of play.
 */
@Composable
fun SessionDetailScreen(
    uiState: SessionDetailUiState,
    onNavigateBack: () -> Unit,
    onShare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val summary = uiState.summary
    val title = summary?.label?.ifEmpty { null } ?: stringResource(R.string.session_game_fallback)
    val hasTimeline = uiState.timeline.isNotEmpty()

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        FrameXTopBar(
            title = title,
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
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
            summary == null -> Unit
            else -> LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item(key = "kpi") {
                    val config = remember(summary) {
                        SessionRecordingConfig(
                            targetPackageName = summary.packageName.ifEmpty { null },
                            targetAppLabel = title,
                            selectedMetrics = uiState.metrics
                        )
                    }
                    SessionSummaryMatrixCard(
                        config = config,
                        kpiSummary = uiState.kpi,
                        sessionTimestamp = formatSessionStart(summary.startedAtMs, Locale.getDefault())
                    )
                }
                item(key = "facts") { SessionFactsRow(summary) }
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
    }
}
