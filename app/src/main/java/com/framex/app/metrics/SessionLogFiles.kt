package com.framex.app.metrics

import com.framex.app.utils.FrameXLog
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

/** File handling for session recordings, apart from [SessionLogger] so it runs on real files. */
internal object SessionLogFiles {

    private val CSV_UNSAFE = Regex("[,\"\\r\\n]")

    /** Keeps the newest recordings, [keep] included, so they cannot grow without limit. */
    fun deleteOldRecordings(dir: File, keep: File, maxKept: Int) {
        dir.listFiles().orEmpty()
            .filter { it != keep }
            .sortedByDescending { it.lastModified() }
            .drop(maxKept - 1)
            .forEach { if (!it.delete()) FrameXLog.w("Could not delete an old recording: ${it.name}") }
    }

    /** Copies up to the last full line; the writer may have flushed half of the newest row. */
    fun copyCompleteRows(source: File, target: File): Boolean {
        val bytes = runCatching { source.readBytes() }.getOrNull() ?: return false
        val end = bytes.lastIndexOf('\n'.code.toByte())
        if (end < 0) return false
        target.writeBytes(bytes.copyOf(end + 1))
        return true
    }

    fun formatRow(
        fmt: SimpleDateFormat,
        snap: MetricsEngine.MetricsSnapshot
    ): String {
        val s = snap.state
        return buildString(192) {
            append(fmt.format(snap.timestampMs)).append(',')
            append(s.fps).append(',')
            append(s.frameTimeMs).append(',')
            append(s.jankyFrames).append(',')
            append(s.cpuMhz).append(',')
            append(s.cpuPercentage ?: "").append(',')
            append(s.cpuClusterEffMhz ?: 0).append(',')
            append(s.cpuClusterPerfMhz ?: 0).append(',')
            append(s.cpuClusterUltraMhz ?: 0).append(',')
            append(String.format(Locale.US, "%.2f", s.ramUsedGb)).append(',')
            append(String.format(Locale.US, "%.2f", s.ramTotalGb)).append(',')
            append(String.format(Locale.US, "%.1f", s.batteryTempC)).append(',')
            append(s.batteryLevel).append(',')
            append(String.format(Locale.US, "%.2f", s.powerWatts)).append(',')
            append(String.format(Locale.US, "%.1f", s.networkRxKbps)).append(',')
            append(String.format(Locale.US, "%.1f", s.networkTxKbps)).append(',')
            append(s.pingMs).append(',')
            append(String.format(Locale.US, "%.1f", s.thermalCpuC)).append(',')
            append(String.format(Locale.US, "%.1f", s.thermalGpuC)).append(',')
            append(String.format(Locale.US, "%.1f", s.thermalNpuC)).append(',')
            append(String.format(Locale.US, "%.1f", s.thermalSkinC)).append(',')
            append(s.thermalStatus).append(',')
            append(s.isThrottling).append(',')
            append(s.topProcessName.orEmpty().replace(CSV_UNSAFE, ";")).append(',')
            append(String.format(Locale.US, "%.1f", s.topProcessCpuPercent)).append('\n')
        }
    }
}
