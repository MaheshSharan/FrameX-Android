package com.framex.app.ui.screens.performance

import com.framex.app.ui.screens.performance.components.fpsGuides
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CpuMinuteTest {

    @Test
    fun theHandWrapsAndOverwritesTheOldestSecond() {
        val recorder = CpuMinuteRecorder()
        var minute = CpuMinute()
        for (second in 1..62) minute = recorder.add(second, second * 1_000L)

        assertEquals(60, minute.loads.size)
        assertEquals(1, minute.newestSlot)
        assertEquals(62, minute.loadAt(1))
        assertEquals(3, minute.loadAt(2))
        assertEquals(59, minute.ageOf(2))
    }

    @Test
    fun marksAheadOfTheHandAreEmptyDuringTheFirstMinute() {
        val recorder = CpuMinuteRecorder()
        recorder.add(10, 1_000L)
        val minute = recorder.add(20, 2_000L)

        assertEquals(10, minute.loadAt(0))
        assertEquals(20, minute.loadAt(1))
        assertNull(minute.loadAt(2))
        assertNull(CpuMinute().loadAt(0))
    }

    @Test
    fun aPauseStartsANewMinute() {
        val recorder = CpuMinuteRecorder()
        recorder.add(10, 1_000L)

        assertEquals(CpuMinute(listOf(20), 0), recorder.add(20, 60_000L))
    }

    @Test
    fun guidesFollowTheFastestReading() {
        assertEquals(listOf(30, 60), fpsGuides(emptyList()))
        assertEquals(listOf(60, 90), fpsGuides(listOf(40, 90)))
        assertEquals(listOf(60, 120), fpsGuides(listOf(60, 121)))
        assertEquals(listOf(60, 144), fpsGuides(listOf(143)))
    }
}
