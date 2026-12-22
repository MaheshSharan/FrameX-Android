package com.framex.app.sessions

import com.framex.app.metrics.CpuClusterMetric
import com.framex.app.metrics.MetricsEngine
import com.framex.app.metrics.MetricsState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionTimelineCodecTest {

    private val start = 1_000_000L

    @Test
    fun roundTripsTheFieldsTheChartsRead() {
        val state = MetricsState(
            fps = 118, frameTimeMs = 9, thermalCpuC = 41.5f, batteryTempC = 33.2f, batteryLevel = 77,
            powerWatts = 3.25f, cpuPercentage = 54, cpuMhz = 2800,
            cpuClusters = listOf(CpuClusterMetric(0, "0-3", emptyList(), 1800, 2000, 40), CpuClusterMetric(4, "4-7", emptyList(), 2800, 3000, null))
        )
        val decoded = SessionTimelineCodec.decode(start, SessionTimelineCodec.encode(start, listOf(MetricsEngine.MetricsSnapshot(start + 1_000, state))))
        assertEquals(1, decoded.size)
        val d = decoded.single()
        assertEquals(start + 1_000, d.timestampMs)
        assertEquals(state.fps, d.state.fps)
        assertEquals(state.frameTimeMs, d.state.frameTimeMs)
        assertEquals(41.5f, d.state.thermalCpuC)
        assertEquals(33.2f, d.state.batteryTempC)
        assertEquals(77, d.state.batteryLevel)
        assertEquals(3.25f, d.state.powerWatts)
        assertEquals(54, d.state.cpuPercentage)
        assertEquals(2800, d.state.cpuMhz)
        assertEquals(listOf(40, null), d.state.cpuClusters.map { it.usagePercent })
        assertEquals(listOf("0-3", "4-7"), d.state.cpuClusters.map { it.label })
    }

    @Test
    fun skipsDamagedRowsAndMissingCpu() {
        val csv = SessionTimelineCodec.HEADER + "\nbroken\n5,60,16,0.0,0.0,-1,0.00,,0,\n"
        val decoded = SessionTimelineCodec.decode(start, csv)
        assertEquals(1, decoded.size)
        assertNull(decoded.single().state.cpuPercentage)
        assertEquals(emptyList<CpuClusterMetric>(), decoded.single().state.cpuClusters)
    }
}
