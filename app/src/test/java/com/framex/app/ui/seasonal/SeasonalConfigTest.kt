package com.framex.app.ui.seasonal

import com.framex.app.repository.SettingsRepository
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SeasonalConfigTest {

    @Test
    fun activeThroughoutDecemberAndThroughJanSecond() {
        assertTrue(SeasonalConfig.isChristmasSeason(LocalDate.of(2026, 12, 1)))
        assertTrue(SeasonalConfig.isChristmasSeason(LocalDate.of(2026, 12, 25)))
        assertTrue(SeasonalConfig.isChristmasSeason(LocalDate.of(2027, 1, 2)))
    }

    @Test
    fun inactiveBeforeDecemberAndFromJanThird() {
        assertFalse(SeasonalConfig.isChristmasSeason(LocalDate.of(2026, 11, 30)))
        assertFalse(SeasonalConfig.isChristmasSeason(LocalDate.of(2027, 1, 3)))
        assertFalse(SeasonalConfig.isChristmasSeason(LocalDate.of(2026, 7, 4)))
    }

    @Test
    fun seasonalEffectsDefaultEnabledAndCanBeToggledOff() {
        val settings = SettingsRepository.inMemory()
        assertTrue(settings.seasonalEffectsEnabled.value)
        settings.setSeasonalEffectsEnabled(false)
        assertFalse(settings.seasonalEffectsEnabled.value)
    }
}
