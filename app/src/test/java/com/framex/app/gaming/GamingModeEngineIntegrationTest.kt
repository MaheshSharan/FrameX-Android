package com.framex.app.gaming

import com.framex.app.privilege.PrivilegeMode
import com.framex.app.testing.GamingHarness
import com.framex.app.testing.GamingHarness.Companion.PEAK
import com.framex.app.testing.GamingHarness.Companion.TOUCH
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class GamingModeEngineIntegrationTest {

    @get:Rule
    val folder = TemporaryFolder()

    private var harness: GamingHarness? = null

    @After
    fun tearDown() {
        harness?.close()
    }

    private fun start(scanner: SuspendedAppsScanner = QueuedScanner(emptySet())): GamingHarness =
        GamingHarness(folder.root, mapOf(PEAK to "60.0", TOUCH to "1"), scanner).also {
            harness = it
            it.settings.setRefreshRateLock(true)
            it.settings.setTouchBoost(true)
        }

    private fun GamingHarness.assertDeviceUntouched() {
        assertEquals("60.0", device.get(PEAK))
        assertEquals("1", device.get(TOUCH))
        assertFalse(settings.isGamingModeActive())
        assertTrue(settings.getGamingBaselines().isEmpty())
    }

    @Test
    fun enableThenDisable_changesTheDeviceAndPutsItBack() = runBlocking {
        val h = start()

        h.engine.enableGamingMode()

        assertEquals(GamingModeState.Active, h.engine.state.value)
        assertTrue(h.settings.isGamingModeActive())
        assertEquals(PrivilegeMode.SHIZUKU, h.settings.getGamingAppliedVia())
        assertEquals("120", h.device.get(PEAK))

        h.engine.disableGamingMode()

        assertEquals(GamingModeState.Idle, h.engine.state.value)
        h.assertDeviceUntouched()
    }

    @Test
    fun aCrashHalfWayThroughActivationRollsBackWhatWasApplied() = runBlocking {
        val h = start()
        h.backend.intercept = { command ->
            if ("touch_response_speed 2" in command) error("shell died") else null
        }

        h.engine.enableGamingMode()

        assertTrue(h.engine.state.value is GamingModeState.Error)
        h.assertDeviceUntouched()
    }

    @Test
    fun aSingleFailedCommandStillActivatesAndTellsTheUser() = runBlocking {
        val h = start()
        h.device.setReadOnly(TOUCH, true)
        val toast = async(start = CoroutineStart.UNDISPATCHED) { h.engine.toastEvents.first() }

        h.engine.enableGamingMode()

        assertEquals(GamingModeState.Active, h.engine.state.value)
        assertEquals("120", h.device.get(PEAK))
        withTimeout(TOAST_WAIT_MS) { assertTrue(toast.await().isNotBlank()) }
    }

    @Test
    fun withoutPrivilegedAccessNothingChanges() = runBlocking {
        val h = start()
        h.backend.stop()

        h.engine.enableGamingMode()

        assertTrue(h.engine.state.value is GamingModeState.Error)
        h.assertDeviceUntouched()
    }

    @Test
    fun deactivationWithoutAccessKeepsTheRecordAndSucceedsOnRetry() = runBlocking {
        val h = start()
        h.engine.enableGamingMode()
        h.backend.stop()

        h.engine.disableGamingMode()

        val state = h.engine.state.value
        assertTrue(state is GamingModeState.Error && state.whileDeactivating)
        assertTrue(h.settings.isGamingModeActive())

        h.backend.start()
        h.engine.disableGamingMode()
        assertEquals(GamingModeState.Idle, h.engine.state.value)
        h.assertDeviceUntouched()
    }

    @Test
    fun anAppThatStaysSuspendedBlocksDeactivationUntilItIsRestored() = runBlocking {
        val h = start(QueuedScanner(setOf("a.b"), emptySet()))
        h.engine.enableGamingMode()
        h.settings.setGamingAffectedPackages(setOf("a.b"))

        h.engine.disableGamingMode()

        assertTrue(h.engine.state.value is GamingModeState.Error)
        assertEquals(setOf("a.b"), h.settings.getGamingAffectedPackages())

        h.engine.disableGamingMode()
        assertEquals(GamingModeState.Idle, h.engine.state.value)
        assertTrue(h.settings.getGamingAffectedPackages().isEmpty())
    }

    @Test
    fun movingToAnotherGameUndoesTheFirstOneFirst() = runBlocking {
        val h = start()
        h.settings.setCpuPriorityLock(true)
        h.engine.enableGamingMode()
        h.engine.promoteGamePid("com.game.a")
        h.device.clearCalls()

        h.engine.promoteGamePid("com.game.b")

        val calls = h.device.calls()
        val undo = calls.indexOf("cmd activity set-bg-restriction-level --user 0 com.game.a adaptive_bucket")
        val apply = calls.indexOf("cmd activity set-bg-restriction-level --user 0 com.game.b unrestricted")
        assertTrue(calls.toString(), undo >= 0 && apply > undo)
        assertEquals("com.game.b", h.settings.getGamingActiveGamePackage())
    }

    private companion object {
        const val TOAST_WAIT_MS = 3_000L
    }
}
