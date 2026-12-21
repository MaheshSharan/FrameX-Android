package com.framex.app.privilege

import com.framex.app.privilege.root.RootBackend
import com.framex.app.repository.SettingsRepository
import com.framex.app.utils.FrameXLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Result of asking to change the privilege mode. [ROOT_DENIED] is only returned by
 * [PrivilegeManager.selectMode], when Root was chosen but no root access was granted.
 */
enum class SwitchResult { SWITCHED, BLOCKED_GAMING_ACTIVE, BLOCKED_RECOVERY_PENDING, ROOT_DENIED }

/**
 * The only entry point for privileged work. The selected mode is authoritative: a command
 * goes to that backend or fails, it is never retried through the other one.
 */
@Singleton
@OptIn(ExperimentalCoroutinesApi::class)
class PrivilegeManager internal constructor(
    private val settings: SettingsRepository,
    private val shizuku: PrivilegeBackend,
    private val root: PrivilegeBackend,
    private val scope: CoroutineScope
) {
    @Inject
    constructor(
        settings: SettingsRepository,
        shizuku: ShizukuBackend,
        root: RootBackend
    ) : this(settings, shizuku, root, CoroutineScope(SupervisorJob() + Dispatchers.Default))

    private val switchLock = Mutex()

    private val _currentMode = MutableStateFlow(PrivilegeMode.SHIZUKU)
    val currentMode: StateFlow<PrivilegeMode> = _currentMode.asStateFlow()

    private val _capabilities = MutableStateFlow<PrivilegeCapabilities?>(null)
    val capabilities: StateFlow<PrivilegeCapabilities?> = _capabilities.asStateFlow()

    val backendState: StateFlow<BackendState> = _currentMode
        .flatMapLatest { backendFor(it).state }
        .stateIn(scope, SharingStarted.Eagerly, BackendState.Idle)

    val isReady: StateFlow<Boolean> = backendState
        .map { it is BackendState.Connected }
        .stateIn(scope, SharingStarted.Eagerly, false)

    /** True when the selected backend exists on the device, even if access is not granted yet. */
    val isAvailable: StateFlow<Boolean> = backendState
        .map {
            it is BackendState.Connected || it is BackendState.Connecting ||
                (it is BackendState.NeedsUserAction && it.reason != ActionReason.SHIZUKU_NOT_RUNNING)
        }
        .stateIn(scope, SharingStarted.Eagerly, false)

    /** Loads the saved mode and starts only that backend. Call once from Application. */
    fun start() {
        scope.launch {
            settings.awaitSettingsLoaded()
            switchLock.withLock { activate(settings.appPrefs.getPrivilegeMode()) }
        }
    }

    suspend fun switchMode(target: PrivilegeMode): SwitchResult = switchLock.withLock {
        if (target == _currentMode.value) return SwitchResult.SWITCHED
        settings.awaitSettingsLoaded()
        // Changes made through one backend can only be undone through that same backend.
        if (settings.isGamingModeActive()) return SwitchResult.BLOCKED_GAMING_ACTIVE
        if (settings.needsThermalOverrideRecovery()) return SwitchResult.BLOCKED_RECOVERY_PENDING
        settings.appPrefs.setPrivilegeMode(target)
        activate(target)
        SwitchResult.SWITCHED
    }

    /**
     * The user-facing way to pick a mode: switches, then asks Root for access and goes back to
     * the previous mode when that is refused, so a mode that cannot work is never left selected.
     */
    suspend fun selectMode(target: PrivilegeMode): SwitchResult {
        val previous = _currentMode.value
        val switched = switchMode(target)
        if (switched != SwitchResult.SWITCHED || target != PrivilegeMode.ROOT) return switched
        requestAccess()
        if (backendFor(target).state.value is BackendState.Connected) return SwitchResult.SWITCHED
        switchMode(previous)
        return SwitchResult.ROOT_DENIED
    }

    /**
     * Runs [block] with [mode] active, then restores the selected mode. Used only for crash
     * recovery, which must undo changes through the backend that made them. Returns null when
     * that backend does not become ready in time.
     */
    suspend fun <T> runWithBackend(
        mode: PrivilegeMode,
        timeoutMs: Long = RECOVERY_CONNECT_TIMEOUT_MS,
        block: suspend () -> T
    ): T? = switchLock.withLock {
        val selected = _currentMode.value
        if (mode == selected) return@withLock block()
        activate(mode)
        try {
            val backend = backendFor(mode)
            val ready = withTimeoutOrNull(timeoutMs) {
                backend.state.first { it is BackendState.Connected }
                // isReady follows the backend state asynchronously; wait until it agrees.
                isReady.first { it }
            }
            if (ready == null) null else block()
        } finally {
            activate(selected)
        }
    }

    /** Waits briefly for the selected backend, e.g. while the root shell restarts after a timeout. */
    suspend fun awaitReady(timeoutMs: Long): Boolean =
        isReady.value || withTimeoutOrNull(timeoutMs) { isReady.first { it } } == true

    fun refresh() {
        backendFor(_currentMode.value).refresh()
    }

    suspend fun requestAccess() {
        backendFor(_currentMode.value).requestAccess()
    }

    suspend fun exec(command: String, timeoutMs: Long = PrivilegeBackend.DEFAULT_TIMEOUT_MS): PrivilegedOutcome {
        val mode = _currentMode.value
        val started = System.nanoTime()
        val outcome = backendFor(mode).exec(command, timeoutMs)
        val ms = (System.nanoTime() - started) / 1_000_000
        FrameXLog.d(
            "exec mode=$mode ${ms}ms exit=${outcome.exitCode} (${outcome::class.simpleName}) cmd=${command.replace('\n', ' ').take(160)}",
            tag = "PrivExec"
        )
        return outcome
    }

    /** Command output only; empty when the command could not run. */
    suspend fun execText(command: String, timeoutMs: Long = PrivilegeBackend.DEFAULT_TIMEOUT_MS): String =
        exec(command, timeoutMs).output

    /** Exit status; negative values mean the command did not run to completion. */
    suspend fun execExit(command: String, timeoutMs: Long = PrivilegeBackend.DEFAULT_TIMEOUT_MS): Int =
        exec(command, timeoutMs).exitCode

    /** Reads a file as the privileged user; empty when it cannot be read. */
    suspend fun readSystemFile(path: String): String {
        val outcome = exec("cat '${path.replace("'", "'\\''")}'", READ_TIMEOUT_MS)
        return if (outcome.isSuccess) outcome.output.trim() else ""
    }

    suspend fun readCpuTelemetry(): PrivilegedOutcome =
        backendFor(_currentMode.value).readCpuTelemetry()

    suspend fun readThermalTemperatures(): PrivilegedOutcome =
        backendFor(_currentMode.value).readThermalTemperatures()

    suspend fun suspendPackages(packages: List<String>, suspended: Boolean): SuspendOutcome? =
        backendFor(_currentMode.value).suspendPackages(packages, suspended)

    suspend fun setAppOpMode(packages: List<String>, opCode: Int, mode: Int): Int =
        backendFor(_currentMode.value).setAppOpMode(packages, opCode, mode)

    /** Probes [backend]; a probe that was cancelled by a mode change never writes its result. */
    private suspend fun probeCapabilities(backend: PrivilegeBackend) {
        val result = try {
            CapabilityProbe.run(backend)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FrameXLog.w("Capability probe failed: ${e.message}", e)
            null
        }
        currentCoroutineContext().ensureActive()
        _capabilities.value = result
    }

    @Volatile
    private var probeJob: Job? = null

    private fun activate(target: PrivilegeMode) {
        val previous = backendFor(_currentMode.value)
        val next = backendFor(target)
        if (previous !== next) previous.stop()
        _capabilities.value = null
        _currentMode.value = target
        next.start()
        // One watcher at a time: it probes on every fresh connection of the active backend and
        // is replaced when the mode changes, so old watchers never pile up.
        probeJob?.cancel()
        probeJob = scope.launch {
            next.state.map { it is BackendState.Connected }.distinctUntilChanged().filter { it }
                .collect { probeCapabilities(next) }
        }
    }

    private fun backendFor(mode: PrivilegeMode): PrivilegeBackend = when (mode) {
        PrivilegeMode.SHIZUKU -> shizuku
        PrivilegeMode.ROOT -> root
    }

    private companion object {
        const val READ_TIMEOUT_MS = 3_000L
        const val RECOVERY_CONNECT_TIMEOUT_MS = 35_000L
    }
}
