package com.framex.app.ui.screens.performance

import androidx.compose.runtime.Immutable

/** One second of processor and memory load; a null means there was no reading. */
@Immutable
data class LoadSample(
    val cpuPercent: Int?,
    val ramUsedGb: Float,
    val ramTotalGb: Float
) {
    val ramPercent: Int?
        get() = if (ramTotalGb > 0f) (ramUsedGb / ramTotalGb * 100f).toInt().coerceIn(0, 100) else null
}

/**
 * The last minute of load. It starts over after a pause, because joining the samples from both
 * sides of a gap would show a minute that never happened.
 */
internal class LoadHistory {

    private val samples = ArrayDeque<LoadSample>(LOAD_HISTORY_SECONDS)
    private var lastAtMs = 0L

    fun add(sample: LoadSample, atMs: Long): List<LoadSample> {
        if (atMs - lastAtMs > MAX_GAP_MS) samples.clear()
        lastAtMs = atMs
        if (samples.size == LOAD_HISTORY_SECONDS) samples.removeFirst()
        samples.addLast(sample)
        return samples.toList()
    }

    private companion object {
        const val MAX_GAP_MS = 3_000L
    }
}

internal const val LOAD_HISTORY_SECONDS = 60
