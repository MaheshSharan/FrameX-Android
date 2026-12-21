package com.framex.app.shizuku

import android.content.Context
import com.framex.app.privilege.scripts.PackageCommands
import com.framex.app.privilege.scripts.ThermalScripts
import com.framex.app.utils.FrameXLog
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

class CommandRunnerService private constructor(
    private val context: Context?,
    @Suppress("UNUSED_PARAMETER") constructorMarker: Unit
) : ICommandRunner.Stub() {

    constructor() : this(null, Unit)

    constructor(context: Context) : this(context, Unit)

    /** Which mechanism successfully returned thermal sensor data. See [resolvedThermalStrategy]. */
    private enum class ThermalReadStrategy {
        REFLECTION,
        DUMPSYS,
        SYSFS
    }

    /**
     * Which read path successfully returned valid sensor data last time. Cached so that,
     * on devices where IThermalService reflection and dumpsys both fail (e.g. Qualcomm
     * legacy/Samsung Galaxy Tab A Lite hardware, see issue #57), we do not re-run the full
     * reflection scan and a doomed dumpsys attempt on every 1-second poll tick before
     * falling through to the sysfs read that actually works. Reset to null if the cached
     * strategy ever stops returning valid data, so behavior self-heals after an OTA or
     * permission change instead of getting stuck on a now-broken path.
     */
    @Volatile
    private var resolvedThermalStrategy: ThermalReadStrategy? = null

    /**
     * Executes a shell command with a strict wall-clock deadline and bounded output buffer.
     * Prevents wedged kernel nodes or hung subshells from permanently deadlocking the
     * single-connection Shizuku IPC mutex.
     */
    private fun executeBoundedProcess(
        command: String,
        timeoutMs: Long = COMMAND_TIMEOUT_MS
    ): Pair<Int, String> {
        var process: Process? = null
        return try {
            val proc = ProcessBuilder("sh", "-c", command)
                .redirectErrorStream(true)
                .start()
            process = proc

            val outputBuilder = StringBuilder()
            val readerThread = Thread {
                try {
                    BufferedReader(InputStreamReader(proc.inputStream)).use { reader ->
                        val buffer = CharArray(4096)
                        var read: Int
                        while (reader.read(buffer).also { read = it } != -1) {
                            val remaining = MAX_OUTPUT_CHARS - outputBuilder.length
                            if (remaining > 0) {
                                outputBuilder.append(buffer, 0, minOf(read, remaining))
                            } else {
                                // Drain remaining stream without growing heap allocation.
                                break
                            }
                        }
                    }
                } catch (_: Exception) {
                    // Stream closed on process termination or timeout destroyForcibly.
                }
            }.apply {
                name = "CmdRunner-Reader"
                isDaemon = true
                start()
            }

            val completed = proc.waitFor(timeoutMs, TimeUnit.MILLISECONDS)
            if (!completed) {
                ProcessTreeKiller.kill(proc, TAG)
                readerThread.join(200L)
                FrameXLog.w("Command timed out after ${timeoutMs}ms: $command", tag = TAG)
                return COMMAND_TIMED_OUT to "Error executing command: Timed out after ${timeoutMs}ms"
            }

            readerThread.join(500L)
            val exitCode = proc.exitValue()
            exitCode to outputBuilder.toString().trim()
        } catch (e: Exception) {
            process?.let { ProcessTreeKiller.kill(it, TAG) }
            FrameXLog.e("Error executing command: $command", e, tag = TAG)
            COMMAND_EXECUTION_FAILED to "Error executing command: ${e.message}"
        }
    }

    override fun executeCommand(command: String): String {
        val (_, output) = executeBoundedProcess(command)
        return output
    }

    override fun executeCommandWithExitCode(command: String): Int {
        val (exitCode, _) = executeBoundedProcess(command)
        return exitCode
    }

    override fun executeCommandWithResult(command: String): CommandResult {
        val (exitCode, output) = executeBoundedProcess(command)
        return CommandResult().apply {
            this.output = output
            this.exitCode = exitCode
        }
    }

    override fun readProcStat(): String {
        return try {
            java.io.File("/proc/stat").readText()
        } catch (e: Exception) {
            com.framex.app.utils.FrameXLog.w("Direct /proc/stat read failed, falling back to shell", e)
            executeCommand("cat /proc/stat")
        }
    }

    /** Single-IPC combined CPU telemetry; see [CpuTelemetryReader] for the row format. */
    override fun readCpuTelemetry(): String = CpuTelemetryReader.read()

    override fun getThermalTemperatures(): String {
        resolvedThermalStrategy?.let { cached ->
            val cachedResult = readUsingStrategy(cached)
            if (cachedResult != null) return appendThermalStatusProperty(cachedResult)
            // Cached strategy stopped working (hardware state changed at runtime) --
            // clear it and fall through to full re-discovery below.
            resolvedThermalStrategy = null
        }

        ReflectionThermalReader.read()?.let {
            resolvedThermalStrategy = ThermalReadStrategy.REFLECTION
            return appendThermalStatusProperty(it)
        }
        readViaDumpsys()?.let {
            resolvedThermalStrategy = ThermalReadStrategy.DUMPSYS
            return appendThermalStatusProperty(it)
        }
        sysfsThermalReader.read()?.let {
            resolvedThermalStrategy = ThermalReadStrategy.SYSFS
            return appendThermalStatusProperty(it)
        }

        // All strategies failed validation: still return the raw dumpsys dump so callers
        // (ThermalMonitor's parser) can surface a ParseFailed status rather than getting
        // an empty string, matching prior behavior.
        return appendThermalStatusProperty(readViaDumpsys(requireValid = false).orEmpty())
    }

    @Volatile
    private var cachedSystemPropertiesGet: java.lang.reflect.Method? = null

    private fun readSystemPropertyFast(key: String): String {
        return try {
            val method = cachedSystemPropertiesGet ?: Class.forName("android.os.SystemProperties")
                .getMethod("get", String::class.java)
                .also { cachedSystemPropertiesGet = it }
            (method.invoke(null, key) as? String)?.trim().orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    private fun appendThermalStatusProperty(payload: String): String {
        val prop = readSystemPropertyFast("sys.thermal.status")
            .ifEmpty { readSystemPropertyFast("vendor.sys.thermal.status") }
        return if (prop.isNotEmpty() && prop.all { it.isDigit() }) {
            "$payload\nsys.thermal.status: $prop\n"
        } else {
            payload
        }
    }

    private fun readUsingStrategy(strategy: ThermalReadStrategy): String? = when (strategy) {
        ThermalReadStrategy.REFLECTION -> ReflectionThermalReader.read()
        ThermalReadStrategy.DUMPSYS -> readViaDumpsys()
        ThermalReadStrategy.SYSFS -> sysfsThermalReader.read()
    }

    /**
     * Reads via `dumpsys thermalservice`. Returns null when the dump contains no
     * recognizable sensor data, so callers can fall through to the sysfs strategy.
     * [requireValid] = false bypasses that check for the final "give the caller something
     * to parse-fail on" fallback in [getThermalTemperatures].
     */
    private fun readViaDumpsys(requireValid: Boolean = true): String? {
        val dump = executeCommand(ThermalScripts.DUMPSYS_COMMAND)
        if (!requireValid) return dump
        return if (ThermalScripts.dumpHasSensorData(dump)) dump else null
    }

    private val sysfsThermalReader = SysfsThermalReader(::executeCommand)

    override fun suspendPackages(packageNames: Array<out String>?, suspended: Boolean): SuspendResult {
        val outcome = PackageCommands.applySuspend(packageNames.orEmpty().toList(), suspended) { command ->
            executeBoundedProcess(command)
        }
        return SuspendResult().apply {
            this.failedPackages = outcome.failedPackages.toTypedArray()
            this.successCount = outcome.successCount
        }
    }

    override fun setAppOpMode(packageNames: Array<out String>?, opCode: Int, mode: Int): Int {
        if (packageNames.isNullOrEmpty()) return 0
        val (_, output) = executeBoundedProcess(PackageCommands.appOpBatch(packageNames.toList(), opCode, mode))
        return PackageCommands.countAppOpSuccesses(output)
    }

    override fun destroy() {
        exitProcess(0)
    }

    private companion object {
        const val TAG = "CmdRunner"
        const val COMMAND_EXECUTION_FAILED = -1
        const val COMMAND_TIMED_OUT = -2
        const val COMMAND_TIMEOUT_MS = 10_000L
        const val MAX_OUTPUT_CHARS = 256 * 1024
    }
}
