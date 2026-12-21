package com.framex.app.sessions

import androidx.compose.runtime.Immutable

/**
 * What one finished Gaming Mode session is remembered by. Only totals are kept, never samples,
 * so a summary costs a few dozen bytes however long the session ran.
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
    val batteryDropPercent: Int?
)
