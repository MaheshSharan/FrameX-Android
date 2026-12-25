package com.framex.app.ui.screens.performance

import androidx.compose.runtime.Immutable
import javax.inject.Inject
import javax.inject.Singleton

internal const val SECONDS_PER_MINUTE = 60

/**
 * Processor load around a sixty-second dial. [loads] is indexed by dial slot, and the newest
 * [litCount] slots up to [newestSlot] belong to the current run. The others hold what was there
 * before, or null when the hand has never reached them.
 */
@Immutable
data class CpuMinute(
    val loads: List<Int?> = List(SECONDS_PER_MINUTE) { null },
    val newestSlot: Int = 0,
    val litCount: Int = 0
) {
    val latest: Int? get() = if (litCount > 0) loads[newestSlot] else null

    /** Seconds since the hand passed [slot]. */
    fun ageOf(slot: Int): Int = (newestSlot - slot + SECONDS_PER_MINUTE) % SECONDS_PER_MINUTE

    /** False for a spoke left from before a pause, which must not pass for a recent reading. */
    fun isLit(slot: Int): Boolean = ageOf(slot) < litCount
}

/**
 * Writes one load per second around the dial. A singleton, so the ring is still there when the
 * screen is opened again; readings from before the pause stay, unlit, until the hand returns.
 */
@Singleton
class CpuMinuteRecorder @Inject constructor() {

    private val loads = arrayOfNulls<Int>(SECONDS_PER_MINUTE)
    private var slot = SECONDS_PER_MINUTE - 1
    private var litCount = 0
    private var lastAtMs = 0L

    @Synchronized
    fun add(percent: Int, atMs: Long): CpuMinute {
        if (atMs - lastAtMs > MAX_GAP_MS) litCount = 0
        lastAtMs = atMs
        slot = (slot + 1) % SECONDS_PER_MINUTE
        loads[slot] = percent.coerceIn(0, 100)
        litCount = (litCount + 1).coerceAtMost(SECONDS_PER_MINUTE)
        return CpuMinute(loads.toList(), slot, litCount)
    }

    private companion object {
        const val MAX_GAP_MS = 3_000L
    }
}
