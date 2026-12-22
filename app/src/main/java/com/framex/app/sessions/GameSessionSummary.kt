package com.framex.app.sessions

import androidx.compose.runtime.Immutable

/**
 * The headline numbers of one finished Gaming Mode session. The full timeline is kept in its
 * own file by [SessionHistoryRepository], so this list stays small however long sessions run.
 */
@Immutable
data class GameSessionSummary(
    val startedAtMs: Long,
    val durationSec: Int,
    /** Empty when Gaming Mode was started without a game. */
    val packageName: String,
    val label: String,
    val avgFps: Int,
    val peakTempC: Int,
    /** Null when the battery level did not drop, for example while charging. */
    val batteryDropPercent: Int?,
    /** Ids of the recorded metrics, as in [com.framex.app.metrics.RecordableMetric.id]. */
    val metricIds: Set<String> = emptySet()
)
