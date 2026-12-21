package com.framex.app.ui.screens.sessiondetail

import androidx.compose.runtime.Immutable
import com.framex.app.metrics.MetricsEngine
import com.framex.app.metrics.RecordableMetric
import com.framex.app.sessions.GameSessionSummary
import com.framex.app.ui.screens.thermal.SessionKpiSummary

@Immutable
data class SessionDetailUiState(
    val isLoading: Boolean = true,
    val summary: GameSessionSummary? = null,
    val timeline: List<MetricsEngine.MetricsSnapshot> = emptyList(),
    val kpi: SessionKpiSummary = SessionKpiSummary(),
    val metrics: Set<RecordableMetric> = emptySet(),
    val maxRefreshRateHz: Int = 60,
    /** "V2426 · Android 16": the session was recorded on this phone. */
    val deviceLine: String = ""
)
