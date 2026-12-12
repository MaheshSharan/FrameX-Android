package com.framex.app.autogaming

import com.framex.app.gaming.GamingModeEngine
import com.framex.app.gaming.GamingModeState
import com.framex.app.gaming.GamingServiceController
import com.framex.app.overlay.GamingActivationBannerOverlay
import com.framex.app.repository.SettingsRepository
import com.framex.app.utils.FrameXLog
import javax.inject.Inject
import javax.inject.Singleton

private const val DEACTIVATION_MARKER = "Deactivation"

/**
 * True when the engine reports that undoing a session failed part-way. The session is still on
 * then, so the right retry is to turn it off again, not to turn it on.
 */
fun GamingModeState.isDeactivationError(): Boolean =
    this is GamingModeState.Error && message.contains(DEACTIVATION_MARKER, ignoreCase = true)

/**
 * Coordinates starting and stopping Gaming Mode across the engine and foreground service.
 */
@Singleton
class GamingModeSwitch @Inject constructor(
    private val engine: GamingModeEngine,
    private val serviceController: GamingServiceController,
    private val settingsRepository: SettingsRepository,
    private val activationBanner: GamingActivationBannerOverlay
) {
    /** True once the session is active. The service start is best effort; see [startService]. */
    suspend fun activate(): Boolean {
        engine.enableGamingMode(settingsRepository.gamingModeWhitelist.value)
        val active = engine.state.value == GamingModeState.Active
        if (active) {
            startService()
            activationBanner.show()
        }
        return active
    }

    /** The service is stopped even when restoration failed, so its notification never lingers. */
    suspend fun deactivate() {
        engine.disableGamingMode()
        serviceController.stopGamingService()
    }

    /**
     * Android 12+ refuses a foreground-service start from the background when not exempt.
     * The session is already applied by then, so a refusal is logged and not fatal.
     */
    private fun startService() {
        try {
            serviceController.startGamingService()
        } catch (e: IllegalStateException) {
            FrameXLog.w("Gaming Mode service start was refused by the system", e)
        }
    }
}
