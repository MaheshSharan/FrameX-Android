package com.framex.app.device

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import android.os.Build
import com.framex.app.utils.FrameXLog
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
open class DeviceDiagnosticManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val properties = ConcurrentHashMap<String, String>()

    /** A system property, or null when unset or unreadable. Only successful reads are cached. */
    private fun getProperty(key: String): String? {
        val value = properties[key] ?: readSystemProperty(key)?.also { properties[key] = it }
        return value?.ifBlank { null }
    }

    /** The SoC name from the build alone, or null below Android 12. Safe on any thread. */
    fun buildSocName(): String? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL?.takeIf { it.isNotBlank() && it != Build.UNKNOWN }
        } else {
            null
        }

    /**
     * The SoC name. When the build does not know it, the board property needs a process, so call
     * this off the main thread; each property is read once and then cached.
     */
    open fun socIdentifier(): String = buildSocName() ?: getProperty(BOARD_PLATFORM) ?: Build.HARDWARE

    open fun getMaxHardwareRefreshRate(): Float {
        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? android.hardware.display.DisplayManager
        val display = displayManager?.getDisplay(android.view.Display.DEFAULT_DISPLAY)
        var maxHz = 60.0f
        display?.supportedModes?.forEach { mode ->
            if (mode.refreshRate > maxHz) {
                maxHz = mode.refreshRate
            }
        }
        return maxHz
    }

    open fun getAvailableMemoryBytes(): Long {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? android.app.ActivityManager ?: return 0L
        val memInfo = android.app.ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        return memInfo.availMem
    }

    /** Null when the process could not run or did not answer in time. */
    private fun readSystemProperty(key: String): String? {
        var process: Process? = null
        return try {
            process = Runtime.getRuntime().exec(arrayOf("getprop", key))
            if (!process.waitFor(PROPERTY_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                FrameXLog.w("getprop $key timed out", tag = TAG)
                process.destroyForcibly()
                return null
            }
            BufferedReader(InputStreamReader(process.inputStream)).use { it.readLine().orEmpty().trim() }
        } catch (e: IOException) {
            FrameXLog.w("getprop $key failed", e, tag = TAG)
            null
        } finally {
            process?.destroy()
        }
    }

    private companion object {
        const val TAG = "DeviceDiagnostic"
        const val BOARD_PLATFORM = "ro.board.platform"
        const val PROPERTY_TIMEOUT_SECONDS = 2L
    }
}
