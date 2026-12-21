package com.framex.app.hardware

import com.framex.app.privilege.PrivilegeManager
import com.framex.app.privilege.PrivilegeMode
import com.framex.app.utils.FrameXLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CpuTuningController @Inject constructor(
    private val privilegeManager: PrivilegeManager
) {
    companion object {
        private const val CPUFREQ_ROOT = "/sys/devices/system/cpu/cpufreq"
        private val GOVERNOR_NAME = Regex("[A-Za-z0-9_.-]{1,32}")
        private const val BATCH_CPU_SCRIPT =
            "for p in /sys/devices/system/cpu/cpufreq/policy*; do " +
            "echo \"[POLICY]:\$p\"; " +
            "echo -n \"affected:\"; cat \"\$p/affected_cpus\" 2>/dev/null; " +
            "echo -n \"cur:\"; cat \"\$p/scaling_cur_freq\" 2>/dev/null; " +
            "echo -n \"min:\"; cat \"\$p/scaling_min_freq\" 2>/dev/null; " +
            "echo -n \"max:\"; cat \"\$p/scaling_max_freq\" 2>/dev/null; " +
            "echo -n \"hwmax:\"; cat \"\$p/cpuinfo_max_freq\" 2>/dev/null; " +
            "echo -n \"avail_freq:\"; cat \"\$p/scaling_available_frequencies\" 2>/dev/null; " +
            "echo -n \"avail_gov:\"; cat \"\$p/scaling_available_governors\" 2>/dev/null; " +
            "echo -n \"gov:\"; cat \"\$p/scaling_governor\" 2>/dev/null; " +
            "done"
    }

    suspend fun probeCpuClusters(): List<CpuClusterPolicy> = withContext(Dispatchers.IO) {
        val result = privilegeManager.exec(BATCH_CPU_SCRIPT, 3000L)
        if (!result.isSuccess || result.output.isBlank()) return@withContext emptyList()
        result.output.split("[POLICY]:")
            .mapNotNull(::parseCpuPolicyBlock)
            .sortedBy { it.policyId }
    }

    /**
     * Writes and reads back. Under Root the node is first made writable (a previous lock or an
     * OEM script may have set it read-only); [lock] then makes it read-only again so system
     * services cannot lower it. The shell user cannot change modes, so Shizuku never tries.
     */
    private suspend fun writeAndVerify(path: String, value: String, lock: Boolean = false): Boolean {
        val root = privilegeManager.currentMode.value == PrivilegeMode.ROOT
        if (root) privilegeManager.exec("chmod 664 '$path'")
        val ok = privilegeManager.writeAndReadBack(path, value)
        if (root) privilegeManager.exec(if (ok && lock) "chmod 444 '$path'" else "chmod 664 '$path'")
        return ok
    }

    private val lockTargets =
        "$CPUFREQ_ROOT/policy*/scaling_max_freq $CPUFREQ_ROOT/policy*/scaling_governor"

    /** Root only: makes frequency and governor nodes read-only so system services cannot change them. */
    suspend fun lockAll(): Boolean = withContext(Dispatchers.IO) {
        privilegeManager.currentMode.value == PrivilegeMode.ROOT &&
            privilegeManager.exec("chmod 444 $lockTargets").isSuccess
    }

    /** Root only: makes the nodes writable again. */
    suspend fun unlockAll(): Boolean = withContext(Dispatchers.IO) {
        privilegeManager.currentMode.value == PrivilegeMode.ROOT &&
            privilegeManager.exec("chmod 664 $lockTargets").isSuccess
    }

    /** True when every frequency and governor node has no owner write bit. */
    suspend fun isLocked(): Boolean = withContext(Dispatchers.IO) {
        val modes = privilegeManager.exec("stat -c %a $lockTargets 2>/dev/null")
        modes.isSuccess && allNodesReadOnly(modes.output)
    }

    suspend fun setClusterMaxFreq(policyId: Int, maxFreqKHz: Long, lock: Boolean = false): Boolean = withContext(Dispatchers.IO) {
        if (policyId < 0 || maxFreqKHz <= 0L) return@withContext false
        val path = "$CPUFREQ_ROOT/policy$policyId/scaling_max_freq"
        val ok = writeAndVerify(path, maxFreqKHz.toString(), lock)
        FrameXLog.i("Set policy$policyId maxFreq=$maxFreqKHz -> verified: $ok", tag = "CpuTuningController")
        ok
    }

    suspend fun setClusterGovernor(policyId: Int, governor: String): Boolean = withContext(Dispatchers.IO) {
        if (policyId < 0 || !GOVERNOR_NAME.matches(governor)) return@withContext false
        val path = "$CPUFREQ_ROOT/policy$policyId/scaling_governor"
        val ok = writeAndVerify(path, governor)
        FrameXLog.i("Set policy$policyId governor=$governor -> verified: $ok", tag = "CpuTuningController")
        ok
    }

    suspend fun resetClusterToStock(policyId: Int): Boolean = withContext(Dispatchers.IO) {
        val path = "$CPUFREQ_ROOT/policy$policyId"
        val hwMax = privilegeManager.readSystemFile("$path/cpuinfo_max_freq").trim().toLongOrNull()
        if (hwMax != null && hwMax > 0) {
            setClusterMaxFreq(policyId, hwMax, lock = false)
        } else {
            false
        }
    }
}
