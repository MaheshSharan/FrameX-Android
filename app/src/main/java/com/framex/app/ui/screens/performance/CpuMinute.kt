package com.framex.app.ui.screens.performance

import androidx.compose.runtime.Immutable

internal const val SECONDS_PER_MINUTE = 60

/** Processor load over the last minute, oldest first; the newest sits at [newestSlot] of the dial. */
@Immutable
data class CpuMinute(val loads: List<Int> = emptyList(), val newestSlot: Int = 0) {

    /** The load written at [slot], or null when the hand has not passed it yet. */
    fun loadAt(slot: Int): Int? = loads.getOrNull(loads.lastIndex - ageOf(slot))

    /** Seconds since the hand passed [slot]. */
    fun ageOf(slot: Int): Int = (newestSlot - slot + SECONDS_PER_MINUTE) % SECONDS_PER_MINUTE
}

/**
 * Writes one load per second around a sixty-second dial. It starts over after a pause, because
 * joining both sides of a gap would show a minute that never happened.
 */
internal class CpuMinuteRecorder {

    private val loads = ArrayDeque<Int>(SECONDS_PER_MINUTE)
    private var slot = -1
    private var lastAtMs = 0L

    fun add(percent: Int, atMs: Long): CpuMinute {
        if (atMs - lastAtMs > MAX_GAP_MS) {
            loads.clear()
            slot = -1
        }
        lastAtMs = atMs
        slot = (slot + 1) % SECONDS_PER_MINUTE
        if (loads.size == SECONDS_PER_MINUTE) loads.removeFirst()
        loads.addLast(percent.coerceIn(0, 100))
        return CpuMinute(loads.toList(), slot)
    }

    private companion object {
        const val MAX_GAP_MS = 3_000L
    }
}
