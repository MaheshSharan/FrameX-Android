package com.framex.app.ui.screens.thermal

import com.framex.app.metrics.thermalStatusLabel
import com.framex.app.metrics.MetricsEngine
import com.framex.app.metrics.MetricsState
import java.util.Locale
import kotlin.math.abs

/**
 * Pure single-pass O(N) KPI calculator for per-app session profiling:
 * Computes MAX/MIN/AVG FPS, Jitter %, 1% Low FPS, SoC Temp stats, High-Temp Duration,
 * Battery Temp Max, Power (W) Max/Min/Avg, and worst Frame Time (ms).
 */
fun computeSessionKpiSummary(
    snapshots: List<MetricsEngine.MetricsSnapshot>,
    highTempThresholdC: Float = SessionKpiSummary.HIGH_SOC_TEMP_THRESHOLD_C
): SessionKpiSummary {
    if (snapshots.isEmpty()) return SessionKpiSummary()

    val n = snapshots.size
    val fps = FpsAccumulator(n)
    val soc = SocAccumulator(highTempThresholdC)
    val power = PowerAccumulator()
    var maxBatteryC = 0f
    var maxFrameTime = 0

    for (i in 0 until n) {
        val s = snapshots[i].state
        fps.add(s.fps)
        soc.add(s.socOrBatteryC())
        power.add(s.powerWatts)
        if (s.frameTimeMs > maxFrameTime) maxFrameTime = s.frameTimeMs
        if (s.batteryTempC > maxBatteryC) maxBatteryC = s.batteryTempC
    }

    val durationSec = if (n >= 2) {
        ((snapshots.last().timestampMs - snapshots.first().timestampMs) / 1000L).toInt().coerceAtLeast(n)
    } else {
        n
    }
    return SessionKpiSummary(
        sampleCount = n,
        durationSec = durationSec,
        maxFps = fps.max.toFloat(),
        minFps = fps.min,
        avgFps = fps.average,
        jitterPercent = fps.jitterPercent(),
        onePercentLowFps = fps.onePercentLow(),
        avgSocTempC = soc.average,
        maxSocTempC = soc.max,
        minSocTempC = soc.min,
        highTempDurationSec = soc.highTempSec,
        maxBatteryTempC = maxBatteryC,
        avgPowerWatts = power.average,
        maxPowerWatts = power.max,
        minPowerWatts = power.min,
        maxFrameTimeMs = maxFrameTime
    )
}

/** Running FPS statistics; zero readings are gaps and are ignored. */
private class FpsAccumulator(capacity: Int) {
    private val valid = IntArray(capacity)
    private var count = 0
    private var sum = 0L
    private var previous = -1
    private var deltaSum = 0f
    private var deltaCount = 0
    var max = 0
        private set
    private var minRaw = Int.MAX_VALUE

    val min: Float get() = if (minRaw == Int.MAX_VALUE) 0f else minRaw.toFloat()
    val average: Float get() = if (count > 0) sum.toFloat() / count else 0f

    fun add(fps: Int) {
        if (fps <= 0) return
        valid[count++] = fps
        sum += fps
        if (fps > max) max = fps
        if (fps < minRaw) minRaw = fps
        if (previous > 0) {
            deltaSum += abs(fps - previous).toFloat()
            deltaCount++
        }
        previous = fps
    }

    /** Mean frame-to-frame change as a share of the average, capped to 0..100. */
    fun jitterPercent(): Float {
        if (average <= 0f || deltaCount == 0) return 0f
        return ((deltaSum / deltaCount / average) * 100f).coerceIn(0f, 100f)
    }

    /** Mean of the slowest 1% of samples, at least one. */
    fun onePercentLow(): Float {
        if (count == 0) return 0f
        valid.sort(0, count)
        val tailCount = (count / 100).coerceAtLeast(1)
        var tailSum = 0L
        for (idx in 0 until tailCount) tailSum += valid[idx]
        return tailSum.toFloat() / tailCount
    }
}

/** SoC temperature statistics, with the seconds spent at or above [highTempThresholdC]. */
private class SocAccumulator(private val highTempThresholdC: Float) {
    private var sum = 0f
    private var count = 0
    var max = 0f
        private set
    private var minRaw = Float.MAX_VALUE
    var highTempSec = 0
        private set

    val min: Float get() = if (minRaw == Float.MAX_VALUE) 0f else minRaw
    val average: Float get() = if (count > 0) sum / count else 0f

    fun add(tempC: Float) {
        if (tempC <= 0f) return
        sum += tempC
        count++
        if (tempC > max) max = tempC
        if (tempC < minRaw) minRaw = tempC
        if (tempC >= highTempThresholdC) highTempSec++
    }
}

/** Power draw statistics; non-positive readings mean no sensor and are ignored. */
private class PowerAccumulator {
    private var sum = 0f
    private var count = 0
    var max = 0f
        private set
    private var minRaw = Float.MAX_VALUE

    val min: Float get() = if (minRaw == Float.MAX_VALUE) 0f else minRaw
    val average: Float get() = if (count > 0) sum / count else 0f

    fun add(watts: Float) {
        if (watts <= 0f) return
        sum += watts
        count++
        if (watts > max) max = watts
        if (watts < minRaw) minRaw = watts
    }
}

fun buildDiagnosticSummaryText(
    state: MetricsState,
    snapshots: List<MetricsEngine.MetricsSnapshot>
): String {
    val kpi = computeSessionKpiSummary(
        snapshots.ifEmpty {
            listOf(MetricsEngine.MetricsSnapshot(System.currentTimeMillis(), state))
        }
    )
    val topProcess = state.topProcessName ?: "None"
    val statusText = thermalStatusLabel(state.thermalStatus)

    return """
### FrameX Performance & Thermal Diagnostic Report
- **Device**: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} (Android ${android.os.Build.VERSION.RELEASE}, API ${android.os.Build.VERSION.SDK_INT})
- **System Thermal State**: $statusText
- **FPS (Max / Avg / Min / 1% Low)**: ${String.format(Locale.US, "%.0f / %.1f / %.0f / %.1f FPS", kpi.maxFps, kpi.avgFps, kpi.minFps, kpi.onePercentLowFps)}
- **Frame Jitter**: ${String.format(Locale.US, "%.1f%%", kpi.jitterPercent)} (Max Frame Time: ${kpi.maxFrameTimeMs} ms)
- **SoC Temp (Max / Avg)**: ${String.format(Locale.US, "%.1f°C / %.1f°C", kpi.maxSocTempC, kpi.avgSocTempC)}
- **Battery Peak / Avg Power**: ${String.format(Locale.US, "%.1f°C / %.2f W", kpi.maxBatteryTempC, kpi.avgPowerWatts)}
- **Top Process**: $topProcess (${String.format(Locale.US, "%.0f%%", state.topProcessCpuPercent)})
""".trimIndent()
}
