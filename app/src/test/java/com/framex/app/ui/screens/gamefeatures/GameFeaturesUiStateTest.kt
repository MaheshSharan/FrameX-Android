package com.framex.app.ui.screens.gamefeatures

import com.framex.app.permissions.AppPermission
import com.framex.app.repository.SettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameFeaturesUiStateTest {

    @Test
    fun autoGameModeIsOffOnAFreshInstall() {
        val settings = SettingsRepository.inMemory()
        assertFalse(settings.autoGameModeEnabled.value)
    }

    @Test
    fun disabledAutoModeAsksNoPermission() {
        assertTrue(GameFeaturesUiState().missingPermissions.isEmpty())
    }

    @Test
    fun enabledAutoModeAsksForAccessibilityOnly() {
        val state = GameFeaturesUiState(autoGameModeEnabled = true)
        assertEquals(listOf(AppPermission.ACCESSIBILITY), state.missingPermissions)
    }

    @Test
    fun grantedAccessibilityIsNotAskedAgain() {
        val state = GameFeaturesUiState(autoGameModeEnabled = true, hasAccessibilityAccess = true)
        assertTrue(state.missingPermissions.isEmpty())
    }

    @Test
    fun enabledAutoModeWithNoGamesPromptsUser() {
        assertTrue(GameFeaturesUiState(autoGameModeEnabled = true).needsGames)
        assertFalse(GameFeaturesUiState(autoGameModeEnabled = true, hasGames = true).needsGames)
        assertFalse(GameFeaturesUiState(autoGameModeEnabled = false).needsGames)
    }
}
