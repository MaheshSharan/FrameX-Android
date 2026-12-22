package com.framex.app.sessions

import com.framex.app.metrics.CpuClusterMetric
import com.framex.app.metrics.MetricsEngine
import com.framex.app.metrics.MetricsState
import java.util.Locale

/**
 * Writes a session timeline as plain CSV, one row per second, so it can be shared as is and read
 * back into the snapshots the Thermal charts and KPI calculator already understand. Only the
 * fields those consumers read are kept; parsing skips damaged rows instead of failing.
 */
internal object SessionTimelineCodec {

    const val HEADER = "time_ms,fps,frame_ms,soc_c,battery_c,battery_pct,power_w,cpu_pct,cpu_mhz,clusters"
    private const val COLUMNS = 10

    fun encode(startedAtMs: Long, snapshots: List<MetricsEngine.MetricsSnapshot>): String = buildString {
        append(HEADER).append('\n')
        for (snap in snapshots) {
            val s = snap.state
            append(snap.timestampMs - startedAtMs).append(',')
            append(s.fps).append(',')
            append(s.frameTimeMs).append(',')
            append(oneDecimal(s.thermalCpuC)).append(',')
            append(oneDecimal(s.batteryTempC)).append(',')
            append(s.batteryLevel).append(',')
            append(String.format(Locale.US, "%.2f", s.powerWatts)).append(',')
            append(s.cpuPercentage ?: "").append(',')
            append(s.cpuMhz).append(',')
            s.cpuClusters.joinTo(this, separator = ";") { c ->
                // Labels such as "CPU 0,2,4" would split the row, so separators become spaces.
                "${c.policyId}|${c.label.replace(SEPARATORS, " ")}|${c.currentMhz}|${c.maxMhz}|${c.usagePercent ?: ""}"
            }
            append('\n')
        }
    }

    fun decode(startedAtMs: Long, csv: String): List<MetricsEngine.MetricsSnapshot> =
        csv.lineSequence()
            .drop(1)
            .mapNotNull { line -> parseRow(startedAtMs, line) }
            .toList()

    private fun parseRow(startedAtMs: Long, line: String): MetricsEngine.MetricsSnapshot? {
        val f = line.split(',')
        if (f.size < COLUMNS) return null
        val offset = f[0].toLongOrNull() ?: return null
        val state = MetricsState(
            fps = f[1].toIntOrNull() ?: 0,
            frameTimeMs = f[2].toIntOrNull() ?: 0,
            thermalCpuC = f[3].toFloatOrNull() ?: 0f,
            batteryTempC = f[4].toFloatOrNull() ?: 0f,
            batteryLevel = f[5].toIntOrNull() ?: -1,
            powerWatts = f[6].toFloatOrNull() ?: 0f,
            cpuPercentage = f[7].toIntOrNull(),
            cpuMhz = f[8].toIntOrNull() ?: 0,
            cpuClusters = parseClusters(f[9])
        )
        return MetricsEngine.MetricsSnapshot(startedAtMs + offset, state)
    }

    private fun parseClusters(field: String): List<CpuClusterMetric> {
        if (field.isBlank()) return emptyList()
        return field.split(';').mapNotNull { part ->
            val p = part.split('|')
            if (p.size < 5) return@mapNotNull null
            CpuClusterMetric(
                policyId = p[0].toIntOrNull() ?: return@mapNotNull null,
                label = p[1],
                coreIndices = emptyList(),
                currentMhz = p[2].toIntOrNull() ?: 0,
                maxMhz = p[3].toIntOrNull() ?: 0,
                usagePercent = p[4].toIntOrNull()
            )
        }
    }

    private val SEPARATORS = Regex("[,;|]")

    private fun oneDecimal(value: Float) = String.format(Locale.US, "%.1f", value)
}
