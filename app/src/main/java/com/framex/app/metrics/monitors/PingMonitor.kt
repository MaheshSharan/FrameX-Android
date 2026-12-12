package com.framex.app.metrics.monitors

import com.framex.app.metrics.MetricReadStatus
import com.framex.app.privilege.PrivilegeManager
import com.framex.app.utils.FrameXLog
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

data class PingResult(
    val pingMs: Int,
    val readStatus: MetricReadStatus
)

@Singleton
class PingMonitor @Inject constructor(
    private val privilegeManager: PrivilegeManager
) {
    companion object {
        private const val POLL_INTERVAL_MS = 2_000L
    }

    val ping: Flow<PingResult> = flow {
        while (true) {
            val output = if (privilegeManager.isReady.value) {
                try {
                    privilegeManager.execText("ping -c 1 -w 2 8.8.8.8")
                } catch (e: Exception) {
                    executePing()
                }
            } else {
                executePing()
            }

            val result = parsePingOutput(output)
            emit(result)
            delay(POLL_INTERVAL_MS)
        }
    }

    private fun parsePingOutput(output: String): PingResult {
        if (output.isBlank()) return PingResult(0, MetricReadStatus.EmptyOutput)

        return if (output.contains("time=")) {
            val ms = output.split("time=").getOrNull(1)
                ?.split(" ")?.getOrNull(0)
                ?.toFloatOrNull()
                ?.roundToInt() ?: 0
            if (ms > 0) {
                PingResult(ms, MetricReadStatus.Ok)
            } else {
                PingResult(0, MetricReadStatus.ParseFailed)
            }
        } else {
            PingResult(0, MetricReadStatus.NoData)
        }
    }

    private fun executePing(): String {
        var process: Process? = null
        return try {
            process = Runtime.getRuntime().exec(arrayOf("ping", "-c", "1", "-w", "2", "8.8.8.8"))
            if (!process.waitFor(4, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                FrameXLog.w("executePing timed out")
                return ""
            }
            process.inputStream.bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            FrameXLog.w("executePing failed", e)
            ""
        } finally {
            process?.destroy()
        }
    }
}
