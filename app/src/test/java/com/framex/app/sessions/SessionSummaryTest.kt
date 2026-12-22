package com.framex.app.sessions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionSummaryTest {

    @Test
    fun accumulator_averagesFpsIgnoringGaps_andKeepsPeakTemp() {
        val acc = SessionSummaryAccumulator()
        acc.add(fps = 60, tempC = 36.4f, batteryLevel = 80)
        acc.add(fps = 0, tempC = 0f, batteryLevel = -1)
        acc.add(fps = 30, tempC = 41.6f, batteryLevel = 78)
        val summary = acc.build(1_000L, 90, "com.game", "Game")
        assertEquals(45, summary.avgFps)
        assertEquals(42, summary.peakTempC)
        assertEquals(2, summary.batteryDropPercent)
        assertEquals(3, acc.sampleCount)
    }

    @Test
    fun accumulator_reportsNoDropWhenChargingOrUnknown() {
        val charging = SessionSummaryAccumulator()
        charging.add(60, 30f, 50)
        charging.add(60, 30f, 55)
        assertNull(charging.build(1L, 60, "", "").batteryDropPercent)

        val unknown = SessionSummaryAccumulator()
        unknown.add(60, 30f, -1)
        assertNull(unknown.build(1L, 60, "", "").batteryDropPercent)
    }

    @Test
    fun json_roundTrips_andToleratesDamage() {
        val list = listOf(
            GameSessionSummary(5L, 120, "a.b", "A B", 58, 44, 3),
            GameSessionSummary(4L, 60, "", "", 0, 0, null)
        )
        assertEquals(list, SessionSummaryJson.decode(SessionSummaryJson.encode(list)))
        assertEquals(emptyList<GameSessionSummary>(), SessionSummaryJson.decode("not json"))
        assertEquals(emptyList<GameSessionSummary>(), SessionSummaryJson.decode(null))
        assertEquals(1, SessionSummaryJson.decode("""[{"at":0},{"at":9,"sec":1}]""").size)
    }
}
