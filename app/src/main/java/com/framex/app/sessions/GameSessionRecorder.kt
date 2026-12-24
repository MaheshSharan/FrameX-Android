package com.framex.app.sessions

import com.framex.app.metrics.MetricsState
import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import com.framex.app.gaming.GamingModeEngine
import com.framex.app.metrics.MetricsEngine
import com.framex.app.metrics.RecordableMetric
import com.framex.app.metrics.ScreenState
import com.framex.app.repository.SettingsRepository
import com.framex.app.utils.FrameXLog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Records each Gaming Mode session when the person turned recent sessions on.
 *
 * It adds no collectors of its own: it asks [MetricsEngine] for the modules of the metrics the
 * person picked, takes the engine's latest state once a second and keeps a reference to it. The
 * timeline and its summary are written once, when the session ends. Nothing runs while the
 * setting is off or Gaming Mode is not active.
 */
@Singleton
class GameSessionRecorder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val engine: GamingModeEngine,
    private val metricsEngine: MetricsEngine,
    private val history: SessionHistoryRepository,
    private val screenState: ScreenState
) {
    /** Follows [scope] for as long as it lives; the foreground Gaming Mode service owns it. */
    fun attach(scope: CoroutineScope): Job = scope.launch {
        combine(settings.recentSessionsEnabled, settings.isGamingModeActiveFlow) { enabled, active -> enabled && active }
            .distinctUntilChanged()
            // The metric choice is read once, so changing it mid-game does not split the session.
            .collectLatest { recording -> if (recording) record(settings.recentSessionMetrics.value) }
    }

    private suspend fun record(metricIds: Set<String>) {
        val metrics = RecordableMetric.entries.filter { it.id in metricIds }.toSet()
        var packageName = ""
        val startedAtMs = System.currentTimeMillis()
        val startedElapsed = SystemClock.elapsedRealtime()
        val totals = SessionSummaryAccumulator()
        val timeline = ArrayList<MetricsEngine.MetricsSnapshot>(INITIAL_CAPACITY)
        metricsEngine.setScreenOverrideModules(metrics.flatMap { it.engineModules }.toSet(), REQUESTER_KEY)
        try {
            while (true) {
                delay(SAMPLE_INTERVAL_MS)
                // The engine is paused then, so a sample would only repeat a stale reading.
                if (!screenState.isOn.value) continue
                // The engine sets the game a moment after the active flag, so it is read per tick.
                engine.activeGamePackage.value?.let { packageName = it }
                val state = metricsEngine.metricsState.value
                totals.add(state.fps, state.thermalCpuC.takeIf { it > 0f } ?: state.batteryTempC, state.batteryLevel)
                if (timeline.size < MAX_SAMPLES) timeline.add(MetricsEngine.MetricsSnapshot(System.currentTimeMillis(), state.forTimeline()))
            }
        } finally {
            // Runs on cancellation too, which is how a session end reaches this block.
            withContext(NonCancellable) {
                metricsEngine.setScreenOverrideModules(emptySet(), REQUESTER_KEY)
                val seconds = ((SystemClock.elapsedRealtime() - startedElapsed) / 1000L).toInt()
                // Only a session tied to a game is kept; Gaming Mode on its own is not a session.
                if (packageName.isNotEmpty() && seconds >= MIN_SESSION_SEC && totals.sampleCount >= MIN_SAMPLES) {
                    val summary = totals.build(startedAtMs, seconds, packageName, labelOf(packageName), metricIds)
                    history.add(summary, timeline)
                }
            }
        }
    }

    /** Only what the timeline file keeps, so a long session does not hold whole engine states. */
    private fun MetricsState.forTimeline() = MetricsState(
        fps = fps,
        frameTimeMs = frameTimeMs,
        thermalCpuC = thermalCpuC,
        batteryTempC = batteryTempC,
        batteryLevel = batteryLevel,
        powerWatts = powerWatts,
        cpuPercentage = cpuPercentage,
        cpuMhz = cpuMhz,
        cpuClusters = cpuClusters
    )

    private fun labelOf(packageName: String): String {
        if (packageName.isEmpty()) return ""
        return try {
            val info = context.packageManager.getApplicationInfo(packageName, 0)
            context.packageManager.getApplicationLabel(info).toString()
        } catch (e: PackageManager.NameNotFoundException) {
            FrameXLog.w("No label for $packageName", e, tag = TAG)
            packageName
        }
    }

    private companion object {
        const val TAG = "GameSessionRecorder"
        const val REQUESTER_KEY = "session_summary"
        const val SAMPLE_INTERVAL_MS = 1_000L
        const val MIN_SESSION_SEC = 60
        const val MIN_SAMPLES = 30
        const val INITIAL_CAPACITY = 1_800

        /** Four hours at one sample a second; a longer session keeps its first four hours. */
        const val MAX_SAMPLES = 14_400
    }
}
