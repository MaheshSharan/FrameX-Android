package com.framex.app.hardware

import com.framex.app.privilege.PrivilegeManager
import com.framex.app.privilege.PrivilegeMode
import com.framex.app.utils.FrameXLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GpuTuningController @Inject constructor(
    private val privilegeManager: PrivilegeManager
) {
    companion object {
        private const val HZ_PER_KHZ = 1000L
        private val GOVERNOR_NAME = Regex("[A-Za-z0-9_.-]{1,32}")
        private const val BATCH_GPU_SCRIPT =
            "if [ -d /sys/class/kgsl/kgsl-3d0 ]; then " +
            "echo \"TYPE:KGSL\"; " +
            "echo -n \"cur:\"; cat /sys/class/kgsl/kgsl-3d0/gpuclk 2>/dev/null; " +
            "echo -n \"max:\"; cat /sys/class/kgsl/kgsl-3d0/max_gpuclk 2>/dev/null; " +
            "echo -n \"min:\"; cat /sys/class/kgsl/kgsl-3d0/min_clock_mhz 2>/dev/null; " +
            "echo -n \"avail_freq:\"; cat /sys/class/kgsl/kgsl-3d0/gpu_available_frequencies 2>/dev/null; " +
            "echo -n \"gov:\"; cat /sys/class/kgsl/kgsl-3d0/devfreq/governor 2>/dev/null; " +
            "echo -n \"avail_gov:\"; cat /sys/class/kgsl/kgsl-3d0/devfreq/available_governors 2>/dev/null; " +
            "else " +
            "mali_dir=\$(ls -d /sys/class/misc/mali0/device/devfreq/*.mali 2>/dev/null | head -n 1); " +
            "if [ -z \"\$mali_dir\" ]; then mali_dir=\$(ls -d /sys/class/devfreq/*gpu* 2>/dev/null | head -n 1); fi; " +
            "if [ -n \"\$mali_dir\" ]; then " +
            "echo \"TYPE:MALI\"; " +
            "echo \"PATH:\$mali_dir\"; " +
            "echo -n \"model:\"; cat /sys/class/misc/mali0/device/gpuinfo 2>/dev/null; " +
            "echo -n \"cur:\"; cat \"\$mali_dir/cur_freq\" 2>/dev/null; " +
            "echo -n \"max:\"; cat \"\$mali_dir/max_freq\" 2>/dev/null; " +
            "echo -n \"min:\"; cat \"\$mali_dir/min_freq\" 2>/dev/null; " +
            "echo -n \"avail_freq:\"; cat \"\$mali_dir/available_frequencies\" 2>/dev/null; " +
            "echo -n \"gov:\"; cat \"\$mali_dir/governor\" 2>/dev/null; " +
            "echo -n \"avail_gov:\"; cat \"\$mali_dir/available_governors\" 2>/dev/null; " +
            "else echo \"TYPE:NONE\"; fi; " +
            "fi"
    }

    private var detectedBasePath: String = ""
    private var isMali: Boolean = false
    private var isKgsl: Boolean = false

    suspend fun probeGpu(): GpuTuningState = withContext(Dispatchers.IO) {
        val result = privilegeManager.exec(BATCH_GPU_SCRIPT, 3000L)
        if (!result.isSuccess || result.output.isBlank()) return@withContext defaultUnsupported()

        val lines = result.output.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val typeLine = lines.firstOrNull { it.startsWith("TYPE:") } ?: return@withContext defaultUnsupported()

        when (typeLine) {
            "TYPE:KGSL" -> {
                isKgsl = true
                isMali = false
                detectedBasePath = "/sys/class/kgsl/kgsl-3d0"
                parseKgsl(lines)
            }
            "TYPE:MALI" -> {
                isMali = true
                isKgsl = false
                val pathLine = lines.firstOrNull { it.startsWith("PATH:") }
                detectedBasePath = pathLine?.substringAfter("PATH:")?.trim() ?: ""
                parseMali(lines)
            }
            else -> defaultUnsupported()
        }
    }

    /** Adreno reports the minimum in MHz, unlike the other frequencies, which are in Hz. */
    private fun parseKgsl(lines: List<String>): GpuTuningState =
        parseGpuState(lines, model = "Qualcomm Adreno", readModelLine = false) { it * 1000 }

    private fun parseMali(lines: List<String>): GpuTuningState =
        parseGpuState(lines, model = "ARM Mali GPU", readModelLine = true) { it / 1000 }

    /**
     * Both drivers print the same `key:value` rows. Frequencies arrive in Hz and are exposed in
     * kHz; [minToKHz] converts the minimum, whose unit differs per driver.
     */
    private fun parseGpuState(
        lines: List<String>,
        model: String,
        readModelLine: Boolean,
        minToKHz: (Long) -> Long
    ): GpuTuningState {
        fun value(key: String) = lines.firstOrNull { it.startsWith("$key:") }?.substringAfter(':')?.trim()
        fun hzAsKHz(key: String) = (value(key)?.toLongOrNull() ?: 0L) / HZ_PER_KHZ
        fun words(key: String) = value(key)?.split(" ", "\t").orEmpty().map { it.trim() }.filter { it.isNotEmpty() }

        val reportedModel = if (readModelLine) value("model")?.takeIf { it.isNotEmpty() } else null
        return GpuTuningState(
            model = reportedModel ?: model,
            isSupported = true,
            curFreqKHz = hzAsKHz("cur"),
            minFreqKHz = minToKHz(value("min")?.toLongOrNull() ?: 0L),
            maxFreqKHz = hzAsKHz("max"),
            availableFrequenciesKHz = words("avail_freq").mapNotNull { it.toLongOrNull() }.map { it / HZ_PER_KHZ }.sorted(),
            availableGovernors = words("avail_gov"),
            currentGovernor = value("gov").orEmpty()
        )
    }

    private fun defaultUnsupported() = GpuTuningState(
        model = "Unsupported GPU driver",
        isSupported = false,
        curFreqKHz = 0L,
        minFreqKHz = 0L,
        maxFreqKHz = 0L,
        availableFrequenciesKHz = emptyList(),
        availableGovernors = emptyList(),
        currentGovernor = ""
    )

    /**
     * Writes and reads back. Under Root the node is first made writable (a lock or OEM script may
     * have set it read-only); the shell user cannot change modes, so Shizuku never attempts it.
     */
    private suspend fun writeAndVerify(path: String, value: String): Boolean {
        val root = privilegeManager.currentMode.value == PrivilegeMode.ROOT
        if (root) privilegeManager.exec("chmod 664 '$path'")
        val ok = privilegeManager.writeAndReadBack(path, value)
        return ok
    }

    private fun nodePaths(): List<String> = when {
        detectedBasePath.isEmpty() -> emptyList()
        isMali -> listOf("$detectedBasePath/max_freq", "$detectedBasePath/governor")
        isKgsl -> listOf("$detectedBasePath/max_gpuclk", "$detectedBasePath/devfreq/governor")
        else -> emptyList()
    }

    suspend fun lockAll(): Boolean = withContext(Dispatchers.IO) {
        val paths = nodePaths()
        paths.isNotEmpty() && privilegeManager.currentMode.value == PrivilegeMode.ROOT &&
            privilegeManager.exec("chmod 444 ${paths.joinToString(" ") { "'$it'" }}").isSuccess
    }

    suspend fun unlockAll(): Boolean = withContext(Dispatchers.IO) {
        val paths = nodePaths()
        paths.isNotEmpty() && privilegeManager.currentMode.value == PrivilegeMode.ROOT &&
            privilegeManager.exec("chmod 664 ${paths.joinToString(" ") { "'$it'" }}").isSuccess
    }

    suspend fun isLocked(): Boolean = withContext(Dispatchers.IO) {
        val paths = nodePaths()
        if (paths.isEmpty()) return@withContext true
        val modes = privilegeManager.exec("stat -c %a ${paths.joinToString(" ") { "'$it'" }} 2>/dev/null")
        modes.isSuccess && allNodesReadOnly(modes.output)
    }

    suspend fun setGpuMaxFreq(maxFreqKHz: Long): Boolean = withContext(Dispatchers.IO) {
        if (detectedBasePath.isEmpty() || maxFreqKHz <= 0L) return@withContext false
        val path = when {
            isMali -> "$detectedBasePath/max_freq"
            isKgsl -> "$detectedBasePath/max_gpuclk"
            else -> return@withContext false
        }
        val ok = writeAndVerify(path, (maxFreqKHz * 1000).toString())
        FrameXLog.i("Set GPU max freq to ${maxFreqKHz}KHz -> verified: $ok", tag = "GpuTuningController")
        ok
    }

    suspend fun setGpuGovernor(governor: String): Boolean = withContext(Dispatchers.IO) {
        if (detectedBasePath.isEmpty() || !GOVERNOR_NAME.matches(governor)) return@withContext false
        val govPath = when {
            isMali -> "$detectedBasePath/governor"
            isKgsl -> "$detectedBasePath/devfreq/governor"
            else -> return@withContext false
        }
        val ok = writeAndVerify(govPath, governor)
        FrameXLog.i("Set GPU governor to $governor -> verified: $ok", tag = "GpuTuningController")
        ok
    }

}
