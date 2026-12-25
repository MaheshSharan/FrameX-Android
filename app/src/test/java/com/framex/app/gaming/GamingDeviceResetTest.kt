package com.framex.app.gaming

import com.framex.app.privilege.FakePrivilegeBackend
import com.framex.app.privilege.PrivilegeManager
import com.framex.app.privilege.PrivilegeMode
import com.framex.app.privilege.PrivilegedOutcome
import com.framex.app.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

class GamingDeviceResetTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val settings = SettingsRepository.inMemory()
    private val shizuku = FakePrivilegeBackend(PrivilegeMode.SHIZUKU)
    private val manager = PrivilegeManager(settings, shizuku, FakePrivilegeBackend(PrivilegeMode.ROOT), scope)
        .also { it.start() }

    @After
    fun tearDown() {
        scope.cancel()
    }

    private fun reset() = GamingDeviceReset(manager, settings)

    @Test
    fun legacyCleanup_neverRunsWhenBaselinesAreRecorded() = runBlocking {
        settings.setGamingBaselines(mapOf("settings:system:peak_refresh_rate" to "120.0"))

        val ran = mutableListOf<String>()
        shizuku.handler = { ran += it; PrivilegedOutcome.Success("") }

        reset().performLegacyCleanupIfNeeded()

        assertEquals(emptyList<String>(), ran.filter { "settings delete" in it })
        assertEquals(false, settings.needsLegacySettingsCleanup())
    }
}
