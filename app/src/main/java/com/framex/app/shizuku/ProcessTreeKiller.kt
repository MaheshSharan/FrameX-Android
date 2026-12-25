package com.framex.app.shizuku

import com.framex.app.utils.FrameXLog
import java.util.concurrent.TimeUnit

/**
 * Ends a timed-out shell command together with the processes it started.
 *
 * `Process.destroyForcibly()` only signals the `sh` we spawned. A stalled child such as `dumpsys`
 * or `cmd` would otherwise keep running and keep holding its binder or kernel node.
 */
internal object ProcessTreeKiller {

    /** Pids below [rootPid] in a `ps -A -o PID=,PPID=` listing, deepest first. */
    fun descendantsOf(rootPid: Int, psOutput: String): List<Int> {
        val children = HashMap<Int, MutableList<Int>>()
        psOutput.lineSequence().forEach { line ->
            val parts = line.trim().split(WHITESPACE)
            val pid = parts.getOrNull(0)?.toIntOrNull() ?: return@forEach
            val parent = parts.getOrNull(1)?.toIntOrNull() ?: return@forEach
            children.getOrPut(parent) { mutableListOf() }.add(pid)
        }
        val ordered = ArrayList<Int>()
        // The root starts as visited so a pid cycle can never list it as its own child.
        val visited = hashSetOf(rootPid)
        fun visit(pid: Int) {
            for (child in children[pid].orEmpty()) {
                if (visited.add(child)) {
                    visit(child)
                    ordered.add(child)
                }
            }
        }
        visit(rootPid)
        return ordered
    }

    /** Best effort: kills every descendant of [process], then [process] itself. */
    fun kill(process: Process, tag: String) {
        val pid = pidOf(process)
        if (pid != null) killDescendants(pid, tag)
        process.destroyForcibly()
    }

    private fun killDescendants(rootPid: Int, tag: String) {
        try {
            val listing = ProcessBuilder("sh", "-c", "ps -A -o PID=,PPID=")
                .redirectErrorStream(true)
                .start()
            val text = listing.inputStream.bufferedReader().use { it.readText().take(MAX_LISTING_CHARS) }
            if (!listing.waitFor(LISTING_TIMEOUT_MS, TimeUnit.MILLISECONDS)) listing.destroyForcibly()
            val victims = descendantsOf(rootPid, text)
            if (victims.isEmpty()) return
            ProcessBuilder("sh", "-c", "kill -9 ${victims.joinToString(" ")}")
                .redirectErrorStream(true)
                .start()
                .also { if (!it.waitFor(LISTING_TIMEOUT_MS, TimeUnit.MILLISECONDS)) it.destroyForcibly() }
        } catch (e: Exception) {
            FrameXLog.w("Could not kill child processes of $rootPid", e, tag = tag)
        }
    }

    /** Hidden field on the platform Process implementation; null when it is not present. */
    private fun pidOf(process: Process): Int? = try {
        process.javaClass.getDeclaredField("pid").apply { isAccessible = true }.getInt(process)
    } catch (_: Exception) {
        null
    }

    private val WHITESPACE = Regex("\\s+")
    private const val LISTING_TIMEOUT_MS = 2_000L
    private const val MAX_LISTING_CHARS = 256 * 1024
}
