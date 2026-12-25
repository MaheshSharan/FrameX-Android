package com.framex.app.repository

import com.framex.app.privilege.PrivilegeMode
import com.framex.app.testing.RealDataStore
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** What is written must still be there when a new process reads the same file. */
class PreferencePersistenceIntegrationTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val file: File get() = File(folder.root, "test.preferences_pb")

    @Before
    fun setUp() = RealDataStore.assumeRewritable()

    private fun settingsOver(store: FrameXPreferenceStore) = SettingsRepository(
        OverlaySettingsRepository(store),
        GamingSettingsRepository(store),
        ExecutionCenterSettingsRepository(store),
        AppPreferencesRepository(store)
    )

    private suspend fun <T> process(block: suspend (FrameXPreferenceStore) -> T): T {
        val real = RealDataStore(file)
        try {
            val store = FrameXPreferenceStore(real.dataStore)
            store.awaitLoaded()
            return block(store)
        } finally {
            real.close()
        }
    }

    @Test
    fun theRecoveryRecordSurvivesARestart() = runBlocking {
        val baselines = mapOf("settings:system:peak_refresh_rate" to "60.0")
        process { store ->
            val settings = settingsOver(store)
            settings.setGamingModeActive(true)
            settings.setGamingAppliedVia(PrivilegeMode.ROOT)
            settings.setGamingBaselines(baselines)
            settings.setGamingAffectedPackages(setOf("a.b", "c.d"))
            settings.setGamingActiveGame("com.game", 10_123)
            assertTrue(settings.flushRecoveryWrites())
        }

        process { store ->
            val settings = settingsOver(store)
            assertTrue(settings.isGamingModeActive())
            assertEquals(PrivilegeMode.ROOT, settings.getGamingAppliedVia())
            assertEquals(baselines, settings.getGamingBaselines())
            assertEquals(setOf("a.b", "c.d"), settings.getGamingAffectedPackages())
            assertEquals("com.game", settings.getGamingActiveGamePackage())
            assertEquals(10_123, settings.getGamingActiveGameUid())
        }
    }

    @Test
    fun tuningBaselinesSurviveARestartAndKeepTheFirstValue() = runBlocking {
        process { store ->
            val tuning = TuningBaselineRepository(store)
            assertTrue(tuning.captureCpuIfAbsent(0, 2_000_000L, "schedutil"))
            assertTrue(tuning.captureCpuIfAbsent(0, 1_000L, "powersave"))
        }

        process { store ->
            val tuning = TuningBaselineRepository(store)
            assertEquals(TuningBaselineRepository.Baseline(2_000_000L, "schedutil"), tuning.cpuBaseline(0))
            tuning.clearCpu(0)
            assertTrue(store.flush())
        }

        process { store -> assertNull(TuningBaselineRepository(store).cpuBaseline(0)) }
    }
}
