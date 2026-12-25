package com.framex.app.gaming.catalog

import com.framex.app.privilege.PrivilegedOutcome
import com.framex.app.testing.GamingHarness
import com.framex.app.testing.GamingHarness.Companion.DISPLAY_MODE
import com.framex.app.testing.GamingHarness.Companion.MIN
import com.framex.app.testing.GamingHarness.Companion.PEAK
import com.framex.app.testing.GamingHarness.Companion.PHANTOM
import com.framex.app.testing.GamingHarness.Companion.TOUCH
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The executor and restorer writing to a device through a real shell. */
class GamingCommandIntegrationTest {

    @get:Rule
    val folder = TemporaryFolder()

    private var harness: GamingHarness? = null
    private val game = ResolveContext("com.game.a", uid = 10_123, refreshRateHz = 120)
    private val noGame = ResolveContext(null, refreshRateHz = 120)

    @After
    fun tearDown() {
        harness?.close()
    }

    private fun start(seed: Map<String, String> = mapOf(PEAK to "60.0", TOUCH to "1")): GamingHarness =
        GamingHarness(folder.root, seed).also {
            harness = it
            it.settings.setRefreshRateLock(true)
            it.settings.setTouchBoost(true)
        }

    @Test
    fun activationWritesTheDeviceAndRestorePutsTheOldValuesBack() = runBlocking {
        val h = start()

        val outcome = h.executor.activate(noGame)

        assertTrue(outcome.baselinesCaptured)
        assertTrue(outcome.allCommandsApplied)
        assertEquals("120", h.device.get(PEAK))
        assertEquals("2", h.device.get(TOUCH))
        assertNull("an unsupported key must not be created", h.device.get(MIN))
        assertEquals("60.0", h.settings.getGamingBaselines()["settings:system:peak_refresh_rate"])

        assertTrue(h.restorer.restore(noGame).allReverted)

        assertEquals("60.0", h.device.get(PEAK))
        assertEquals("1", h.device.get(TOUCH))
        assertTrue(h.settings.getGamingBaselines().isEmpty())
    }

    @Test
    fun everySwitchOnStillRestoresTheDeviceExactly() = runBlocking {
        val original = mapOf(
            PEAK to "60.0", MIN to "30.0", TOUCH to "1", PHANTOM to "true", DISPLAY_MODE to "3"
        )
        val h = start(original)
        h.settings.setRamCachePreTrimEnabled(true)
        h.settings.setDisableThermalThrottling(true)
        h.settings.setCpuPriorityLock(true)
        h.settings.setNetworkFirewall(true)
        h.settings.setDisablePhantomProcKiller(true)

        assertTrue(h.executor.activate(game).allCommandsApplied)
        assertTrue(h.restorer.restore(game).allReverted)

        assertEquals(original, h.device.snapshot())
        assertTrue(h.settings.getGamingBaselines().isEmpty())
        val calls = h.device.calls()
        assertTrue(calls.contains("cmd deviceidle whitelist -com.game.a"))
        assertTrue(calls.contains("cmd netpolicy remove restrict-background-whitelist 10123"))
        assertTrue(calls.contains("cmd deviceidle unforce"))
    }

    @Test
    fun aKeyThatDidNotExistIsDeletedAgain() = runBlocking {
        val h = start()
        val entry = GamingCommandCatalog.entries.first { it.id == "settings:system:min_refresh_rate" }

        assertTrue(h.restorer.capture(listOf(entry), noGame))
        h.device.put(MIN, "120")
        assertTrue(h.restorer.restore(noGame).allReverted)

        assertNull(h.device.get(MIN))
    }

    @Test
    fun oneFailedWriteIsReportedAndTheOthersStillApply() = runBlocking {
        val h = start()
        h.device.setReadOnly(TOUCH, true)

        val outcome = h.executor.activate(noGame)

        assertTrue(outcome.baselinesCaptured)
        assertFalse(outcome.allCommandsApplied)
        assertEquals(listOf("settings:system:touch_response_speed"), outcome.failedIds)
        assertEquals("120", h.device.get(PEAK))
    }

    @Test
    fun aFailedCaptureStopsBeforeAnythingIsWritten() = runBlocking {
        val h = start()
        h.backend.intercept = { if ("FXB|" in it) PrivilegedOutcome.Timeout(1L) else null }

        val outcome = h.executor.activate(noGame)

        assertFalse(outcome.baselinesCaptured)
        assertEquals("60.0", h.device.get(PEAK))
        assertEquals("1", h.device.get(TOUCH))
        assertTrue(h.settings.getGamingBaselines().isEmpty())
    }

    @Test
    fun aFailedRevertKeepsOnlyThatRecordForRetry() = runBlocking {
        val h = start()
        h.executor.activate(noGame)
        h.device.setReadOnly(TOUCH, true)

        val first = h.restorer.restore(noGame)

        assertTrue(first.ranAtAll)
        assertEquals(listOf("settings:system:touch_response_speed"), first.failedIds)
        assertEquals("60.0", h.device.get(PEAK))
        assertEquals(setOf("settings:system:touch_response_speed"), h.settings.getGamingBaselines().keys)

        h.device.setReadOnly(TOUCH, false)
        assertTrue(h.restorer.restore(noGame).allReverted)
        assertEquals("1", h.device.get(TOUCH))
    }

    @Test
    fun aRestoreThatCannotRunKeepsEveryRecord() = runBlocking {
        val h = start()
        h.executor.activate(noGame)
        val recorded = h.settings.getGamingBaselines()
        h.backend.intercept = { PrivilegedOutcome.BinderDisconnected }

        assertFalse(h.restorer.restore(noGame).ranAtAll)

        assertEquals(recorded, h.settings.getGamingBaselines())
    }

    @Test
    fun theThermalRecoveryFlagLastsUntilTheOverrideIsReset() = runBlocking {
        val h = start()
        h.settings.setDisableThermalThrottling(true)

        h.executor.activate(noGame)
        assertTrue(h.settings.needsThermalOverrideRecovery())
        assertTrue(h.device.calls().contains("cmd thermalservice override-status 0"))

        h.device.clearCalls()
        h.restorer.restore(noGame)
        assertFalse(h.settings.needsThermalOverrideRecovery())
        assertTrue(h.device.calls().contains("cmd thermalservice reset"))
    }
}
