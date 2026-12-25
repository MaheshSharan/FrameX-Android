package com.framex.app.repository.migration

import com.framex.app.repository.FrameXPreferenceStore
import com.framex.app.testing.RealDataStore
import com.framex.app.testing.TestContext
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** An upgrade from the old preference files into a real DataStore file. */
class LegacySettingsMigrationIntegrationTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun oldPreferencesReachTheNewFileAndSurviveARestart() = runBlocking {
        val files = mutableMapOf<String, Map<String, Any>>(
            "framex_settings" to mapOf(
                "gaming_mode_active" to true,
                "gaming_affected_pkgs" to setOf("a.b"),
                "overlay_opacity" to 0.5f
            ),
            "framex_prefs" to mapOf("exec_touch_boost" to true)
        )
        val context = TestContext(folder.root, files)
        val file = File(folder.root, "test.preferences_pb")

        val first = RealDataStore(file, listOf(LegacySettingsMigration(context)))
        FrameXPreferenceStore(first.dataStore).awaitLoaded()
        first.close()

        val second = RealDataStore(file, listOf(LegacySettingsMigration(context)))
        val store = FrameXPreferenceStore(second.dataStore)
        store.awaitLoaded()
        assertTrue(store.getBoolean("is_gaming_mode_active", false))
        assertEquals(setOf("a.b"), store.getStringSet("gaming_affected_packages", emptySet()))
        assertEquals(0.5f, store.getFloat("overlay_opacity", 0f))
        assertTrue(store.getBoolean("exec_touch_boost", false))
        assertFalse("the mirror file is removed", context.hasPreferenceFile("framex_prefs"))
        second.close()
    }
}
