package com.framex.app.metrics.monitors

import com.framex.app.metrics.MetricReadStatus
import com.framex.app.privilege.PrivilegeManager
import com.framex.app.utils.FrameXLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import java.io.IOException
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
        private const val TAG = "PingMonitor"
        private const val POLL_INTERVAL_MS = 2_000L
        private const val PING_HOST = "8.8.8.8"
        private const val PING_WAIT_SECONDS = 4L
        private val PING_ARGS = arrayOf("ping", "-c", "1", "-w", "2", PING_HOST)
        private val PING_COMMAND = PING_ARGS.joinToString(" ")
    }

    val ping: Flow<PingResult> = flow {
        while (true) {
            // The app's own ping needs no privilege, so it keeps the shared privileged channel
            // free for telemetry. The privileged ping is only the fallback.
            val output = executePing() ?: pingThroughPrivilege()
            emit(parsePingOutput(output))
            delay(POLL_INTERVAL_MS)
        }
    }

    private suspend fun pingThroughPrivilege(): String =
        if (privilegeManager.isReady.value) privilegeManager.execText(PING_COMMAND) else ""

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

    /**
     * The reply text, an empty string when the ping ran and got none, or null when the app
     * could not run it at all.
     */
    private suspend fun executePing(): String? = withContext(Dispatchers.IO) {
        var process: Process? = null
        try {
            process = Runtime.getRuntime().exec(PING_ARGS)
            if (!process.waitFor(PING_WAIT_SECONDS, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                FrameXLog.w("executePing timed out", tag = TAG)
                return@withContext ""
            }
            val output = process.inputStream.bufferedReader().use { it.readText() }
            // Some ROMs refuse ICMP to apps: a non-zero exit with no text means it never ran.
            if (process.exitValue() != 0 && output.isBlank()) null else output
        } catch (e: IOException) {
            FrameXLog.w("executePing could not start", e, tag = TAG)
            null
        } catch (e: SecurityException) {
            FrameXLog.w("executePing was refused", e, tag = TAG)
            null
        } finally {
            process?.destroy()
        }
    }
}
