package com.framex.app.ui.screens.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.framex.app.repository.SettingsRepository
import com.framex.app.update.AppUpdateInfo
import com.framex.app.update.DownloadState
import com.framex.app.update.UpdateCoordinator
import com.framex.app.update.UpdateInstallEffect
import com.framex.app.update.UpdateRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject

@HiltViewModel
class SplashViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val updateRepository: UpdateRepository,
    private val updateCoordinator: UpdateCoordinator
) : ViewModel() {

    private val _effectChannel = Channel<SplashUiEffect>(Channel.BUFFERED)
    val effect = _effectChannel.receiveAsFlow()

    private val _isCheckingUpdates = MutableStateFlow(false)
    private val _updateInfoState = MutableStateFlow<AppUpdateInfo?>(null)

    private val _isCheckFinished = MutableStateFlow(false)
    private var hasInitialized = false
    private var hasNavigated = false

    val uiState: StateFlow<SplashUiState> = combine(
        settingsRepository.isOnboardingCompleted,
        settingsRepository.autoUpdateCheckEnabled,
        updateRepository.downloadState,
        combine(_isCheckingUpdates, _updateInfoState, _isCheckFinished, ::Triple),
        updateCoordinator.state
    ) { completed, autoUpdate, downloadState, (isChecking, updateInfo, isCheckFinished), install ->
        SplashUiState(
            isOnboardingCompleted = completed,
            autoUpdateEnabled = autoUpdate,
            isCheckingUpdates = isChecking,
            isCheckFinished = isCheckFinished,
            updateInfoState = updateInfo,
            signatureErrorMessage = install.signatureError,
            downloadState = downloadState,
            pendingInstallApk = install.pendingApk,
            waitingForInstallPermission = install.waitingForPermission
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        SplashUiState()
    )

    init {
        viewModelScope.launch(Dispatchers.IO) {
            updateRepository.cleanupStaleUpdateApks()
        }
        observeInstallEffects()
        observeSignatureError()
    }

    /** A finished download is installed again directly; its state would not change to re-trigger. */
    private fun resumeOrDownloadUpdate() {
        val info = _updateInfoState.value ?: return
        val done = updateRepository.downloadState.value as? DownloadState.Completed
        if (done != null) {
            viewModelScope.launch { updateCoordinator.install(done.apkFile) }
        } else {
            updateRepository.requestDownloadOrResume(info)
        }
    }

    /** A rejected install replaces the update prompt, so the prompt must not stay underneath. */
    private fun observeSignatureError() {
        viewModelScope.launch {
            updateCoordinator.state.map { it.signatureError }.filterNotNull().collect {
                _updateInfoState.value = null
            }
        }
    }

    private fun observeInstallEffects() {
        viewModelScope.launch {
            updateCoordinator.effects.collect { effect ->
                _effectChannel.send(
                    when (effect) {
                        UpdateInstallEffect.OpenUnknownSources -> SplashUiEffect.OpenUnknownSourcesSettings
                        is UpdateInstallEffect.Failed -> SplashUiEffect.InstallFailed(effect.reason)
                    }
                )
            }
        }
    }

    fun openUnknownAppSourcesSettings() = updateCoordinator.openUnknownAppSourcesSettings()

    fun onEvent(event: SplashUiEvent) {
        when (event) {
            SplashUiEvent.StartInitialization -> startInitialization()
            SplashUiEvent.ProceedToNextScreen -> proceedToNextScreen()
            is SplashUiEvent.InstallDownloadedApk -> viewModelScope.launch { updateCoordinator.install(event.apkFile) }
            SplashUiEvent.ResumeOrDownloadUpdate -> resumeOrDownloadUpdate()
            SplashUiEvent.CancelOrResetDownload -> {
                updateRepository.resetDownloadState()
                updateCoordinator.reset()
            }
            SplashUiEvent.DismissUpdateDialog -> {
                _updateInfoState.value = null
                updateRepository.resetDownloadState()
                updateCoordinator.reset()
                proceedToNextScreen()
            }
            SplashUiEvent.HandleSignatureMismatchUninstall -> viewModelScope.launch {
                updateCoordinator.uninstallToFixSignature(_updateInfoState.value) {
                    _updateInfoState.value = null
                    proceedToNextScreen()
                }
            }
            SplashUiEvent.DismissSignatureError -> {
                updateCoordinator.dismissSignatureError()
                proceedToNextScreen()
            }
            SplashUiEvent.OnResumeCheckInstallPermission ->
                viewModelScope.launch { updateCoordinator.onScreenResumed() }
        }
    }

    private fun startInitialization() {
        if (hasInitialized) return
        hasInitialized = true

        viewModelScope.launch {
            val autoUpdate = settingsRepository.autoUpdateCheckEnabled.first()
            if (autoUpdate) {
                _isCheckingUpdates.value = true
                val checkJob = withTimeoutOrNull(UPDATE_CHECK_WAIT_MS) {
                    runCatching { updateRepository.checkForUpdates() }.getOrNull()
                }

                if (checkJob != null && checkJob.isSuccess) {
                    val info = checkJob.getOrNull()
                    if (info != null && info.isUpdateAvailable) {
                        _updateInfoState.value = info
                        _isCheckingUpdates.value = false
                        return@launch
                    }
                }
                _isCheckingUpdates.value = false
            }
            _isCheckFinished.value = true

            // Safety timeout ensures navigation even if UI animation callback stalls.
            delay(5000L)
            if (_updateInfoState.value == null && updateCoordinator.state.value.signatureError == null) {
                proceedToNextScreen()
            }
        }
    }

    private fun proceedToNextScreen() {
        if (hasNavigated) return
        hasNavigated = true

        viewModelScope.launch {
            // The flag defaults to false until the DataStore is read; wait so returning users skip onboarding.
            settingsRepository.awaitSettingsLoaded()
            val completed = settingsRepository.isOnboardingCompleted.first()
            if (completed) {
                _effectChannel.send(SplashUiEffect.NavigateToDashboard)
            } else {
                _effectChannel.send(SplashUiEffect.NavigateToOnboarding)
            }
        }
    }

    private companion object {
        /** A slow network must not hold the app behind the logo; About can check again. */
        const val UPDATE_CHECK_WAIT_MS = 1_500L
    }
}
