package com.framex.app.sessions

import com.framex.app.metrics.CpuClusterMetric
import com.framex.app.metrics.MetricsEngine
import com.framex.app.metrics.MetricsState
import com.framex.app.ui.screens.sessiondetail.downsampleForChart
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionChartDownsampleTest {

    private fun snap(i: Int, fps: Int) = MetricsEngine.MetricsSnapshot(i * 1_000L, MetricsState(fps = fps))

    @Test
    fun shortTimelinesAreDrawnAsIs() {
        val timeline = List(100) { snap(it, 60) }
        assertEquals(timeline, downsampleForChart(timeline))
    }

    @Test
    fun longTimelinesKeepDropsAndPeaksInOrder() {
        val timeline = List(14_400) { i -> snap(i, if (i == 7_000) 5 else if (i == 9_000) 144 else 60) }
        val drawn = downsampleForChart(timeline)
        assertTrue(drawn.size <= 600)
        assertTrue(drawn.any { it.state.fps == 5 })
        assertTrue(drawn.any { it.state.fps == 144 })
        assertEquals(drawn.sortedBy { it.timestampMs }, drawn)
    }

    @Test
    fun clusterLabelsWithCommasSurviveTheCsv() {
        val state = MetricsState(cpuClusters = listOf(CpuClusterMetric(0, "CPU 0,2,4", emptyList(), 1800, 2000, 40)))
        val csv = SessionTimelineCodec.encode(0L, listOf(MetricsEngine.MetricsSnapshot(1_000L, state)))
        val decoded = SessionTimelineCodec.decode(0L, csv).single()
        assertEquals(1, decoded.state.cpuClusters.size)
        assertEquals(40, decoded.state.cpuClusters.single().usagePercent)
    }
}
