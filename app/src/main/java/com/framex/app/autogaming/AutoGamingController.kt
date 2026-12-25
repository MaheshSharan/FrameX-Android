package com.framex.app.autogaming

import com.framex.app.gaming.GamingModeEngine
import com.framex.app.gaming.GamingModeState
import com.framex.app.gaming.LogStatus
import com.framex.app.gaming.SystemAuditLogRepository
import com.framex.app.privilege.PrivilegeManager
import com.framex.app.repository.SettingsRepository
import com.framex.app.utils.FrameXLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Turns Gaming Mode on when one of the user's games comes to the front and off again after it
 * has been out of view for [AUTO_STOP_GRACE_MS] and the system confirms it is no longer the
 * resumed activity. It only ever stops a session it started itself, so a session the user
 * began by hand is never touched.
 */
@Singleton
class AutoGamingController @Inject constructor(
    private val engine: GamingModeEngine,
    private val gamingModeSwitch: GamingModeSwitch,
    private val privilegeManager: PrivilegeManager,
    private val settingsRepository: SettingsRepository,
    private val auditLog: SystemAuditLogRepository
) {
    @Volatile
    private var state = AutoModeState()

    /** True while a session that this controller started is running. */
    val ownsSession: Boolean get() = state.ownedGame != null && GamingModeEngine.isActive.value

    /**
     * Runs while automatic Gaming Mode is on and stops evaluating the moment it is turned off.
     * A running session is left as-is so it becomes a manual session the user controls.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    suspend fun run(foregroundGame: StateFlow<String?>) {
        settingsRepository.autoGameModeEnabled.collectLatest { enabled ->
            if (enabled) watchGames(foregroundGame) else state = AutoModeState()
        }
    }

    private suspend fun watchGames(foregroundGame: StateFlow<String?>) {
        try {
            combine(foregroundGame, engine.state) { game, engineState -> game to engineState }
                .collectLatest { (game, engineState) ->
                    // Enabling and disabling are in progress; the next state change re-evaluates.
                    if (engineState is GamingModeState.Enabling || engineState is GamingModeState.Disabling) {
                        return@collectLatest
                    }
                    evaluate(game, engineState is GamingModeState.Active)
                }
        } finally {
            // Android can rebind the accessibility service at any time. A session this
            // controller started must still be its own afterwards, or it would never be
            // stopped; only the memory about a session that already ended is dropped.
            val owned = state.ownedGame
            state = if (owned != null && GamingModeEngine.isActive.value) AutoModeState(ownedGame = owned) else AutoModeState()
        }
    }

    /** Decides, acts, and re-decides when a grace period is counting down. */
    private suspend fun evaluate(game: String?, sessionActive: Boolean) {
        var vetoes = 0
        while (true) {
            val owned = state.ownedGame
            val step = decideAutoMode(state, AutoModeInput(game, sessionActive, System.currentTimeMillis()))
            FrameXLog.d("decide game=$game active=$sessionActive state=$state -> ${step.action}", tag = TAG)
            // Window events can come from overlays, so a Stop needs the system to agree first.
            val veto = step.action == AutoAction.Stop && owned != null && isStillInFront(owned)
            vetoes = if (veto) vetoes + 1 else 0
            // Assigned after the check so a cancellation during it leaves the previous state intact.
            state = if (veto) {
                FrameXLog.i("Auto stop vetoed: $owned is still the resumed activity", tag = TAG)
                step.state.copy(ownedGame = owned, leftAtMs = System.currentTimeMillis())
            } else {
                step.state
            }
            // A started or stopped session must finish; cancelling it half way would leave the
            // device in a mixed state.
            withContext(NonCancellable) { perform(if (veto) AutoAction.None else step.action) }
            val wait = if (veto) {
                vetoBackoffMs(vetoes)
            } else {
                graceRemainingMs(state, System.currentTimeMillis()) ?: return
            }
            delay(wait)
        }
    }

    /**
     * Asks the system who is on top. Any failure answers false, so a session that cannot be
     * checked is stopped as before and never kept alive forever.
     */
    private suspend fun isStillInFront(game: String): Boolean {
        val output = privilegeManager.execText(TopActivityParser.COMMAND, TOP_CHECK_TIMEOUT_MS)
        return game in TopActivityParser.parseAll(output)
    }

    private suspend fun perform(action: AutoAction) {
        when (action) {
            AutoAction.None -> Unit
            is AutoAction.Start -> start(action.packageName)
            is AutoAction.Retarget -> retarget(action.packageName)
            AutoAction.Stop -> stop()
        }
    }

    private suspend fun start(game: String) {
        // Activation and the one-time recovery of an interrupted session both mutate the same
        // settings, so activation waits for recovery to finish first.
        withTimeoutOrNull(SETUP_WAIT_MS) { engine.awaitRecoverySettled() }
        if (!privilegeManager.awaitReady(SETUP_WAIT_MS)) {
            giveUp(game, "Privileged access is not ready")
            return
        }
        log("AUTO: Game opened", "$game is in front, activating Gaming Mode", LogStatus.INFO)
        val active = try {
            gamingModeSwitch.activate()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FrameXLog.e("Automatic activation failed", e)
            false
        }
        if (active) {
            // Per-game commands and session history both need to know which game this is.
            engine.promoteGamePid(game)
            log("AUTO: Gaming Mode on", "Started for $game", LogStatus.SUCCESS)
        } else {
            giveUp(game, "Activation did not complete")
        }
    }

    private suspend fun retarget(game: String) {
        log("AUTO: Game changed", "Retargeting the session to $game", LogStatus.INFO)
        engine.promoteGamePid(game)
    }

    private suspend fun stop() {
        log("AUTO: Game closed", "Out of view for ${AUTO_STOP_GRACE_MS / 1000}s, deactivating", LogStatus.INFO)
        try {
            gamingModeSwitch.deactivate()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FrameXLog.e("Automatic deactivation failed", e)
            log("AUTO: Deactivation failed", e.message ?: "Unknown error", LogStatus.FAILED)
        }
    }

    /** Stops retrying for [game] until it has left the screen, so a failure cannot loop. */
    private fun giveUp(game: String, reason: String) {
        state = state.copy(ownedGame = null, suppressedGame = game)
        log("AUTO: Not started", "$game: $reason", LogStatus.FAILED)
    }

    /**
     * Swipe from Recents: the engine restores everything, and that session must not be
     * restarted for the game that is still open.
     */
    suspend fun onTaskRemoved() {
        if (ownsSession) engine.emergencyTeardownOnSwipeKill()
    }

    private fun log(action: String, details: String, status: LogStatus) =
        auditLog.addLog(action, details, status)

    private companion object {
        const val TAG = "AutoGaming"
        const val SETUP_WAIT_MS = 10_000L
        const val TOP_CHECK_TIMEOUT_MS = 4_000L
    }
}
