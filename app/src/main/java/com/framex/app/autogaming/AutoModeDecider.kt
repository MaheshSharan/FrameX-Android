package com.framex.app.autogaming

/** What the automatic mode should do next; it never does anything by itself. */
sealed interface AutoAction {
    data object None : AutoAction
    data class Start(val packageName: String) : AutoAction

    /** Point the running session's per-game tuning at a different game. */
    data class Retarget(val packageName: String) : AutoAction
    data object Stop : AutoAction
}

/**
 * What the automatic mode remembers between decisions.
 *
 * [ownedGame] is the game whose launch started the running session; only such a session is ever
 * stopped automatically. [suppressedGame] is a game the user already ended the session for, so it
 * is not started again until that game has left the screen. [leftAtMs] is when the owned game
 * went out of view, which starts the grace period.
 */
data class AutoModeState(
    val ownedGame: String? = null,
    val suppressedGame: String? = null,
    val leftAtMs: Long? = null
)

data class AutoModeInput(
    val foregroundGame: String?,
    val sessionActive: Boolean,
    val nowMs: Long
)

/** The decision plus the state to carry into the next one. */
data class AutoModeStep(val state: AutoModeState, val action: AutoAction)

/** Time to wait before an owned session is stopped after its game goes out of view. */
const val AUTO_STOP_GRACE_MS = 10_000L

/** Longest wait between two checks while the game is still on top after a stop was due. */
private const val MAX_VETO_BACKOFF_MS = 60_000L

/**
 * Delay before the next stop check after [vetoes] consecutive vetoes (1 for the first). It
 * doubles from the grace period so a long session does not query the system every 10 s.
 */
fun vetoBackoffMs(vetoes: Int, graceMs: Long = AUTO_STOP_GRACE_MS): Long =
    (graceMs shl (vetoes - 1).coerceIn(0, MAX_BACKOFF_DOUBLINGS)).coerceAtMost(MAX_VETO_BACKOFF_MS)

private const val MAX_BACKOFF_DOUBLINGS = 3

/**
 * Pure decision logic for starting and stopping Gaming Mode around games. Keeping it free of
 * Android and coroutines makes every rule here unit-testable.
 */
fun decideAutoMode(
    state: AutoModeState,
    input: AutoModeInput,
    graceMs: Long = AUTO_STOP_GRACE_MS
): AutoModeStep {
    var current = state

    // The session ended while a game was owned: the user (or the system) stopped it, so do not
    // fight that by starting it again for the same game.
    if (current.ownedGame != null && !input.sessionActive) {
        current = current.copy(suppressedGame = current.ownedGame, ownedGame = null, leftAtMs = null)
    }
    // A game that has gone out of view may start a session again the next time it opens.
    if (current.suppressedGame != null && input.foregroundGame != current.suppressedGame) {
        current = current.copy(suppressedGame = null)
    }

    val game = input.foregroundGame
    return if (game != null) onGameInFront(current, game, input) else onNoGameInFront(current, input, graceMs)
}

private fun onGameInFront(state: AutoModeState, game: String, input: AutoModeInput): AutoModeStep {
    val inView = state.copy(leftAtMs = null)
    return when {
        !input.sessionActive && state.suppressedGame != game ->
            AutoModeStep(inView.copy(ownedGame = game), AutoAction.Start(game))
        input.sessionActive && state.ownedGame != null && state.ownedGame != game ->
            AutoModeStep(inView.copy(ownedGame = game), AutoAction.Retarget(game))
        else -> AutoModeStep(inView, AutoAction.None)
    }
}

private fun onNoGameInFront(state: AutoModeState, input: AutoModeInput, graceMs: Long): AutoModeStep {
    if (state.ownedGame == null || !input.sessionActive) {
        return AutoModeStep(state.copy(leftAtMs = null), AutoAction.None)
    }
    val leftAt = state.leftAtMs ?: input.nowMs
    return if (input.nowMs - leftAt >= graceMs) {
        AutoModeStep(state.copy(ownedGame = null, leftAtMs = null), AutoAction.Stop)
    } else {
        AutoModeStep(state.copy(leftAtMs = leftAt), AutoAction.None)
    }
}

/** Milliseconds until the grace period ends, or null when nothing is waiting on it. */
fun graceRemainingMs(state: AutoModeState, nowMs: Long, graceMs: Long = AUTO_STOP_GRACE_MS): Long? =
    state.leftAtMs?.let { (graceMs - (nowMs - it)).coerceAtLeast(0L) }
