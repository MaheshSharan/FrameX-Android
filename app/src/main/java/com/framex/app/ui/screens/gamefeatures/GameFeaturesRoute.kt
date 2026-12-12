package com.framex.app.ui.screens.gamefeatures

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.framex.app.ui.screens.gamefeatures.components.GameFeaturesCard
import com.framex.app.ui.screens.permissions.rememberPermissionGranter

/**
 * Stateful wrapper that hosts the card inside About. Turning on Automatic Gaming Mode when
 * Accessibility access is missing sends the user straight to Accessibility Settings.
 */
@Composable
fun GameFeaturesRoute(
    modifier: Modifier = Modifier,
    viewModel: GameFeaturesViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val requestPermission = rememberPermissionGranter(onRuntimeResult = {})

    GameFeaturesCard(
        state = state,
        onEvent = { event ->
            viewModel.onEvent(event)
            val turnedOn = event is GameFeaturesUiEvent.SetAutoGameMode && event.enabled
            if (turnedOn) state.after(event).missingPermissions.firstOrNull()?.let(requestPermission)
        },
        onGrant = requestPermission,
        modifier = modifier
    )
}
