package com.framex.app.metrics.monitors

import android.content.Context
import com.framex.app.metrics.MetricReadStatus
import com.framex.app.privilege.PrivilegeManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

@Singleton
class FpsMonitor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val privilegeManager: PrivilegeManager
) {
    data class FpsState(
        val fps: Int = 0,
        val jankyFrames: Int = 0,
        val totalFrames: Int = 0,
        val maxFrameTimeMs: Int = 0,
        val readStatus: MetricReadStatus = MetricReadStatus.Loading
    )

    val fpsState: Flow<FpsState> = flow {
        var initialized = false
        var useRingBufferFallback = false
        var lastKnownFps = 0

        while (true) {
            if (!privilegeManager.isReady.value) {
                initialized = false
                useRingBufferFallback = false
                lastKnownFps = 0
                emit(FpsState(fps = 0, readStatus = MetricReadStatus.NoShizuku))
            } else {
                try {
                    if (!initialized && !useRingBufferFallback) {
                        privilegeManager.execText(CMD_TIMESTATS_RESET)
                        initialized = true
                        emit(FpsState(fps = lastKnownFps, readStatus = MetricReadStatus.Loading))
                    } else if (useRingBufferFallback) {
                        val state = pollRingBuffer(lastKnownFps)
                        if (state.fps > 0) lastKnownFps = state.fps
                        emit(state)
                    } else {
                        val timestats = pollTimestats(lastKnownFps)
                        if (timestats != null) {
                            if (timestats.fps > 0) lastKnownFps = timestats.fps
                            emit(timestats)
                            if (System.currentTimeMillis() % 3000L < 1000L) {
                                privilegeManager.execText(CMD_TIMESTATS_RESET)
                            }
                        } else {
                            // Timestats unavailable (e.g. Android 17 / HyperOS 4); switch to ring buffer.
                            val fallback = pollRingBuffer(lastKnownFps)
                            if (fallback.readStatus == MetricReadStatus.Ok) {
                                useRingBufferFallback = true
                                if (fallback.fps > 0) lastKnownFps = fallback.fps
                            }
                            emit(fallback)
                        }
                    }
                } catch (_: Exception) {
                    emit(FpsState(fps = lastKnownFps, readStatus = MetricReadStatus.ParseFailed))
                }
            }
            delay(1000)
        }
    }

    private suspend fun pollTimestats(lastKnownFps: Int): FpsState? {
        val output = privilegeManager.execText(CMD_TIMESTATS_DUMP)
        return parseTimestats(output, lastKnownFps)
    }

    private suspend fun pollRingBuffer(lastKnownFps: Int): FpsState {
        val output = privilegeManager.execText(CMD_RING_BUFFER_SLICE)
        return parseRingBuffer(output, lastKnownFps)
            ?: FpsState(
                fps = lastKnownFps,
                readStatus = if (lastKnownFps > 0) MetricReadStatus.Ok else MetricReadStatus.EmptyOutput
            )
    }

    companion object {
        private const val CMD_TIMESTATS_RESET = "dumpsys SurfaceFlinger --timestats -clear -enable"
        private const val CMD_TIMESTATS_DUMP = "dumpsys SurfaceFlinger --timestats -dump"
        private const val CMD_RING_BUFFER_SLICE =
            "dumpsys SurfaceFlinger | sed -n '/FPS ring buffer:/,+12p'"

        private val FPS_REGEX = Regex("averageFPS\\s*=\\s*([0-9.]+)")
        private val JANKY_REGEX = Regex("missedFrames\\s*=\\s*([0-9]+)")
        private val TOTAL_FRAMES_REGEX = Regex("totalFrames\\s*=\\s*([0-9]+)")
        private val RING_ENTRY_REGEX = Regex("fps=([0-9.]+)(?:[^\\n]*?max=([0-9.]+))?")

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
                readStatus = MetricReadStatus.Ok
            )
        }

        internal fun parseRingBuffer(output: String, lastKnownFps: Int = 0): FpsState? {
            if (output.isBlank()) return null
            val lastMatch = RING_ENTRY_REGEX.findAll(output).lastOrNull() ?: return null
            val parsed = lastMatch.groupValues[1].toFloatOrNull()?.roundToInt() ?: 0
            val maxMs = lastMatch.groupValues.getOrNull(2)?.toFloatOrNull()?.roundToInt() ?: 0
            val effectiveFps = if (parsed > 0) parsed else lastKnownFps
            val frameTimeMs = if (maxMs > 0) maxMs.coerceAtMost(250) else estimateWorstFrameTimeMs(effectiveFps, 0)
            return FpsState(
                fps = effectiveFps,
                jankyFrames = 0,
                totalFrames = 0,
                maxFrameTimeMs = frameTimeMs,
                readStatus = MetricReadStatus.Ok
            )
        }

        private fun estimateWorstFrameTimeMs(fps: Int, jankyFrames: Int): Int {
            if (fps <= 0) return 0
            val baseMs = 1000f / fps.coerceAtLeast(1)
            return if (jankyFrames > 0) {
                (baseMs * (1f + (jankyFrames.coerceAtMost(10) * 0.35f))).roundToInt().coerceAtMost(250)
            } else {
                baseMs.roundToInt()
            }
        }
    }
}
