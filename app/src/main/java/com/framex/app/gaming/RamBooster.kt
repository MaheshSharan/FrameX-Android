package com.framex.app.gaming

import android.content.Context
import com.framex.app.device.DeviceDiagnosticManager
import com.framex.app.privilege.PrivilegeManager
import com.framex.app.privilege.PrivilegeMode
import com.framex.app.utils.FrameXLog
import com.framex.app.utils.ShellSanitizer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Memory freed and apps that were running and got closed. */
data class BoostResult(val freedMb: Long, val closedApps: Int)

/**
 * Frees RAM on demand: trims caches, closes the installed apps that are running and the person
 * did not keep, then asks the system to drop cached processes. System apps are left alone, since
 * stopping them can cancel alarms and reminders. Root also compacts memory; it does not drop the
 * page cache, which would only slow the game that is about to load.
 */
@Singleton
class RamBooster @Inject constructor(
    @ApplicationContext private val context: Context,
    private val privilegeManager: PrivilegeManager,
    private val candidateResolver: SuspendCandidateResolver,
    private val deviceDiagnosticManager: DeviceDiagnosticManager
) {

    /** Closes every running installed app outside [keep] and the protected apps. */
    suspend fun boost(keep: Set<String>): BoostResult = withContext(Dispatchers.IO) {
        val availBefore = deviceDiagnosticManager.getAvailableMemoryBytes()
        var closed = 0
        if (privilegeManager.isReady.value) {
            privilegeManager.execText(TRIM_CACHES)
            closed = closeRunningApps(keep)
            privilegeManager.execText(KILL_CACHED)
            if (privilegeManager.currentMode.value == PrivilegeMode.ROOT) {
                privilegeManager.exec(COMPACT_MEMORY, COMPACT_TIMEOUT_MS)
            }
            // Processes take a moment to die, so reading memory at once would report almost nothing.
            delay(SETTLE_MS)
        }
        val freed = (deviceDiagnosticManager.getAvailableMemoryBytes() - availBefore) / BYTES_PER_MB
        BoostResult(freedMb = freed.coerceAtLeast(0L), closedApps = closed)
    }

    private suspend fun closeRunningApps(keep: Set<String>): Int {
        val installed = candidateResolver.userApps(context).map { it.packageName }
        val processes = privilegeManager.exec(LIST_PROCESSES)
        if (!processes.isSuccess || processes.output.isBlank()) {
            FrameXLog.w("RAM boost could not list processes: ${processes::class.simpleName}", tag = TAG)
            return 0
        }
        val targets = closableApps(
            installed = installed,
            keep = keep + candidateResolver.protectedRoles(context).keys,
            running = parseRunningPackages(processes.output)
        )
        var closed = 0
        for (chunk in targets.chunked(CHUNK_SIZE)) {
            // One chained call per chunk keeps the shell calls few (AGENTS 2.2).
            val outcome = privilegeManager.exec(chunk.joinToString("; ") { "am force-stop $it" })
            if (outcome.isSuccess) closed += chunk.size
        }
        FrameXLog.i("RAM boost closed $closed of ${targets.size} running apps", tag = TAG)
        return closed
    }

    internal companion object {
        private const val TAG = "RamBooster"
        private const val TRIM_CACHES = "pm trim-caches 4G"
        private const val LIST_PROCESSES = "ps -A -o NAME"
        private const val KILL_CACHED = "am kill-all"
        private const val COMPACT_MEMORY = "echo 1 > /proc/sys/vm/compact_memory"
        private const val COMPACT_TIMEOUT_MS = 5_000L
        private const val CHUNK_SIZE = 20
        private const val SETTLE_MS = 1_000L
        private const val BYTES_PER_MB = 1024L * 1024L

        /**
         * Package names out of `ps -A -o NAME` output. A process is named after its package, or
         * `package:service` for a secondary process, so the part after the colon is dropped.
         */
        fun parseRunningPackages(output: String): Set<String> =
            output.lineSequence().map { it.trim().substringBefore(':') }.filter { it.contains('.') }.toSet()

        /** The installed apps that are running, not kept, and safe to put in a shell command. */
        fun closableApps(installed: List<String>, keep: Set<String>, running: Set<String>): List<String> =
            installed.filter { it !in keep && it in running }.mapNotNull { ShellSanitizer.sanitizePackageName(it) }
    }
}
