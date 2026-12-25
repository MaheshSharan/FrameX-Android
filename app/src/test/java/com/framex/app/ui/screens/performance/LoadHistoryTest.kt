package com.framex.app.ui.screens.performance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LoadHistoryTest {

    private fun sample(cpu: Int) = LoadSample(cpuPercent = cpu, ramUsedGb = 4f, ramTotalGb = 8f)

    @Test
    fun keepsOnlyTheLastMinute() {
        val history = LoadHistory()
        var latest = emptyList<LoadSample>()
        for (second in 1..70) latest = history.add(sample(second), second * 1_000L)

        assertEquals(LOAD_HISTORY_SECONDS, latest.size)
        assertEquals(11, latest.first().cpuPercent)
        assertEquals(70, latest.last().cpuPercent)
    }

    @Test
    fun startsOverAfterAPause() {
        val history = LoadHistory()
        history.add(sample(10), 1_000L)

        assertEquals(listOf(sample(20)), history.add(sample(20), 60_000L))
    }

    @Test
    fun memoryWithoutATotalHasNoPercentage() {
        assertEquals(50, sample(1).ramPercent)
        assertNull(LoadSample(cpuPercent = 1, ramUsedGb = 0f, ramTotalGb = 0f).ramPercent)
    }
}
