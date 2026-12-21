package com.framex.app.metrics

import androidx.compose.runtime.Immutable

@Immutable
data class MetricsState(
    val fps: Int = 0,
    val jankyFrames: Int = 0,
    val totalFrames: Int = 0,
    val frameTimeMs: Int = 0,
    val fpsReadStatus: MetricReadStatus = MetricReadStatus.Loading,
    val cpuMhz: Int = 0,
    val cpuPercentage: Int? = null,
    val cpuClusterUltraMhz: Int? = null,
    val cpuClusterPerfMhz: Int? = null,
    val cpuClusterEffMhz: Int? = null,
    val cpuClusters: List<CpuClusterMetric> = emptyList(),
    val cpuReadStatus: MetricReadStatus = MetricReadStatus.Loading,
    val ramUsedGb: Float = 0f,
    val ramTotalGb: Float = 0f,
    val batteryTempC: Float = 0f,
    val batteryLevel: Int = -1,
    val batteryVoltageMv: Int = 0,
    val batteryCurrentMa: Float = 0f,
    val powerWatts: Float = 0f,
    val currentTime: String = "",
    val sessionElapsedSec: Long = 0L,
    val networkRxKbps: Float = 0f,
    val networkTxKbps: Float = 0f,
    val pingMs: Int = 0,
    val pingReadStatus: MetricReadStatus = MetricReadStatus.Loading,
    val thermalCpuC: Float = 0f,
    val thermalGpuC: Float = 0f,
    val thermalNpuC: Float = 0f,
    val thermalSkinC: Float = 0f,
    val thermalStatus: Int = 0,
    val thermalReadStatus: MetricReadStatus = MetricReadStatus.Loading,
    val hasThermalCpu: Boolean = false,
    val hasThermalGpu: Boolean = false,
    val hasThermalNpu: Boolean = false,
    val hasThermalSkin: Boolean = false,
    val hasThermalBattery: Boolean = false,

    /** The thermal service's battery sensor; the fallback when the battery broadcast reports 0. */
    val thermalBatteryC: Float = 0f,
    val isThrottling: Boolean = false,
    val topProcessName: String? = null,
    val topProcessCpuPercent: Float = 0f,
    val topProcesses: List<CpuInfoTopParser.TopProcess> = emptyList(),
    val topProcessReadStatus: MetricReadStatus = MetricReadStatus.Loading
)

/** Identifiers of the metric modules, as stored in settings and requested from the engine. */
internal const val MODULE_FPS = "fps"
internal const val MODULE_CPU = "cpu"
internal const val MODULE_CPU_CLUSTER = "cpu_cluster"
internal const val MODULE_RAM = "ram"
internal const val MODULE_TEMP = "temp"
internal const val MODULE_THERMAL = "thermal"
internal const val MODULE_BATTERY_LEVEL = "battery_level"
internal const val MODULE_NET = "net"
internal const val MODULE_PING = "ping"
internal const val MODULE_POWER = "power"
internal const val MODULE_TOP_PROCESS = "top_process"

/** Zeroes the readings of one module when it stops polling, so stale values are never shown. */
internal fun MetricsState.withModuleCleared(module: String): MetricsState = when (module) {
    MODULE_FPS -> copy(
        fps = 0, jankyFrames = 0, totalFrames = 0, frameTimeMs = 0,
        fpsReadStatus = MetricReadStatus.Loading
    )
    MODULE_RAM -> copy(ramUsedGb = 0f, ramTotalGb = 0f)
    MODULE_NET -> copy(networkRxKbps = 0f, networkTxKbps = 0f)
    MODULE_THERMAL -> copy(
        thermalCpuC = 0f, thermalGpuC = 0f, thermalNpuC = 0f, thermalSkinC = 0f,
        thermalStatus = 0, thermalReadStatus = MetricReadStatus.Loading,
        hasThermalCpu = false, hasThermalGpu = false, hasThermalNpu = false,
        hasThermalSkin = false, hasThermalBattery = false, isThrottling = false
    )
    MODULE_PING -> copy(pingMs = 0, pingReadStatus = MetricReadStatus.Loading)
    MODULE_TOP_PROCESS -> copy(
        topProcessName = null, topProcessCpuPercent = 0f, topProcesses = emptyList(),
        topProcessReadStatus = MetricReadStatus.Loading
    )
    else -> this
}
