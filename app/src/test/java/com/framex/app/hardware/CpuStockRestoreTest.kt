package com.framex.app.hardware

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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CpuStockRestoreTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val commands = mutableListOf<String>()

    @After
    fun tearDown() {
        scope.cancel()
    }

    private fun controller(rejectGovernor: Boolean = false): CpuTuningController {
        val shizuku = FakePrivilegeBackend(PrivilegeMode.SHIZUKU)
        shizuku.handler = { command ->
            commands += command
            when {
                command.startsWith("cat ") -> PrivilegedOutcome.Success("3000000")
                rejectGovernor && "scaling_governor" in command -> PrivilegedOutcome.NonZeroExit(1, "")
                command.startsWith("echo '") ->
                    PrivilegedOutcome.Success(command.substringAfter("echo '").substringBefore("'"))
                else -> PrivilegedOutcome.Success("")
            }
        }
        val root = FakePrivilegeBackend(PrivilegeMode.ROOT)
        val manager = PrivilegeManager(SettingsRepository.inMemory(), shizuku, root, scope)
            .also { it.start() }
        return CpuTuningController(manager)
    }

    @Test
    fun theSavedGovernorIsWrittenBackWithTheFrequencyCap() = runBlocking {
        assertTrue(controller().restoreStock(0, "schedutil"))

        assertTrue(commands.any { it.startsWith("echo 'schedutil'") })
        assertTrue(commands.any { it.startsWith("echo '3000000'") })
    }

    @Test
    fun aGovernorThatDoesNotTakeFailsTheRestoreSoItsRecordIsKept() = runBlocking {
        assertFalse(controller(rejectGovernor = true).restoreStock(0, "schedutil"))
    }
}
