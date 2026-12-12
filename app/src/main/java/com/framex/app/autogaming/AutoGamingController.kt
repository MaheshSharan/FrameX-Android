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
 * has been out of view for [AUTO_STOP_GRACE_MS]. It only ever stops a session it started itself,
 * so a session the user began by hand is never touched.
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
            state = AutoModeState()
        }
    }

    /** Decides, acts, and re-decides when a grace period is counting down. */
    private suspend fun evaluate(game: String?, sessionActive: Boolean) {
        while (true) {
            val step = decideAutoMode(state, AutoModeInput(game, sessionActive, System.currentTimeMillis()))
            state = step.state
            // A started or stopped session must finish; cancelling it half way would leave the
            // device in a mixed state.
            withContext(NonCancellable) { perform(step.action) }
            val wait = graceRemainingMs(state, System.currentTimeMillis()) ?: return
            delay(wait)
        }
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
        const val SETUP_WAIT_MS = 10_000L
    }
}
