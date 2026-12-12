package com.framex.app.ui.screens.gamefeatures

import androidx.compose.runtime.Immutable
import com.framex.app.permissions.AppPermission

/** Automatic Gaming Mode toggle and its required Accessibility grant / games list check. */
@Immutable
data class GameFeaturesUiState(
    val autoGameModeEnabled: Boolean = false,
    val hasAccessibilityAccess: Boolean = false,
    val hasGames: Boolean = false
) {
    /** Permissions the enabled feature is still missing. */
    val missingPermissions: List<AppPermission>
        get() = if (autoGameModeEnabled && !hasAccessibilityAccess) {
            listOf(AppPermission.ACCESSIBILITY)
        } else {
            emptyList()
        }

    /** True when automatic Gaming Mode is on but there is no game in the list to watch. */
    val needsGames: Boolean
        get() = autoGameModeEnabled && !hasGames
}

sealed interface GameFeaturesUiEvent {
    data class SetAutoGameMode(val enabled: Boolean) : GameFeaturesUiEvent
}

/** The state this event leads to, so the UI can tell which grant the user will need next. */
internal fun GameFeaturesUiState.after(event: GameFeaturesUiEvent): GameFeaturesUiState = when (event) {
    is GameFeaturesUiEvent.SetAutoGameMode -> copy(autoGameModeEnabled = event.enabled)
}
