package com.framex.app.metrics.monitors

import com.framex.app.metrics.MetricReadStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FpsMonitorParserTest {

    @Test
    fun `parseTimestats extracts fps janky and total frames`() {
        val sample = """
            totalFrames = 3600
            missedFrames = 2
            averageFPS = 59.84
        """.trimIndent()

        val result = FpsMonitor.parseTimestats(sample)
        assertNotNull(result)
        assertEquals(60, result!!.fps)
        assertEquals(2, result.jankyFrames)
        assertEquals(3600, result.totalFrames)
        assertEquals(MetricReadStatus.Ok, result.readStatus)
    }

    @Test
    fun `parseTimestats returns null when output is blank or lacks averageFPS`() {
        assertNull(FpsMonitor.parseTimestats(""))
        assertNull(FpsMonitor.parseTimestats("8333333"))
    }

    @Test
    fun `parseRingBuffer reads latest entry from HyperOS 4 SurfaceFlinger dump`() {
        val sample = """
            FPS ring buffer:
            (1) 21:55:23.201 fps=17.95 dur=1002.76 max=262.49 min=5.87
            (2) 21:55:24.206 fps=43.75 dur=1005.77 max=51.09 min=7.11
        """.trimIndent()

        val result = FpsMonitor.parseRingBuffer(sample)
        assertNotNull(result)
        assertEquals(44, result!!.fps)
        assertEquals(51, result.maxFrameTimeMs)
        assertEquals(MetricReadStatus.Ok, result.readStatus)
    }

    @Test
    fun `parseRingBuffer returns null when no fps entries exist`() {
        assertNull(FpsMonitor.parseRingBuffer(""))
        assertNull(FpsMonitor.parseRingBuffer("FPS ring buffer:\n(empty)"))
    }
}
