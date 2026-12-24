package com.framex.app.gaming

import android.content.Context
import androidx.annotation.StringRes
import com.framex.app.R
import com.framex.app.gaming.catalog.GamingCommandExecutor
import com.framex.app.gaming.catalog.GamingCommandRestorer
import com.framex.app.gaming.catalog.ResolveContextFactory
import com.framex.app.gaming.ledger.ExecutionLedger
import com.framex.app.gaming.ledger.LedgerExecutor
import com.framex.app.gaming.ledger.OpPriority
import com.framex.app.gaming.ledger.OpStatus
import com.framex.app.gaming.ledger.Stage
import com.framex.app.repository.SettingsRepository
import com.framex.app.privilege.PrivilegeManager
import com.framex.app.utils.FrameXLog
import com.framex.app.utils.ShellSanitizer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

sealed class GamingModeState {
    data object Idle : GamingModeState()
    data class Enabling(
        val progress: Float = 0f,
        val statusText: String = "Activating Gaming Mode…"
    ) : GamingModeState()
    data object Active : GamingModeState()
    data object Disabling : GamingModeState()
    /** [whileDeactivating] tells the UI to offer a retry; it must never read [message]. */
    data class Error(val message: String, val whileDeactivating: Boolean = false) : GamingModeState()
}

/**
 * Core orchestrator for FrameX Gaming Mode. Command execution/rollback is delegated to the
 * unified catalog engine ([GamingCommandExecutor]/[GamingCommandRestorer]), package resolution
 * to [SuspendCandidateResolver], crash-recovery notifications to [GamingNotificationHelper], and
 * session/crash-recovery bookkeeping (thermal recovery, legacy cleanup, device-defaults reset)
 * to [GamingDeviceReset].
 */
@Singleton
class GamingModeEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val privilegeManager: PrivilegeManager,
    private val gamingCommandExecutor: GamingCommandExecutor,
    private val gamingCommandRestorer: GamingCommandRestorer,
    private val gamingDeviceReset: GamingDeviceReset,
    private val settingsRepository: SettingsRepository,
    private val candidateResolver: SuspendCandidateResolver,
    private val suspendPipeline: GamingSuspendPipeline,
    private val backgroundSuspender: BackgroundAppSuspender,
    private val executionLedger: ExecutionLedger,
    private val ledgerExecutor: LedgerExecutor,
    private val auditLog: SystemAuditLogRepository,
    private val resolveContexts: ResolveContextFactory
) {

    internal val recoveryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val recoveryCoordinator = GamingRecoveryCoordinator(context, privilegeManager, settingsRepository)
    private val engineMutex = Mutex()
    private val recoverySettled = CompletableDeferred<Unit>()

    private val _state = MutableStateFlow<GamingModeState>(GamingModeState.Idle)
    val state: StateFlow<GamingModeState> = _state.asStateFlow()

    private val _activeGamePackage = MutableStateFlow<String?>(null)
    val activeGamePackage: StateFlow<String?> = _activeGamePackage.asStateFlow()

    private val _suspendedPackages = MutableStateFlow(settingsRepository.getGamingAffectedPackages())

    /** Apps FrameX holds suspended right now; the per-app toggles read this live. */
    val suspendedPackages: StateFlow<Set<String>> = _suspendedPackages.asStateFlow()

    val suspendedPackagesCount: StateFlow<Int> = _suspendedPackages
        .map { it.size }
        .stateIn(recoveryScope, SharingStarted.Eagerly, _suspendedPackages.value.size)

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private val _isSessionActive = MutableStateFlow(false)

    init {
        settingsRepository.cleanupLegacyPreferences()
    }

    private fun safeString(@StringRes resId: Int, fallback: String, vararg formatArgs: Any): String {
        return runCatching {
            if (formatArgs.isEmpty()) context.getString(resId) else context.getString(resId, *formatArgs)
        }.getOrNull()?.takeIf { it.isNotEmpty() } ?: fallback
    }

    /** Runs [block] while no activation or deactivation is in progress. */
    suspend fun <T> runExclusive(block: suspend () -> T): T = engineMutex.withLock { block() }

    fun getInstalledUserApps(): List<AppInfo> = candidateResolver.userApps(context)

    /** User-facing system apps, the group the OEM (Deep Freeze) toggle controls. */
    fun getSystemApps(): List<AppInfo> = candidateResolver.systemApps(context)

    /** Apps that hold a default role and so can never be suspended, with that role. */
    fun getProtectedRoles(): Map<String, ProtectionRole> = candidateResolver.protectedRoles(context)

    /**
     * Suspends or restores one app while Gaming Mode is active, without restarting the session.
     * Returns false when the session is not active, the app may never be suspended, the backend
     * refused, or the recovery record could not be saved. The record is written before a suspend
     * and updated after, so a crash in between still restores the app.
     */
    suspend fun setAppSuspended(packageName: String, suspended: Boolean): Boolean =
        withContext(Dispatchers.IO) {
            val pkg = ShellSanitizer.sanitizePackageName(packageName) ?: return@withContext false
            engineMutex.withLock {
                val allowed = _state.value is GamingModeState.Active &&
                    !(suspended && candidateResolver.isNeverSuspendable(context, pkg))
                allowed && applyAppSuspension(pkg, suspended)
            }
        }

    private suspend fun applyAppSuspension(pkg: String, suspended: Boolean): Boolean {
        val tracked = settingsRepository.getGamingAffectedPackages()
        if (suspended) {
            settingsRepository.setGamingAffectedPackages(tracked + pkg)
            if (!settingsRepository.flushRecoveryWrites()) {
                settingsRepository.setGamingAffectedPackages(tracked)
                _toastEvents.tryEmit(safeString(R.string.gaming_toast_app_toggle_failed, "Couldn't change $pkg", pkg))
                return false
            }
        }
        val applied = if (suspended) {
            val result = privilegeManager.suspendPackages(listOf(pkg), suspended = true)
            result != null && pkg !in result.failedPackages
        } else {
            suspendPipeline.unsuspend(setOf(pkg)).isEmpty()
        }
        // The app is suspended afterwards after a successful suspend or a failed restore, and
        // only then does it stay in the recovery record.
        val updated = if (applied == suspended) tracked + pkg else tracked - pkg
        FrameXLog.i("Live toggle ${if (suspended) "suspend" else "restore"} $pkg applied=$applied", tag = TAG)
        settingsRepository.setGamingAffectedPackages(updated)
        _suspendedPackages.value = updated
        recordSuspendedLedger(updated.size, audit = false)
        auditLog.addLog(
            action = "APPS: ${if (suspended) "Suspend" else "Restore"} $pkg",
            details = "Switched by the user during the session",
            status = if (applied) LogStatus.SUCCESS else LogStatus.FAILED
        )
        if (!applied) _toastEvents.tryEmit(safeString(R.string.gaming_toast_app_toggle_failed, "Couldn't change $pkg", pkg))
        return applied
    }

    /**
     * Triggered by [GamingModeService.onTaskRemoved] on [recoveryScope] so swipe-from-recents
     * restores all suspended apps and system settings before stopping the service (Plan 6.2).
     */
    suspend fun emergencyTeardownOnSwipeKill() {
        FrameXLog.w("Executing emergency teardown on swipe-kill", tag = TAG)
        disableGamingMode()
    }

    /**
     * Reconciles persisted crash-recovery records on process startup (Plan 6.2).
     */
    fun recoverPersistedState() {
        recoveryScope.launch {
            recoveryCoordinator.watch(
                isSessionActive = { _isSessionActive.value },
                disable = { disableGamingMode() },
                legacyCleanup = { gamingDeviceReset.performLegacyCleanupIfNeeded() },
                onSettled = { recoverySettled.complete(Unit) }
            )
        }
    }

    /**
     * Suspends until the first recovery pass has finished. A session started automatically must
     * wait for it, or recovery could tear down the session it has just started.
     */
    suspend fun awaitRecoverySettled() = recoverySettled.await()

    suspend fun enableGamingMode(
        whitelist: Set<String> = settingsRepository.gamingModeWhitelist.value
    ) = withContext(Dispatchers.IO + NonCancellable) {
        // Not cancellable: leaving a screen must never stop a session change half way.
        if (!privilegeManager.isReady.value) {
            fail(R.string.gaming_err_shizuku_unavailable, "Privileged access is not available")
            return@withContext
        }
        engineMutex.withLock {
            try {
                runActivation(whitelist)
            } catch (e: Exception) {
                FrameXLog.e("enableGamingMode failed", e, tag = TAG)
                rollBackFailedActivation(e.localizedMessage)
            }
        }
    }

    /** Undoes whatever a failed activation already applied, then reports the failure. */
    private suspend fun rollBackFailedActivation(reason: String?) {
        try {
            runDeactivation()
        } catch (e: Exception) {
            FrameXLog.e("Rollback of a failed activation also failed", e, tag = TAG)
        }
        // An incomplete rollback has already reported itself with a retry.
        if (_state.value is GamingModeState.Error) return
        _state.value = GamingModeState.Error(
            reason ?: safeString(R.string.gaming_err_snapshot_failed, "Activation failed")
        )
    }

    private fun fail(@StringRes resId: Int, fallback: String) {
        _state.value = GamingModeState.Error(safeString(resId, fallback))
    }

    private fun enabling(progress: Float, @StringRes resId: Int, fallback: String) {
        _state.value = GamingModeState.Enabling(progress, safeString(resId, fallback))
    }

    /**
     * Activation steps in order. Each failure sets the error state and stops here. The 5-second
     * budget (Decision 3) is a soft target: a slow batch is logged, never aborted mid-way, since
     * rolling back a possibly-successful apply is worse than finishing late.
     */
    private suspend fun runActivation(whitelist: Set<String>) {
        val tStart = System.nanoTime()
        executionLedger.clear()
        enabling(0.10f, R.string.gaming_status_preparing, "Preparing…")

        gamingDeviceReset.retireLegacyCleanupIfNothingPending()
        if (!persistRecoveryRecord()) {
            clearRecoveryFlags()
            fail(R.string.gaming_err_record_failed, "Could not save recovery data. Nothing was changed.")
            return
        }

        enabling(0.25f, R.string.gaming_status_initializing, "Initializing…")
        if (!applyBaselineOptimizations()) return

        enabling(0.45f, R.string.gaming_status_suspending_bg, "Suspending Background Apps…")
        suspendBackgroundApps(whitelist)
        GamingDnd.enable(context, settingsRepository)

        _isSessionActive.value = true
        _isActive.value = true
        _state.value = GamingModeState.Active
        GamingNotificationHelper.dismissRecoveryNotification(context)
        warnIfOverBudget("activation", tStart)
    }

    private fun warnIfOverBudget(phase: String, tStart: Long) {
        val elapsedMs = (System.nanoTime() - tStart) / 1_000_000
        if (elapsedMs > ACTIVATION_BUDGET_MS) {
            FrameXLog.w("$phase took ${elapsedMs}ms, over the ${ACTIVATION_BUDGET_MS}ms soft budget", tag = TAG)
        }
    }

    /**
     * Durable recovery record, written BEFORE any mutation (Rule 2.8 / Plan 6.2). Returns false
     * when it could not reach disk, in which case nothing may be changed on the device.
     */
    private suspend fun persistRecoveryRecord(): Boolean {
        settingsRepository.setGamingModeActive(true)
        settingsRepository.setGamingAppliedVia(privilegeManager.currentMode.value)
        return settingsRepository.flushRecoveryWrites()
    }

    /**
     * Captures baselines and applies the catalog's activation entries. Only an infrastructure
     * failure (baselines could not be read or saved, nothing was changed) blocks the session — a single
     * command failing to apply is surfaced as a toast and the session still goes Active, since one
     * broken optimization (e.g. RAM pre-trim) must never prevent every other one, or background
     * app suspension and DND, from taking effect.
     */
    private suspend fun applyBaselineOptimizations(): Boolean {
        val context = resolveContexts.create(_activeGamePackage.value)
        val outcome = gamingCommandExecutor.activate(context)
        if (!outcome.baselinesCaptured) {
            clearRecoveryFlags()
            fail(R.string.gaming_err_snapshot_failed, "Failed to capture system settings snapshot")
            return false
        }
        if (!outcome.allCommandsApplied) {
            FrameXLog.w("Some optimizations failed to apply: ${outcome.failedIds}; continuing anyway", tag = TAG)
            _toastEvents.tryEmit(
                safeString(
                    R.string.gaming_toast_partial_optimizations,
                    "Gaming Mode is active, but some optimizations couldn't be applied — check Execution Center"
                )
            )
        }
        return true
    }

    /** Suspends background apps and reports the result in the state, ledger and toasts. */
    private suspend fun suspendBackgroundApps(whitelist: Set<String>) {
        val step = backgroundSuspender.suspend(whitelist) { count ->
            _state.value = GamingModeState.Enabling(
                0.50f,
                safeString(R.string.gaming_status_suspending_count, "Suspending $count background apps…", count)
            )
        }
        when (step) {
            SuspendStep.NothingToSuspend -> _suspendedPackages.value = emptySet()
            SuspendStep.RecordNotSaved -> {
                _suspendedPackages.value = settingsRepository.getGamingAffectedPackages()
                recordSuspendedLedger(0)
                _toastEvents.tryEmit(safeString(R.string.gaming_err_record_failed, "Could not save recovery data."))
            }
            is SuspendStep.Done -> {
                _suspendedPackages.value = step.held
                recordSuspendedLedger(step.held.size)
            }
        }
    }

    private fun recordSuspendedLedger(count: Int, audit: Boolean = true) {
        ledgerExecutor.recordManual(
            stage = Stage.APPS,
            key = "suspended_apps",
            displayValue = "$count suspended",
            status = if (count > 0) OpStatus.APPLIED else OpStatus.FAILED,
            priority = OpPriority.PRIMARY,
            audit = audit
        )
    }

    suspend fun disableGamingMode() = withContext(Dispatchers.IO + NonCancellable) {
        engineMutex.withLock {
            _state.value = GamingModeState.Disabling
            if (!privilegeManager.awaitReady(READY_WAIT_MS)) {
                reportDeactivationUnavailable()
                return@withLock
            }
            try {
                runDeactivation()
            } catch (e: Exception) {
                FrameXLog.e("disableGamingMode failed", e, tag = TAG)
                _state.value = GamingModeState.Error(
                    safeString(R.string.gaming_err_deactivate_failed, "Deactivation failed unexpectedly. Tap to retry."),
                    whileDeactivating = true
                )
            }
        }
    }

    private fun deactivationUnavailableMessage(): String = safeString(
        R.string.gaming_err_deactivate_shizuku,
        "Deactivation incomplete: Privileged service unavailable. Tap to retry."
    )

    private fun reportDeactivationUnavailable() {
        // Do Not Disturb needs no privileged access, so it is put back even now.
        GamingDnd.restore(context, settingsRepository)
        _state.value = GamingModeState.Error(deactivationUnavailableMessage(), whileDeactivating = true)
        GamingNotificationHelper.showRecoveryNotification(context)
    }

    /** Undoes every change through the selected backend, timing each phase. */
    private suspend fun runDeactivation() {
        val tStart = System.nanoTime()
        val timer = DeactivationTimer(tStart, privilegeManager.currentMode.value)
        val remainingSuspended = unsuspendTrackedPackages(timer)

        var t = System.nanoTime()
        gamingDeviceReset.recoverThermalOverrideIfNeeded()
        timer.log("thermal recovery", t)

        t = System.nanoTime()
        // A restarted process only knows the game through the saved record.
        val (pkg, uid) = sessionGame()
        val restoreOutcome = gamingCommandRestorer.restore(resolveContexts.create(pkg, uid))
        timer.log("catalog restore ranAtAll=${restoreOutcome.ranAtAll} allReverted=${restoreOutcome.allReverted}", t)

        t = System.nanoTime()
        GamingDnd.restore(context, settingsRepository)
        timer.log("dnd restore", t)

        // Only a true infrastructure failure (the restore batch could not run at all) or apps
        // still suspended blocks completion and asks for a retry. A handful of catalog entries
        // that individually failed to revert (kept on disk for the next attempt by
        // GamingCommandRestorer) must not prevent the rest of deactivation — suspended apps are
        // already back, DND is already restored — from completing.
        if (remainingSuspended.isNotEmpty() || !restoreOutcome.ranAtAll) {
            _state.value = GamingModeState.Error(
                safeString(
                    R.string.gaming_err_deactivate_partial,
                    "Deactivation incomplete: ${remainingSuspended.size} apps still suspended. Tap to retry.",
                    remainingSuspended.size
                ),
                whileDeactivating = true
            )
            GamingNotificationHelper.showRecoveryNotification(context)
            return
        }
        if (!restoreOutcome.allReverted) {
            FrameXLog.w("Some settings could not be reverted, kept for retry: ${restoreOutcome.failedIds}", tag = TAG)
            _toastEvents.tryEmit(
                safeString(
                    R.string.gaming_toast_partial_restore,
                    "Gaming Mode deactivated, but some settings couldn't be fully reverted"
                )
            )
        }
        clearSessionState()
        timer.log("deactivation complete", tStart)
        warnIfOverBudget("deactivation", tStart)
    }

    private suspend fun unsuspendTrackedPackages(timer: DeactivationTimer): Set<String> {
        val toUnsuspend = settingsRepository.getGamingAffectedPackages()
        var remaining = emptySet<String>()
        if (toUnsuspend.isNotEmpty()) {
            val t = System.nanoTime()
            remaining = suspendPipeline.unsuspend(toUnsuspend)
            timer.log("unsuspend ${toUnsuspend.size} pkgs", t)
            settingsRepository.setGamingAffectedPackages(remaining)
        }
        _suspendedPackages.value = remaining
        if (toUnsuspend.isNotEmpty()) {
            auditLog.addLog(
                action = "APPS: Restore",
                details = "${toUnsuspend.size - remaining.size} restored, ${remaining.size} still suspended",
                status = if (remaining.isEmpty()) LogStatus.SUCCESS else LogStatus.FAILED
            )
        }
        return remaining
    }

    /** Marks that no session is in progress, for an aborted activation or a finished session. */
    private fun clearRecoveryFlags() {
        settingsRepository.setGamingModeActive(false)
        settingsRepository.setGamingAppliedVia(null)
    }

    private fun clearSessionState() {
        clearRecoveryFlags()
        // A per-game undo that failed is retried later, and only the right package can do it.
        if (!gamingCommandRestorer.hasPerGameBaselines()) settingsRepository.setGamingActiveGame(null, null)
        _activeGamePackage.value = null
        _isSessionActive.value = false
        _isActive.value = false
        executionLedger.clear()
        _state.value = GamingModeState.Idle
        GamingNotificationHelper.dismissRecoveryNotification(context)
    }

    /** The game the current or interrupted session belongs to, with its uid. */
    private fun sessionGame(): Pair<String?, Int?> {
        val saved = settingsRepository.getGamingActiveGamePackage()
        val pkg = _activeGamePackage.value ?: saved
        val uid = settingsRepository.getGamingActiveGameUid().takeIf { pkg == saved }
        return pkg to (uid ?: GamingProcessResolver.uidOf(context, pkg))
    }

    /**
     * Applies the per-game catalog entries to [packageName] during an active session, after
     * undoing them for any game they were applied to before.
     */
    suspend fun promoteGamePid(packageName: String) = withContext(Dispatchers.IO) {
        val safePkg = ShellSanitizer.sanitizePackageName(packageName) ?: return@withContext
        engineMutex.withLock {
            if (_state.value !is GamingModeState.Active) return@withLock
            val (previous, previousUid) = sessionGame()
            // Moving on would drop the record of a game whose changes could not be undone.
            if (previous != null && previous != safePkg &&
                !gamingCommandRestorer.restorePerGame(resolveContexts.create(previous, previousUid))
            ) {
                return@withLock
            }
            _activeGamePackage.value = safePkg
            val uid = GamingProcessResolver.uidOf(context, safePkg)
            settingsRepository.setGamingActiveGame(safePkg, uid)
            gamingCommandExecutor.promote(resolveContexts.create(safePkg, uid))
        }
    }

    companion object {
        private const val TAG = "GamingModeEngine"
        private const val READY_WAIT_MS = 8_000L
        private const val ACTIVATION_BUDGET_MS = 5_000L

        private val _isActive = MutableStateFlow(false)
        val isActive: StateFlow<Boolean> = _isActive.asStateFlow()
    }
}
