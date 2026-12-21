package com.framex.app.metrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MetricsStateTest {

    private val defaults = MetricsState()

    private val busy = MetricsState(
        fps = 60, jankyFrames = 3, totalFrames = 10, frameTimeMs = 16, fpsReadStatus = MetricReadStatus.Ok,
        ramUsedGb = 4f, ramTotalGb = 8f, networkRxKbps = 5f, networkTxKbps = 6f,
        thermalCpuC = 70f, thermalGpuC = 60f, thermalNpuC = 50f, thermalSkinC = 40f, thermalStatus = 2,
        thermalReadStatus = MetricReadStatus.Ok, hasThermalCpu = true, hasThermalGpu = true,
        hasThermalNpu = true, hasThermalSkin = true, hasThermalBattery = true, isThrottling = true,
        pingMs = 30, pingReadStatus = MetricReadStatus.Ok,
        topProcessName = "game", topProcessCpuPercent = 40f, topProcessReadStatus = MetricReadStatus.Ok
    )

    @Test
    fun everyModule_returnsItsFieldsToTheDefaults() {
        assertEquals(defaults.fps, busy.withModuleCleared(MODULE_FPS).fps)
        assertEquals(defaults.fpsReadStatus, busy.withModuleCleared(MODULE_FPS).fpsReadStatus)
        assertEquals(defaults.ramTotalGb, busy.withModuleCleared(MODULE_RAM).ramTotalGb)
        assertEquals(defaults.networkTxKbps, busy.withModuleCleared(MODULE_NET).networkTxKbps)
        assertEquals(defaults.pingReadStatus, busy.withModuleCleared(MODULE_PING).pingReadStatus)
        val thermal = busy.withModuleCleared(MODULE_THERMAL)
        assertEquals(defaults.thermalCpuC, thermal.thermalCpuC)
        assertEquals(defaults.hasThermalBattery, thermal.hasThermalBattery)
        assertEquals(defaults.isThrottling, thermal.isThrottling)
        assertNull(busy.withModuleCleared(MODULE_TOP_PROCESS).topProcessName)
    }

    @Test
    fun clearingOneModule_leavesTheOthersUntouched() {
        val cleared = busy.withModuleCleared(MODULE_FPS)
        assertEquals(4f, cleared.ramUsedGb)
        assertEquals(70f, cleared.thermalCpuC)
        assertEquals(30, cleared.pingMs)
    }

    @Test
    fun unknownModule_changesNothing() {
        assertEquals(busy, busy.withModuleCleared("clock"))
    }
}
