package com.framex.app.sessions

/**
 * Folds one reading per tick into running totals, so a session of any length needs constant
 * memory and each tick costs a handful of arithmetic operations.
 */
internal class SessionSummaryAccumulator {

    private var fpsSum = 0L
    private var fpsCount = 0
    private var peakTempC = 0f
    private var firstBatteryLevel = NO_LEVEL
    private var lastBatteryLevel = NO_LEVEL
    var sampleCount = 0
        private set

    /** Zero fps and temperature mean "no reading" and a negative level means "unknown". */
    fun add(fps: Int, tempC: Float, batteryLevel: Int) {
        sampleCount++
        if (fps > 0) {
            fpsSum += fps
            fpsCount++
        }
        if (tempC > peakTempC) peakTempC = tempC
        if (batteryLevel >= 0) {
            if (firstBatteryLevel == NO_LEVEL) firstBatteryLevel = batteryLevel
            lastBatteryLevel = batteryLevel
        }
    }

    fun build(
        startedAtMs: Long,
        durationSec: Int,
        packageName: String,
        label: String,
        metricIds: Set<String> = emptySet()
    ) = GameSessionSummary(
        startedAtMs = startedAtMs,
        durationSec = durationSec,
        packageName = packageName,
        label = label,
        avgFps = if (fpsCount > 0) (fpsSum / fpsCount).toInt() else 0,
        peakTempC = Math.round(peakTempC),
        batteryDropPercent = (firstBatteryLevel - lastBatteryLevel)
            .takeIf { firstBatteryLevel != NO_LEVEL && it > 0 },
        metricIds = metricIds
    )

    private companion object {
        const val NO_LEVEL = -1
    }
}
