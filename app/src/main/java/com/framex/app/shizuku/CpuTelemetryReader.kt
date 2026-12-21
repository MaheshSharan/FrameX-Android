package com.framex.app.shizuku

import com.framex.app.utils.FrameXLog
import java.io.BufferedReader
import java.io.File
import java.io.FileReader

/**
 * Reads CPU load and frequency straight from procfs and sysfs inside the privileged runner, so a
 * poll costs no forked shell. The output is a line protocol: `STAT:`, `POLICY:` and `CORE:` rows.
 */
internal object CpuTelemetryReader {

    fun read(): String {
        val sb = StringBuilder(1024)
        appendStat(sb)
        appendFrequencies(sb)
        return sb.toString()
    }

    private fun appendStat(sb: StringBuilder) {
        try {
            val statFile = File("/proc/stat")
            if (!statFile.exists() || !statFile.canRead()) return
            BufferedReader(FileReader(statFile), 1024).use { reader ->
                var line: String? = reader.readLine()
                while (line != null) {
                    if (line.startsWith("cpu")) {
                        sb.append("STAT:").append(line.trim()).append('\n')
                    } else if (sb.isNotEmpty()) {
                        break
                    }
                    line = reader.readLine()
                }
            }
        } catch (e: Exception) {
            FrameXLog.w("readCpuTelemetry /proc/stat read failed", e)
        }
    }

    private fun appendFrequencies(sb: StringBuilder) {
        try {
            val policyDirs = File(CPUFREQ_DIR).listFiles { file ->
                file.isDirectory && file.name.startsWith("policy")
            }
            if (!policyDirs.isNullOrEmpty()) {
                policyDirs.forEach { appendPolicy(sb, it) }
            } else {
                appendPerCore(sb)
            }
        } catch (e: Exception) {
            FrameXLog.w("readCpuTelemetry cpufreq read failed", e)
        }
    }

    private fun appendPolicy(sb: StringBuilder, policyDir: File) {
        val policyId = policyDir.name.removePrefix("policy")
        val related = readFirstLineFast(File(policyDir, "related_cpus"))
            .ifEmpty { readFirstLineFast(File(policyDir, "affected_cpus")) }
            .ifEmpty { policyId }
        val maxFreq = readFirstLineFast(File(policyDir, "cpuinfo_max_freq"))
            .ifEmpty { readFirstLineFast(File(policyDir, "scaling_max_freq")) }
        val curFreq = readFirstLineFast(File(policyDir, "scaling_cur_freq"))
            .ifEmpty { readFirstLineFast(File(policyDir, "cpuinfo_cur_freq")) }
        if (maxFreq.isEmpty() && curFreq.isEmpty()) return
        sb.append("POLICY:").append(policyId).append(':').append(related).append(':')
            .append(maxFreq.ifEmpty { "0" }).append(':').append(curFreq.ifEmpty { "0" }).append('\n')
    }

    private fun appendPerCore(sb: StringBuilder) {
        for (i in 0 until MAX_PROBED_CORES) {
            val freqDir = File("/sys/devices/system/cpu/cpu$i/cpufreq")
            if (!freqDir.exists()) continue
            val maxFreq = readFirstLineFast(File(freqDir, "cpuinfo_max_freq"))
                .ifEmpty { readFirstLineFast(File(freqDir, "scaling_max_freq")) }
            val curFreq = readFirstLineFast(File(freqDir, "scaling_cur_freq"))
            if (maxFreq.isEmpty() && curFreq.isEmpty()) continue
            sb.append("CORE:").append(i).append(':')
                .append(maxFreq.ifEmpty { "0" }).append(':').append(curFreq.ifEmpty { "0" }).append('\n')
        }
    }

    private const val CPUFREQ_DIR = "/sys/devices/system/cpu/cpufreq"
    private const val MAX_PROBED_CORES = 16
}
