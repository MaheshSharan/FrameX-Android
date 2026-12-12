package com.framex.app.device

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
open class DeviceDiagnosticManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun getProperty(key: String): String? {
        return readSystemProperty(key).ifBlank { null }
    }

    fun getDeviceModelInfo(): String {
        val model = getProperty("ro.product.model") ?: android.os.Build.MODEL
        val brand = getProperty("ro.product.brand") ?: android.os.Build.BRAND
        return "${brand.uppercase()} $model"
    }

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

    private fun readSystemProperty(key: String): String {
        var process: Process? = null
        return try {
            process = Runtime.getRuntime().exec(arrayOf("getprop", key))
            val completed = process.waitFor(2, TimeUnit.SECONDS)
            if (!completed) {
                process.destroyForcibly()
                return ""
            }
            BufferedReader(InputStreamReader(process.inputStream)).use { it.readLine().orEmpty().trim() }
        } catch (_: Exception) {
            ""
        } finally {
            process?.destroy()
        }
    }
}
