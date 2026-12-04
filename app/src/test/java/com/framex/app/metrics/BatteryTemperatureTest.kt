package com.framex.app.metrics

import org.junit.Assert.assertEquals
import org.junit.Test

class BatteryTemperatureTest {

    @Test
    fun broadcastValueWinsWhenPresent() {
        assertEquals(31.5f, resolveBatteryTempC(31.5f, 40f), 0f)
    }

    @Test
    fun thermalServiceFillsInWhenBroadcastReportsZero() {
        assertEquals(36.2f, resolveBatteryTempC(0f, 36.2f), 0f)
    }

    @Test
    fun noSourceMeansNoReading() {
        assertEquals(0f, resolveBatteryTempC(0f, 0f), 0f)
        assertEquals(0f, resolveBatteryTempC(0f, -5f), 0f)
    }
}
