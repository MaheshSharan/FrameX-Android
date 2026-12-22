package com.framex.app.shizuku

import com.framex.app.privilege.scripts.ThermalScripts
import java.io.File

/**
 * Reads raw zone temperatures from /sys/class/thermal for devices where neither the thermal
 * service reflection path nor dumpsys exposes sensor data (HAL not ready, legacy Qualcomm).
 *
 * Paths are discovered once and cached; direct JVM file reads avoid forking a shell, and a
 * single targeted `cat` batch covers the case where only the shell may read them. The cache is
 * dropped whenever it stops yielding data, so an OTA or permission change heals itself.
 */
internal class SysfsThermalReader(private val runShell: (String) -> String) {

    private data class ZonePaths(val typeFile: File, val tempFile: File)

    @Volatile
    private var cachedZones: List<ZonePaths>? = null

    fun read(): String? {
        readCachedZones()?.let { return it }
        cachedZones = null
        readDiscoveredZones()?.let { return it }
        val dump = runShell(ThermalScripts.SYSFS_COMMAND)
        return dump.takeIf { it.isNotBlank() && ThermalScripts.sysfsHasSensorData(it) }
    }

    private fun readCachedZones(): String? {
        val cached = cachedZones.orEmpty()
        if (cached.isEmpty()) return null
        val sb = StringBuilder()
        var unreadable = 0
        for (zone in cached) {
            val row = readZone(zone)
            if (row == null) unreadable++ else sb.append(row).append('\n')
        }
        if (sb.isNotEmpty()) return sb.toString()
        return if (unreadable > 0) readCachedZonesViaShell(cached) else null
    }

    private fun readZone(zone: ZonePaths): String? = try {
        if (zone.typeFile.canRead() && zone.tempFile.canRead()) {
            val type = zone.typeFile.readText().trim()
            val temp = zone.tempFile.readText().trim()
            if (type.isNotEmpty() && temp.isNotEmpty()) "$type:$temp" else null
        } else {
            null
        }
    } catch (_: Exception) {
        null
    }

    private fun readCachedZonesViaShell(zones: List<ZonePaths>): String? {
        val command = buildString {
            append("sh -c '")
            for (zone in zones) {
                append("echo \"\$(cat ").append(zone.typeFile.absolutePath)
                    .append(" 2>/dev/null):\$(cat ").append(zone.tempFile.absolutePath)
                    .append(" 2>/dev/null)\"; ")
            }
            append("'")
        }
        val result = runShell(command)
        return result.takeIf { it.isNotBlank() && it.lines().any { line -> line.contains(":") } }
    }

    private fun readDiscoveredZones(): String? {
        val thermalDir = File(THERMAL_DIR)
        val zoneDirs = thermalDir.listFiles { dir, name ->
            dir.isDirectory && name.startsWith("thermal_zone")
        }
        if (zoneDirs.isNullOrEmpty()) return null
        val discovered = mutableListOf<ZonePaths>()
        val out = StringBuilder()
        for (dir in zoneDirs) {
            val typeFile = File(dir, "type")
            val tempFile = File(dir, "temp")
            if (!typeFile.exists() || !tempFile.exists()) continue
            discovered.add(ZonePaths(typeFile, tempFile))
            val type = readFirstLineFast(typeFile)
            val temp = readFirstLineFast(tempFile)
            if (type.isNotEmpty() && temp.isNotEmpty()) out.append(type).append(':').append(temp).append('\n')
        }
        appendCoolingDevices(thermalDir, out)
        if (discovered.isNotEmpty()) cachedZones = discovered
        return out.toString().takeIf { it.isNotEmpty() }
    }

    private fun appendCoolingDevices(thermalDir: File, out: StringBuilder) {
        val coolingDirs = thermalDir.listFiles { dir, name ->
            dir.isDirectory && name.startsWith("cooling_device")
        }.orEmpty()
        for (dir in coolingDirs) {
            val type = readFirstLineFast(File(dir, "type"))
            val state = readFirstLineFast(File(dir, "cur_state"))
            if (type.isNotEmpty() && state.isNotEmpty()) {
                out.append("cooling: ").append(type).append(' ').append(state).append('\n')
            }
        }
    }

    private companion object {
        const val THERMAL_DIR = "/sys/class/thermal"
    }
}
