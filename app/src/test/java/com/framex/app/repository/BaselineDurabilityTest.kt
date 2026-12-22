package com.framex.app.repository

import com.framex.app.gaming.catalog.SettingsBaselineStore
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BaselineDurabilityTest {

    private fun settingsOver(store: FrameXPreferenceStore) = SettingsRepository(
        OverlaySettingsRepository(store),
        GamingSettingsRepository(store),
        ExecutionCenterSettingsRepository(store),
        AppPreferencesRepository(store)
    )

    @Test
    fun failedBaselineSave_isNotLeftBehindAsCaptured() = runBlocking {
        val dataStore = FlakyDataStore()
        val store = FrameXPreferenceStore(dataStore).also { it.awaitLoaded() }
        val baselines = SettingsBaselineStore(settingsOver(store))

        assertFalse(baselines.save(mapOf("settings:system:peak_refresh_rate" to "120")))
        assertEquals(emptySet<String>(), baselines.capturedIds())

        dataStore.failing = false
        assertTrue(baselines.save(mapOf("settings:system:peak_refresh_rate" to "120")))
        assertEquals(setOf("settings:system:peak_refresh_rate"), baselines.capturedIds())
    }

    @Test
    fun failedTuningBaseline_isNotLeftBehindAsCaptured() = runBlocking {
        val dataStore = FlakyDataStore()
        val store = FrameXPreferenceStore(dataStore).also { it.awaitLoaded() }
        val tuning = TuningBaselineRepository(store)

        assertFalse(tuning.captureCpuIfAbsent(0, 2_000_000L, "schedutil"))
        assertEquals(null, tuning.cpuBaseline(0))

        dataStore.failing = false
        assertTrue(tuning.captureCpuIfAbsent(0, 2_000_000L, "schedutil"))
        assertEquals(2_000_000L, tuning.cpuBaseline(0)?.maxFreqKHz)
    }
}
