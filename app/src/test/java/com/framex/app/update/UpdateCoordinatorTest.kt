package com.framex.app.update

import android.content.ContextWrapper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Installer that answers from a script instead of the system package installer. */
private class ScriptedInstaller(var canInstall: Boolean = true) : UpdateInstaller(ContextWrapper(null)) {
    val installed = mutableListOf<File>()
    var answer: InstallResult? = null

    override fun canInstallPackages(): Boolean = canInstall

    override suspend fun installApk(apkFile: File, onResult: (InstallResult) -> Unit) {
        installed += apkFile
        answer?.let(onResult)
    }
}

class UpdateCoordinatorTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val installer = ScriptedInstaller()

    @After
    fun tearDown() {
        scope.cancel()
    }

    private fun coordinator() =
        UpdateCoordinator(installer, UpdateRepository(folder.root, "1.6.1"), scope)

    private val apk get() = File(folder.root, "a.apk")

    @Test
    fun secondInstall_whileOneIsInFlight_isIgnored() = runBlocking {
        val coordinator = coordinator()
        coordinator.install(apk)
        coordinator.install(apk)
        assertEquals(1, installer.installed.size)
    }

    @Test
    fun missingPermission_waitsThenInstallsOnResume() = runBlocking {
        installer.canInstall = false
        installer.answer = InstallResult.PermissionRequired
        val coordinator = coordinator()
        coordinator.install(apk)
        assertTrue(coordinator.state.value.waitingForPermission)

        installer.answer = null
        coordinator.onScreenResumed()
        assertEquals(1, installer.installed.size)

        installer.canInstall = true
        coordinator.onScreenResumed()
        assertEquals(2, installer.installed.size)
        assertFalse(coordinator.state.value.waitingForPermission)
    }

    @Test
    fun failedInstall_clearsStateAndEmitsAnEffect() = runBlocking {
        installer.answer = InstallResult.Failed("no space")
        val coordinator = coordinator()
        val effects = mutableListOf<UpdateInstallEffect>()
        val job = scope.launch { coordinator.effects.toList(effects) }

        coordinator.install(apk)

        assertEquals(listOf<UpdateInstallEffect>(UpdateInstallEffect.Failed("no space")), effects)
        assertNull(coordinator.state.value.pendingApk)
        assertFalse(coordinator.state.value.installing)
        job.cancel()
    }

    @Test
    fun signatureMismatch_isKeptUntilDismissed() = runBlocking {
        installer.answer = InstallResult.SignatureMismatch("debug build")
        val coordinator = coordinator()
        coordinator.install(apk)
        assertEquals("debug build", coordinator.state.value.signatureError)

        coordinator.dismissSignatureError()
        assertNull(coordinator.state.value.signatureError)
    }

    @Test
    fun abortedInstall_allowsANewAttempt() = runBlocking {
        installer.answer = InstallResult.Aborted
        val coordinator = coordinator()
        coordinator.install(apk)
        coordinator.install(apk)
        assertEquals(2, installer.installed.size)
    }
}
