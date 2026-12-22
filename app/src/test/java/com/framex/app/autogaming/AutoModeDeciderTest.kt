package com.framex.app.autogaming

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AutoModeDeciderTest {

    private fun decide(
        state: AutoModeState,
        game: String?,
        active: Boolean,
        now: Long = 0L
    ) = decideAutoMode(state, AutoModeInput(game, active, now))

    @Test
    fun gameOpeningWithNoSessionStartsOne() {
        val step = decide(AutoModeState(), "game.a", active = false)
        assertEquals(AutoAction.Start("game.a"), step.action)
        assertEquals("game.a", step.state.ownedGame)
    }

    @Test
    fun nothingIsStartedWhileNoGameIsInFront() {
        val step = decide(AutoModeState(), null, active = false)
        assertEquals(AutoAction.None, step.action)
    }

    @Test
    fun aSessionTheUserStartedIsNeverStopped() {
        // No owned game: the session was started by hand.
        var state = AutoModeState()
        val first = decide(state, "game.a", active = true, now = 0)
        state = first.state
        assertEquals(AutoAction.None, first.action)
        val left = decide(state, null, active = true, now = 1_000)
        val later = decide(left.state, null, active = true, now = 60_000)
        assertEquals(AutoAction.None, later.action)
    }

    @Test
    fun ownedSessionStopsOnlyAfterTheGracePeriod() {
        val owned = AutoModeState(ownedGame = "game.a")
        val left = decide(owned, null, active = true, now = 1_000)
        assertEquals(AutoAction.None, left.action)
        assertEquals(1_000L, left.state.leftAtMs)

        val stillWaiting = decide(left.state, null, active = true, now = 1_000 + AUTO_STOP_GRACE_MS - 1)
        assertEquals(AutoAction.None, stillWaiting.action)

        val done = decide(stillWaiting.state, null, active = true, now = 1_000 + AUTO_STOP_GRACE_MS)
        assertEquals(AutoAction.Stop, done.action)
        assertNull(done.state.ownedGame)
    }

    @Test
    fun comingBackWithinTheGraceKeepsTheSession() {
        val owned = AutoModeState(ownedGame = "game.a")
        val left = decide(owned, null, active = true, now = 1_000)
        val back = decide(left.state, "game.a", active = true, now = 5_000)
        assertEquals(AutoAction.None, back.action)
        assertNull(back.state.leftAtMs)
        assertEquals("game.a", back.state.ownedGame)
    }

    @Test
    fun switchingGamesRetargetsTheOwnedSession() {
        val owned = AutoModeState(ownedGame = "game.a")
        val step = decide(owned, "game.b", active = true)
        assertEquals(AutoAction.Retarget("game.b"), step.action)
        assertEquals("game.b", step.state.ownedGame)
    }

    @Test
    fun endingTheSessionByHandSuppressesARestartForThatGame() {
        val owned = AutoModeState(ownedGame = "game.a")
        // Same game still in front, but the session is gone.
        val step = decide(owned, "game.a", active = false)
        assertEquals(AutoAction.None, step.action)
        assertEquals("game.a", step.state.suppressedGame)
        assertNull(step.state.ownedGame)
    }

    @Test
    fun suppressionEndsOnceTheGameLeavesTheScreen() {
        val suppressed = AutoModeState(suppressedGame = "game.a")
        val away = decide(suppressed, null, active = false)
        assertNull(away.state.suppressedGame)
        val reopened = decide(away.state, "game.a", active = false)
        assertEquals(AutoAction.Start("game.a"), reopened.action)
    }

    @Test
    fun graceRemainingCountsDown() {
        val state = AutoModeState(ownedGame = "game.a", leftAtMs = 1_000)
        assertEquals(AUTO_STOP_GRACE_MS - 4_000, graceRemainingMs(state, 5_000))
        assertNull(graceRemainingMs(AutoModeState(ownedGame = "game.a"), 5_000))
    }

    @Test
    fun `veto backoff doubles from the grace period and is capped`() {
        assertEquals(10_000L, vetoBackoffMs(1))
        assertEquals(20_000L, vetoBackoffMs(2))
        assertEquals(40_000L, vetoBackoffMs(3))
        assertEquals(60_000L, vetoBackoffMs(4))
        assertEquals(60_000L, vetoBackoffMs(99))
    }
}
