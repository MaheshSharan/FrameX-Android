package com.framex.app.privilege.scripts

import com.framex.app.privilege.SuspendOutcome
import com.framex.app.utils.FrameXLog
import com.framex.app.utils.ShellSanitizer

/**
 * Command text and result handling for package suspension and app ops. Shared by the Shizuku
 * user service and the root backend so both issue byte-identical commands.
 */
object PackageCommands {

    private const val APP_OP_MARKER = "FXOP:"
    private const val SUSPEND_MARKER = "FXS|"
    private const val SUSPEND_PARALLELISM = 8
    private const val NOT_INSTALLED_PATTERN = "unknown target package|does not exist|not found"
    private const val MESSAGE_MAX_CHARS = 160
    private const val TAG = "PackageCommands"
    private const val MIN_REPORT_FIELDS = 3
    private const val REPORT_FIELDS = 4

    /** Keeps only names that pass the package-name validator; the rest never reach a shell. */
    fun validPackages(packages: Collection<String>): List<String> =
        packages.mapNotNull { ShellSanitizer.sanitizePackageName(it) }

    /**
     * One script that tries every package on its own, a few at a time. `cmd package suspend`
     * aborts the whole call at the first package it rejects (not installed, or protected on
     * this device), so a shared call would leave the rest untouched and force a slow retry
     * per package. Each line reports `FXS|pkg|exitCode|notInstalled` so nothing is guessed.
     */
    fun suspendScript(packages: List<String>, suspended: Boolean): String =
        packages.chunked(SUSPEND_PARALLELISM).joinToString("\n") { chunk ->
            chunk.joinToString("\n") { pkg ->
                "( out=$(cmd package ${verb(suspended)} --user 0 $pkg 2>&1); rc=\$?; " +
                    "if echo \"\$out\" | grep -qiE '$NOT_INSTALLED_PATTERN'; then gone=1; else gone=0; fi; " +
                    "msg=\$(printf '%s' \"\$out\" | tr '\\n|' '  ' | cut -c1-$MESSAGE_MAX_CHARS); " +
                    "echo \"$SUSPEND_MARKER$pkg|\$rc|\$gone|\$msg\" ) &"
            } + "\nwait"
        }

    /**
     * Suspends or restores [packages] in one privileged call. A package that is not installed
     * is skipped; any other rejection is reported in the outcome. [run] returns the exit code
     * and output of a command; it is inline so callers may use suspending executors.
     */
    inline fun applySuspend(
        packages: List<String>,
        suspended: Boolean,
        run: (String) -> Pair<Int, String>
    ): SuspendOutcome {
        val valid = validPackages(packages)
        if (valid.isEmpty()) return SuspendOutcome(emptyList(), 0)
        val (_, output) = run(suspendScript(valid, suspended))
        return parseSuspendReport(valid, output, suspended)
    }

    /**
     * Packages with no result line are reported failed, so a dropped call is never a success.
     * Every package gets one log line with the shell's own message, so a skipped app can be
     * explained from the log alone.
     */
    fun parseSuspendReport(packages: List<String>, output: String, suspended: Boolean = true): SuspendOutcome {
        val action = verb(suspended)
        val results = output.lineSequence()
            .filter { it.startsWith(SUSPEND_MARKER) }
            .mapNotNull { line ->
                val parts = line.removePrefix(SUSPEND_MARKER).split('|', limit = REPORT_FIELDS)
                if (parts.size >= MIN_REPORT_FIELDS) parts[0] to parts.drop(1) else null
            }
            .toMap()
        val failed = mutableListOf<String>()
        var succeeded = 0
        for (pkg in packages) {
            val result = results[pkg]
            val rc = result?.getOrNull(0)
            val gone = result?.getOrNull(1)
            val msg = result?.getOrNull(2).orEmpty().trim()
            when {
                result == null -> {
                    failed.add(pkg)
                    FrameXLog.w("$action FAILED $pkg: no result line from the shell", tag = TAG)
                }
                rc == "0" -> {
                    succeeded++
                    FrameXLog.i("$action OK $pkg", tag = TAG)
                }
                gone == "1" -> FrameXLog.i("$action SKIPPED $pkg: not installed ($msg)", tag = TAG)
                else -> {
                    failed.add(pkg)
                    FrameXLog.w("$action FAILED $pkg: rc=$rc $msg", tag = TAG)
                }
            }
        }
        return SuspendOutcome(failed, succeeded)
    }

    /** One chained payload with a result marker per package, so failures stay attributable. */
    fun appOpBatch(packages: List<String>, opCode: Int, mode: Int): String {
        val modeName = when (mode) {
            1 -> "ignore"
            2 -> "deny"
            else -> "allow"
        }
        return validPackages(packages).joinToString("; ") { pkg ->
            "cmd appops set $pkg $opCode $modeName >/dev/null 2>&1; echo $APP_OP_MARKER\$?"
        }
    }

    fun countAppOpSuccesses(output: String): Int =
        output.lineSequence().count { it.trim() == "${APP_OP_MARKER}0" }

    private fun verb(suspended: Boolean) = if (suspended) "suspend" else "unsuspend"
}
