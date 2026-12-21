package com.framex.app.sessions

import android.content.Context
import android.content.pm.PackageManager
import android.os.SystemClock
import com.framex.app.gaming.GamingModeEngine
import com.framex.app.metrics.MODULE_BATTERY_LEVEL
import com.framex.app.metrics.MODULE_FPS
import com.framex.app.metrics.MODULE_THERMAL
import com.framex.app.metrics.MetricsEngine
import com.framex.app.repository.SettingsRepository
import com.framex.app.utils.FrameXLog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps a summary of each Gaming Mode session when the person turned recording on.
 *
 * It adds no collectors of its own: it asks [MetricsEngine] for the FPS, thermal and battery
 * modules the overlay already uses, reads the latest value every [SAMPLE_INTERVAL_MS] and folds
 * it into a [SessionSummaryAccumulator]. Nothing runs while the setting is off or Gaming Mode is
 * not active, and the summary is written once, when the session ends.
 */
@Singleton
class GameSessionRecorder @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val engine: GamingModeEngine,
    private val metricsEngine: MetricsEngine,
    private val history: SessionHistoryRepository
) {
    /** Follows [scope] for as long as it lives; the foreground Gaming Mode service owns it. */
    fun attach(scope: CoroutineScope): Job = scope.launch {
        combine(settings.recentSessionsEnabled, settings.isGamingModeActiveFlow) { enabled, active ->
            enabled && active
        }
            .distinctUntilChanged()
            .collectLatest { recording -> if (recording) record() }
    }

    private suspend fun record() {
        var packageName = ""
        val startedAtMs = System.currentTimeMillis()
        val startedElapsed = SystemClock.elapsedRealtime()
        val totals = SessionSummaryAccumulator()
        metricsEngine.setScreenOverrideModules(MODULES, REQUESTER_KEY)
        try {
            while (true) {
                delay(SAMPLE_INTERVAL_MS)
                // The engine sets the game a moment after the active flag, so it is read per tick.
                engine.activeGamePackage.value?.let { packageName = it }
                val state = metricsEngine.metricsState.value
                totals.add(state.fps, state.thermalCpuC.takeIf { it > 0f } ?: state.batteryTempC, state.batteryLevel)
            }
        } finally {
            // Runs on cancellation too, which is how a session end reaches this block.
            withContext(NonCancellable) {
                metricsEngine.setScreenOverrideModules(emptySet(), REQUESTER_KEY)
                val seconds = ((SystemClock.elapsedRealtime() - startedElapsed) / 1000L).toInt()
                if (seconds >= MIN_SESSION_SEC && totals.sampleCount >= MIN_SAMPLES) {
                    history.add(totals.build(startedAtMs, seconds, packageName, labelOf(packageName)))
                }
            }
        }
    }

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
        const val SAMPLE_INTERVAL_MS = 2_000L
        const val MIN_SESSION_SEC = 60
        const val MIN_SAMPLES = 5
        val MODULES = setOf(MODULE_FPS, MODULE_THERMAL, MODULE_BATTERY_LEVEL)
    }
}
