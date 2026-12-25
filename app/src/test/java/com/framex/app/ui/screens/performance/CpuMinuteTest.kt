package com.framex.app.ui.screens.performance

import com.framex.app.ui.screens.performance.components.fpsGuides
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CpuMinuteTest {

    @Test
    fun theHandWrapsAndOverwritesTheOldestSecond() {
        val recorder = CpuMinuteRecorder()
        var minute = CpuMinute()
        for (second in 1..62) minute = recorder.add(second, second * 1_000L)

        assertEquals(1, minute.newestSlot)
        assertEquals(62, minute.latest)
        assertEquals(3, minute.loads[2])
        assertEquals(59, minute.ageOf(2))
        assertTrue((0 until SECONDS_PER_MINUTE).all(minute::isLit))
    }

    @Test
    fun marksAheadOfTheHandStayUnlitDuringTheFirstMinute() {
        val recorder = CpuMinuteRecorder()
        recorder.add(10, 1_000L)
        val minute = recorder.add(20, 2_000L)

        assertTrue(minute.isLit(0) && minute.isLit(1))
        assertFalse(minute.isLit(2))
        assertNull(minute.loads[2])
        assertNull(CpuMinute().latest)
    }

    @Test
    fun afterAPauseTheOldSpokesRemainButUnlit() {
        val recorder = CpuMinuteRecorder()
        recorder.add(10, 1_000L)
        val minute = recorder.add(20, 60_000L)

        assertEquals(10, minute.loads[0])
        assertFalse(minute.isLit(0))
        assertEquals(20, minute.latest)
        assertEquals(1, minute.litCount)
    }

    @Test
    fun guidesFollowTheFastestReading() {
        assertEquals(listOf(30, 60), fpsGuides(emptyList()))
        assertEquals(listOf(60, 90), fpsGuides(listOf(40, 90)))
        assertEquals(listOf(60, 120), fpsGuides(listOf(60, 121)))
        assertEquals(listOf(60, 144), fpsGuides(listOf(143)))
    }
}
