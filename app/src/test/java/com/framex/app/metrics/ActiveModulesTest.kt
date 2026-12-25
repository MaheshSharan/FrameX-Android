package com.framex.app.metrics

import org.junit.Assert.assertEquals
import org.junit.Test

class ActiveModulesTest {

    private val requests = mapOf(
        "dashboard_screen" to setOf("ram"),
        SESSION_LOG_REQUESTER to setOf("cpu")
    )

    @Test
    fun screenOnRunsEveryConsumer() {
        val modules = activeModules(true, setOf("fps"), requests, gamingActive = true)
        assertEquals(setOf("fps", "ram", "cpu", MODULE_THERMAL), modules)
    }

    @Test
    fun screenOffKeepsOnlyTheSessionLog() {
        assertEquals(setOf("cpu"), activeModules(false, setOf("fps"), requests, gamingActive = true))
        val withoutLog = requests - SESSION_LOG_REQUESTER
        assertEquals(emptySet<String>(), activeModules(false, setOf("fps"), withoutLog, gamingActive = true))
    }

    @Test
    fun batterySaverReadsOnlyWhatTheOverlayShows() {
        val enabled = setOf("fps", "cpu")
        val order = listOf("ram", "fps", "cpu")
        val hidden = OverlayView(hidden = true)
        val collapsed = OverlayView(collapsed = true)

        assertEquals(enabled, overlayModules(enabled, order, hidden, batterySaver = false))
        assertEquals(emptySet<String>(), overlayModules(enabled, order, hidden, batterySaver = true))
        assertEquals(setOf("fps"), overlayModules(enabled, order, collapsed, batterySaver = true))
        assertEquals(enabled, overlayModules(enabled, order, OverlayView(), batterySaver = true))
    }
}
