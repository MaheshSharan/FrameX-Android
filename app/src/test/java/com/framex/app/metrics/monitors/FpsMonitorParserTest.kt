package com.framex.app.metrics.monitors

import com.framex.app.metrics.MetricReadStatus
import org.junit.Assert.assertEquals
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
        val parsed = requireNotNull(result)
        assertEquals(60, parsed.fps)
        assertEquals(2, parsed.jankyFrames)
        assertEquals(3600, parsed.totalFrames)
        assertEquals(MetricReadStatus.Ok, parsed.readStatus)
    }

    @Test
    fun `parseTimestats returns null when output is blank or lacks averageFPS`() {
        assertNull(FpsMonitor.parseTimestats(""))
        assertNull(FpsMonitor.parseTimestats("8333333"))
    }

    private val ring = """
        FPS ring buffer:
        (1) 21:55:23.201 fps=17.95 dur=1002.76 max=262.49 min=5.87
        (2) 21:55:24.206 fps=43.75 dur=1005.77 max=51.09 min=7.11
    """.trimIndent()

    private fun msOfDay(h: Int, m: Int, s: Int, ms: Int = 0) =
        h * 3_600_000L + m * 60_000L + s * 1000L + ms

    @Test
    fun `parseRingBuffer reads latest entry from HyperOS 4 SurfaceFlinger dump`() {
        val result = FpsMonitor.parseRingBuffer(ring, nowOfDayMs = msOfDay(21, 55, 25))
        val parsed = requireNotNull(result)
        assertEquals(44, parsed.fps)
        assertEquals(51, parsed.maxFrameTimeMs)
        assertEquals(MetricReadStatus.Ok, parsed.readStatus)
    }

    @Test
    fun `parseRingBuffer reports stale when the newest entry is old`() {
        val result = FpsMonitor.parseRingBuffer(ring, lastKnownFps = 60, nowOfDayMs = msOfDay(21, 55, 40))
        assertEquals(MetricReadStatus.Stale, result?.readStatus)
        assertEquals(60, result?.fps)
    }

    @Test
    fun `parseRingBuffer age survives midnight`() {
        val late = "FPS ring buffer:\n(1) 23:59:59.500 fps=30.0 dur=1000 max=40.0 min=10.0"
        val result = FpsMonitor.parseRingBuffer(late, nowOfDayMs = msOfDay(0, 0, 1))
        assertEquals(MetricReadStatus.Ok, result?.readStatus)
    }

    @Test
    fun `parseRingBuffer treats an entry ahead of the clock as fresh`() {
        val result = FpsMonitor.parseRingBuffer(ring, nowOfDayMs = msOfDay(21, 55, 24, 100))
        assertEquals(MetricReadStatus.Ok, result?.readStatus)
    }

    @Test
    fun `parseRingBuffer returns null when no fps entries exist`() {
        assertNull(FpsMonitor.parseRingBuffer(""))
        assertNull(FpsMonitor.parseRingBuffer("FPS ring buffer:\n(empty)"))
    }

    private val live = FpsMonitor.FpsState(fps = 45, readStatus = MetricReadStatus.Ok)
    private val staleRing = FpsMonitor.FpsState(fps = 45, readStatus = MetricReadStatus.Stale)

    @Test
    fun `nextStep does not switch on a single timestats miss`() {
        val step = FpsMonitor.nextStep(null, live, misses = 0, lastKnownFps = 0)
        assertEquals(false, step.useRingBuffer)
        assertEquals(1, step.timestatsMisses)
        assertEquals(45, step.lastKnownFps)
    }

    @Test
    fun `nextStep switches after three live ring misses`() {
        val step = FpsMonitor.nextStep(null, live, misses = 2, lastKnownFps = 0)
        assertEquals(true, step.useRingBuffer)
    }

    @Test
    fun `nextStep never switches on a stale or missing ring`() {
        assertEquals(false, FpsMonitor.nextStep(null, staleRing, misses = 2, lastKnownFps = 45).useRingBuffer)
        val none = FpsMonitor.nextStep(null, null, misses = 2, lastKnownFps = 45)
        assertEquals(false, none.useRingBuffer)
        assertEquals(MetricReadStatus.Stale, none.emit.readStatus)
    }

    @Test
    fun `nextStep resets the miss count when timestats answers`() {
        val step = FpsMonitor.nextStep(live, null, misses = 2, lastKnownFps = 0)
        assertEquals(0, step.timestatsMisses)
        assertEquals(false, step.useRingBuffer)
    }
}
