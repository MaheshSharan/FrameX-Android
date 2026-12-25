package com.framex.app.metrics.monitors

import com.framex.app.metrics.MetricReadStatus
import com.framex.app.privilege.PrivilegeManager
import com.framex.app.utils.FrameXLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

@Singleton
class FpsMonitor @Inject constructor(
    private val privilegeManager: PrivilegeManager
) {
    data class FpsState(
        val fps: Int = 0,
        val jankyFrames: Int = 0,
        val totalFrames: Int = 0,
        val maxFrameTimeMs: Int = 0,
        val readStatus: MetricReadStatus = MetricReadStatus.Loading
    )

    /** Outcome of one poll: what to emit and what the loop carries into the next poll. */
    internal data class PollStep(
        val emit: FpsState,
        val useRingBuffer: Boolean,
        val timestatsMisses: Int,
        val lastKnownFps: Int
    )

    val fpsState: Flow<FpsState> = flow {
        var initialized = false
        var useRingBuffer = false
        var timestatsMisses = 0
        var lastKnownFps = 0

        while (true) {
            if (!privilegeManager.isReady.value) {
                initialized = false
                useRingBuffer = false
                timestatsMisses = 0
                lastKnownFps = 0
                emit(FpsState(readStatus = MetricReadStatus.NoShizuku))
            } else {
                try {
                    if (!initialized) {
                        privilegeManager.execText(CMD_TIMESTATS_RESET)
                        initialized = true
                        emit(FpsState(fps = lastKnownFps, readStatus = MetricReadStatus.Loading))
                    } else {
                        val step = poll(useRingBuffer, timestatsMisses, lastKnownFps)
                        useRingBuffer = step.useRingBuffer
                        timestatsMisses = step.timestatsMisses
                        lastKnownFps = step.lastKnownFps
                        emit(step.emit)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    FrameXLog.w("FPS poll failed", e, tag = TAG)
                    emit(FpsState(fps = lastKnownFps, readStatus = MetricReadStatus.ParseFailed))
                }
            }
            delay(POLL_INTERVAL_MS)
        }
    }.onCompletion {
        // SurfaceFlinger keeps counting frames until told to stop.
        withContext(NonCancellable) {
            if (privilegeManager.isReady.value) privilegeManager.execText(CMD_TIMESTATS_DISABLE)
        }
    }

    private suspend fun poll(useRingBuffer: Boolean, misses: Int, lastKnownFps: Int): PollStep {
        if (useRingBuffer) {
            val ring = parseRingBuffer(privilegeManager.execText(CMD_RING_BUFFER_SLICE), lastKnownFps)
            return nextStep(null, ring, TIMESTATS_MISS_LIMIT, lastKnownFps)
        }
        val timestats = parseTimestats(privilegeManager.execText(CMD_TIMESTATS_DUMP), lastKnownFps)
        if (timestats != null) {
            if (System.currentTimeMillis() % TIMESTATS_RESET_PERIOD_MS < TIMESTATS_RESET_WINDOW_MS) {
                privilegeManager.execText(CMD_TIMESTATS_RESET)
            }
            return nextStep(timestats, null, misses, lastKnownFps)
        }
        val ring = parseRingBuffer(privilegeManager.execText(CMD_RING_BUFFER_SLICE), lastKnownFps)
        return nextStep(null, ring, misses, lastKnownFps)
    }

    companion object {
        private const val TAG = "FpsMonitor"
        private const val POLL_INTERVAL_MS = 1000L
        private const val CMD_TIMESTATS_RESET = "dumpsys SurfaceFlinger --timestats -clear -enable"
        private const val CMD_TIMESTATS_DISABLE = "dumpsys SurfaceFlinger --timestats -disable"
        private const val CMD_TIMESTATS_DUMP = "dumpsys SurfaceFlinger --timestats -dump"
        private const val CMD_RING_BUFFER_SLICE =
            "dumpsys SurfaceFlinger | sed -n '/FPS ring buffer:/,+12p'"

        private const val TIMESTATS_RESET_PERIOD_MS = 3000L
        private const val TIMESTATS_RESET_WINDOW_MS = 1000L

        /**
         * A blank timestats dump is normal right after a reset. Only a run of dumps that the
         * ring buffer answered with a live reading means timestats is unsupported here.
         */
        private const val TIMESTATS_MISS_LIMIT = 3

        /** Ring entries arrive about once a second; an older newest entry means nothing draws. */
        private const val RING_STALE_MS = 3500L
        private const val MAX_FRAME_TIME_MS = 250
        private const val NANOS_PER_MS = 1_000_000L
        private const val MS_PER_DAY = 86_400_000L
        private const val MS_PER_HOUR = 3_600_000L
        private const val MS_PER_MINUTE = 60_000L
        private const val MS_PER_SECOND = 1000L

        private val FPS_REGEX = Regex("averageFPS\\s*=\\s*([0-9.]+)")
        private val JANKY_REGEX = Regex("missedFrames\\s*=\\s*([0-9]+)")
        private val TOTAL_FRAMES_REGEX = Regex("totalFrames\\s*=\\s*([0-9]+)")
        private val RING_ENTRY_REGEX = Regex(
            "(?:(\\d{1,2}):(\\d{2}):(\\d{2})\\.(\\d{3})\\s+)?fps=([0-9.]+)(?:[^\\n]*?max=([0-9.]+))?"
        )

        /**
         * Chooses what to emit from one poll. A reading from the ring buffer only counts as a
         * timestats miss when it is live, so a stale or missing ring never switches the source.
         */
        internal fun nextStep(
            timestats: FpsState?,
            ring: FpsState?,
            misses: Int,
            lastKnownFps: Int
        ): PollStep {
            if (timestats != null) {
                return PollStep(timestats, false, 0, rememberFps(timestats, lastKnownFps))
            }
            if (ring == null) {
                return PollStep(emptyState(lastKnownFps), misses >= TIMESTATS_MISS_LIMIT, misses, lastKnownFps)
            }
            val nextMisses = if (ring.readStatus == MetricReadStatus.Ok) misses + 1 else misses
            return PollStep(
                emit = ring,
                useRingBuffer = nextMisses >= TIMESTATS_MISS_LIMIT,
                timestatsMisses = nextMisses,
                lastKnownFps = rememberFps(ring, lastKnownFps)
            )
        }

        private fun rememberFps(state: FpsState, lastKnownFps: Int): Int =
            if (state.readStatus == MetricReadStatus.Ok && state.fps > 0) state.fps else lastKnownFps

        private fun emptyState(lastKnownFps: Int) = FpsState(
            fps = lastKnownFps,
            readStatus = if (lastKnownFps > 0) MetricReadStatus.Stale else MetricReadStatus.EmptyOutput
        )

        internal fun parseTimestats(output: String, lastKnownFps: Int = 0): FpsState? {
            if (output.isBlank()) return null
            val fpsMatch = FPS_REGEX.find(output) ?: return null
            val parsed = fpsMatch.groupValues[1].toFloatOrNull()?.roundToInt() ?: 0
            val janky = JANKY_REGEX.find(output)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            val total = TOTAL_FRAMES_REGEX.find(output)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            val effectiveFps = if (parsed > 0) parsed else lastKnownFps
            return FpsState(
                fps = effectiveFps,
                jankyFrames = janky,
                totalFrames = total,
                maxFrameTimeMs = estimateWorstFrameTimeMs(effectiveFps, janky),
                // No frames this window: the number shown is the previous one, not a live reading.
                readStatus = if (parsed > 0) MetricReadStatus.Ok else MetricReadStatus.Stale
            )
        }

        /**
         * Reads the newest `FPS ring buffer:` entry and returns null when none parsed. An entry
         * older than [RING_STALE_MS] against [nowOfDayMs] (device local time of day) comes back
         * as [MetricReadStatus.Stale] with the last known value, so an idle screen is not shown
         * as live.
         */
        internal fun parseRingBuffer(
            output: String,
            lastKnownFps: Int = 0,
            nowOfDayMs: Long = LocalTime.now().toNanoOfDay() / NANOS_PER_MS
        ): FpsState? {
            if (output.isBlank()) return null
            val groups = RING_ENTRY_REGEX.findAll(output).lastOrNull()?.groupValues ?: return null
            if (groups[1].isNotEmpty() && ageMs(groups, nowOfDayMs) > RING_STALE_MS) {
                return FpsState(fps = lastKnownFps, readStatus = MetricReadStatus.Stale)
            }
            val parsed = groups[5].toFloatOrNull()?.roundToInt() ?: 0
            val maxMs = groups[6].toFloatOrNull()?.roundToInt() ?: 0
            val effectiveFps = if (parsed > 0) parsed else lastKnownFps
            val frameTimeMs = if (maxMs > 0) {
                maxMs.coerceAtMost(MAX_FRAME_TIME_MS)
            } else {
                estimateWorstFrameTimeMs(effectiveFps, 0)
            }
            return FpsState(fps = effectiveFps, maxFrameTimeMs = frameTimeMs, readStatus = MetricReadStatus.Ok)
        }

        /**
         * Computes how old an entry is on a 24 h clock, so a midnight wrap still gives a small
         * age. An entry slightly ahead of this clock (zone change, skew) counts as fresh.
         */
        private fun ageMs(groups: List<String>, nowOfDayMs: Long): Long {
            val entryMs = groups[1].toLong() * MS_PER_HOUR + groups[2].toLong() * MS_PER_MINUTE +
                groups[3].toLong() * MS_PER_SECOND + groups[4].toLong()
            val diff = nowOfDayMs - entryMs
            return when {
                diff >= 0 -> diff
                diff > -MS_PER_DAY / 2 -> 0L
                else -> diff + MS_PER_DAY
            }
        }

        private fun estimateWorstFrameTimeMs(fps: Int, jankyFrames: Int): Int {
            if (fps <= 0) return 0
            val baseMs = MS_PER_SECOND.toFloat() / fps
            return if (jankyFrames > 0) {
                (baseMs * (1f + (jankyFrames.coerceAtMost(10) * 0.35f)))
                    .roundToInt()
                    .coerceAtMost(MAX_FRAME_TIME_MS)
            } else {
                baseMs.roundToInt()
            }
        }
    }
}
