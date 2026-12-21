package com.framex.app.gaming

import com.framex.app.privilege.FakePrivilegeBackend
import com.framex.app.privilege.PrivilegeManager
import com.framex.app.privilege.PrivilegeMode
import com.framex.app.privilege.PrivilegedOutcome
import com.framex.app.privilege.SuspendOutcome
import com.framex.app.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GamingSuspendPipelineTest {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val settings = SettingsRepository.inMemory()
    private val shizuku = FakePrivilegeBackend(PrivilegeMode.SHIZUKU)
    private val root = FakePrivilegeBackend(PrivilegeMode.ROOT)
    private val manager = PrivilegeManager(settings, shizuku, root, scope).also { it.start() }

    @After
    fun tearDown() {
        scope.cancel()
    }

    private fun pipeline(scanner: SuspendedAppsScanner) = GamingSuspendPipeline(manager, scanner)

    @Test
    fun batchSucceedsAndAndroidAgrees_neverTouchesTheShellAgain() = runBlocking {
        shizuku.suspendHandler = { pkgs, _ -> SuspendOutcome(emptyList(), pkgs.size) }
        val before = shizuku.execCalls

        val remaining = pipeline(QueuedScanner(emptySet())).unsuspend(setOf("a.b", "c.d"))

        assertTrue(remaining.isEmpty())
        assertEquals(before, shizuku.execCalls)
    }

    @Test
    fun exitCodeZeroButStillSuspended_isReportedWithoutExtraShellCalls() = runBlocking {
        shizuku.suspendHandler = { pkgs, _ -> SuspendOutcome(emptyList(), pkgs.size) }
        val before = shizuku.execCalls

        val remaining = pipeline(QueuedScanner(setOf("a.b"))).unsuspend(setOf("a.b", "c.d"))

        assertEquals(setOf("a.b"), remaining)
        assertEquals(before, shizuku.execCalls)
    }

    @Test
    fun failedPackage_isRetriedOnceAndConfirmedByTheScan() = runBlocking {
        shizuku.suspendHandler = { _, _ -> SuspendOutcome(listOf("a.b"), 0) }
        val commands = mutableListOf<String>()
        shizuku.handler = { commands += it; PrivilegedOutcome.Success("") }

        val remaining = pipeline(QueuedScanner(emptySet())).unsuspend(setOf("a.b"))

        assertTrue(remaining.isEmpty())
        assertEquals(listOf("cmd package unsuspend --user 0 a.b"), commands)
    }

    @Test
    fun retryThatFails_keepsThePackageForTheNextAttempt() = runBlocking {
        shizuku.suspendHandler = { _, _ -> SuspendOutcome(listOf("a.b"), 0) }
        shizuku.handler = { PrivilegedOutcome.NonZeroExit(1, "") }

        val remaining = pipeline(QueuedScanner(setOf("a.b"))).unsuspend(setOf("a.b"))

        assertEquals(setOf("a.b"), remaining)
    }

    @Test
    fun unsafePackageName_neverReachesTheShell() = runBlocking {
        shizuku.suspendHandler = { _, _ -> null }
        val commands = mutableListOf<String>()
        shizuku.handler = { commands += it; PrivilegedOutcome.Success("") }

        val remaining = pipeline(QueuedScanner(emptySet())).unsuspend(setOf("a.b; reboot"))

        assertEquals(setOf("a.b; reboot"), remaining)
        assertTrue(commands.isEmpty())
    }

    @Test
    fun unreadablePackageList_fallsBackToShellResults() = runBlocking {
        shizuku.suspendHandler = { pkgs, _ -> SuspendOutcome(emptyList(), pkgs.size) }

        val remaining = pipeline(QueuedScanner(null)).unsuspend(setOf("a.b"))

        assertTrue(remaining.isEmpty())
    }
}
