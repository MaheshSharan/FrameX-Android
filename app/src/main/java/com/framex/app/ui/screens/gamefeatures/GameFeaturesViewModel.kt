package com.framex.app.ui.screens.gamefeatures

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.framex.app.permissions.AppPermission
import com.framex.app.permissions.PermissionsManager
import com.framex.app.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class GameFeaturesViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val permissionsManager: PermissionsManager
) : ViewModel() {

    val uiState: StateFlow<GameFeaturesUiState> = combine(
        settingsRepository.autoGameModeEnabled,
        permissionsManager.status,
        settingsRepository.launcherGames
    ) { autoEnabled, permissions, games ->
        GameFeaturesUiState(
            autoGameModeEnabled = autoEnabled,
            hasAccessibilityAccess = permissions[AppPermission.ACCESSIBILITY] == true,
            hasGames = games.isNotEmpty()
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), GameFeaturesUiState())

    fun onEvent(event: GameFeaturesUiEvent) {
        when (event) {
            is GameFeaturesUiEvent.SetAutoGameMode -> settingsRepository.setAutoGameModeEnabled(event.enabled)
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
