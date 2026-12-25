package com.framex.app.gaming

/** Where a Gaming Mode session is, as the UI needs to know it. */
sealed class GamingModeState {
    data object Idle : GamingModeState()
    data class Enabling(
        val progress: Float = 0f,
        val statusText: String = "Activating Gaming Mode…"
    ) : GamingModeState()
    data object Active : GamingModeState()
    data object Disabling : GamingModeState()
    /** [whileDeactivating] tells the UI to offer a retry; it must never read [message]. */
    data class Error(val message: String, val whileDeactivating: Boolean = false) : GamingModeState()
}
