package com.framex.app.update

import com.framex.app.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** What the install step needs the screen to show. */
data class UpdateInstallState(
    val pendingApk: File? = null,
    val installing: Boolean = false,
    val waitingForPermission: Boolean = false,
    val signatureError: String? = null
)

/** One-shot things a screen must do after an install attempt. */
sealed interface UpdateInstallEffect {
    /** The system has no "install unknown apps" grant yet; open its settings page. */
    data object OpenUnknownSources : UpdateInstallEffect

    /** The install did not finish; [reason] is the system's own text. */
    data class Failed(val reason: String) : UpdateInstallEffect
}

/**
 * Runs the install of a downloaded update for every screen that offers one. The system reports
 * most install outcomes later through [UpdateInstallerBus], so the result is handled here once,
 * whichever screen started it. The scope lives as long as the process, because the installer can
 * report back after the screen that asked is gone; it owns no work beyond that bus collection.
 */
@Singleton
class UpdateCoordinator internal constructor(
    private val installer: UpdateInstaller,
    private val repository: UpdateRepository,
    scope: CoroutineScope
) {
    @Inject
    constructor(installer: UpdateInstaller, repository: UpdateRepository) :
        this(installer, repository, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate))

    private val _state = MutableStateFlow(UpdateInstallState())
    val state: StateFlow<UpdateInstallState> = _state.asStateFlow()

    private val _effects = MutableSharedFlow<UpdateInstallEffect>(extraBufferCapacity = EFFECT_BUFFER)
    val effects: SharedFlow<UpdateInstallEffect> = _effects.asSharedFlow()

    init {
        scope.launch { UpdateInstallerBus.installEvents.collect(::onResult) }
    }

    fun openUnknownAppSourcesSettings() = installer.openUnknownAppSourcesSettings()

    /** Starts the install; ignored while one is already in flight for the same download. */
    suspend fun install(apk: File) {
        val started = _state.updateAndGetStarted(apk)
        if (!started) return
        installer.installApk(apk, ::onResult)
    }

    /** Continues an install that was waiting for the unknown-apps grant once it is given. */
    suspend fun onScreenResumed() {
        val current = _state.value
        val apk = current.pendingApk ?: return
        if (current.waitingForPermission && installer.canInstallPackages()) {
            _state.update { it.copy(waitingForPermission = false) }
            install(apk)
        }
    }

    fun dismissSignatureError() = _state.update { it.copy(signatureError = null) }

    /** Forgets a pending install, for example when the person cancels or dismisses the update. */
    fun reset() {
        _state.value = UpdateInstallState()
    }

    /** Saves the downloaded APK to Downloads and opens the uninstall screen for a debug build. */
    suspend fun uninstallToFixSignature(update: AppUpdateInfo?, onAppClosing: () -> Unit) {
        val version = update?.versionName ?: BuildConfig.VERSION_NAME
        val apk = withContext(Dispatchers.IO) { repository.getCachedApkIfValid(version, update?.sha256) }
        installer.handleSignatureMismatch(apk, version) {
            dismissSignatureError()
            onAppClosing()
        }
    }

    private fun MutableStateFlow<UpdateInstallState>.updateAndGetStarted(apk: File): Boolean {
        while (true) {
            val current = value
            if (current.installing) return false
            if (compareAndSet(current, current.copy(pendingApk = apk, installing = true))) return true
        }
    }

    private fun onResult(result: InstallResult) {
        when (result) {
            InstallResult.Success, InstallResult.Aborted -> reset()
            InstallResult.PermissionRequired -> {
                _state.update { it.copy(installing = false, waitingForPermission = true) }
                _effects.tryEmit(UpdateInstallEffect.OpenUnknownSources)
            }
            is InstallResult.SignatureMismatch ->
                _state.update { it.copy(installing = false, signatureError = result.errorMessage) }
            is InstallResult.Failed -> {
                reset()
                _effects.tryEmit(UpdateInstallEffect.Failed(result.reason))
            }
        }
    }

    private companion object {
        const val EFFECT_BUFFER = 4
    }
}
