package com.framex.app.ui.screens.sessiondetail

import com.framex.app.ui.screens.sessiondetail.downsampleForChart
import android.os.Build
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.framex.app.device.DeviceDiagnosticManager
import com.framex.app.metrics.RecordableMetric
import com.framex.app.sessions.SessionHistoryRepository
import com.framex.app.ui.screens.thermal.computeSessionKpiSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/** Loads one saved session and works out its KPIs once, off the main thread. */
@HiltViewModel
class SessionDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val history: SessionHistoryRepository,
    deviceDiagnosticManager: DeviceDiagnosticManager
) : ViewModel() {

    private val startedAtMs: Long = savedStateHandle.get<Long>(ARG_SESSION) ?: 0L
    private val maxRefreshRateHz = deviceDiagnosticManager.getMaxHardwareRefreshRate().toInt().coerceAtLeast(60)

    private val _uiState = MutableStateFlow(SessionDetailUiState(maxRefreshRateHz = maxRefreshRateHz))
    val uiState: StateFlow<SessionDetailUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val summary = history.find(startedAtMs)
            val timeline = history.timeline(startedAtMs)
            val (kpi, chartTimeline) = withContext(Dispatchers.Default) {
                computeSessionKpiSummary(timeline) to downsampleForChart(timeline)
            }
            _uiState.value = SessionDetailUiState(
                isLoading = false,
                summary = summary,
                timeline = chartTimeline,
                kpi = kpi,
                metrics = RecordableMetric.entries.filter { it.id in summary?.metricIds.orEmpty() }.toSet(),
                maxRefreshRateHz = maxRefreshRateHz,
                deviceLine = "${Build.MODEL} \u00B7 Android ${Build.VERSION.RELEASE}"
            )
        }
    }

    /** The saved CSV, or null when this session has none to share. */
    fun timelineFileOrNull(): File? = history.timelineFile(startedAtMs).takeIf { it.exists() }

    companion object {
        const val ARG_SESSION = "startedAt"
    }
}
