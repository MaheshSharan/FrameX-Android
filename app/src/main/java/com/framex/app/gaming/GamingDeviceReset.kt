package com.framex.app.gaming

import com.framex.app.gaming.catalog.GamingCommandRestorer
import com.framex.app.gaming.catalog.ResolveContextFactory
import com.framex.app.privilege.PrivilegeManager
import com.framex.app.repository.SettingsRepository
import com.framex.app.utils.FrameXLog
import javax.inject.Inject
import javax.inject.Singleton

/** Result of a "Restore to Default" attempt. */
data class ResetOutcome(val success: Boolean, val usedLegacyFallback: Boolean)

/**
 * Session/crash-recovery bookkeeping left over after [GamingCommandExecutor]/[GamingCommandRestorer]
 * absorbed the former `GenericGamingOptimizer`'s command execution: thermal-override recovery,
 * one-time legacy cleanup, and the "Restore to Default" orchestration. None of this runs catalog
 * commands directly — it calls through [GamingCommandRestorer] for that and only falls back to a
 * hardcoded command list when no baseline was ever recorded for the session.
 */
@Singleton
class GamingDeviceReset @Inject constructor(
    private val privilegeManager: PrivilegeManager,
    private val settingsRepository: SettingsRepository,
    private val restorer: GamingCommandRestorer,
    private val suspendPipeline: GamingSuspendPipeline,
    private val resolveContexts: ResolveContextFactory
) {

    suspend fun recoverThermalOverrideIfNeeded(): Boolean {
        if (!settingsRepository.needsThermalOverrideRecovery()) return true
        if (!privilegeManager.isReady.value) return false

        val result = privilegeManager.exec("cmd thermalservice reset")
        if (!result.isSuccess) {
            FrameXLog.w("Thermal override recovery failed", tag = TAG)
            return false
        }
        settingsRepository.markThermalOverrideRecoveryComplete()
        FrameXLog.i("Thermal override recovery completed", tag = TAG)
        return true
    }

    /**
     * With no earlier session on record there is nothing an old version could have left, so a
     * later crash must not trigger the cleanup and delete the person's own settings.
     */
    fun retireLegacyCleanupIfNothingPending() {
        if (settingsRepository.isGamingModeActive() || settingsRepository.getGamingBaselines().isNotEmpty()) return
        if (settingsRepository.needsLegacySettingsCleanup()) settingsRepository.markLegacySettingsCleanupComplete()
    }

    /**
     * Removes keys written by versions that predate baselines. A recorded baseline means the
     * running code wrote them and will put the person's own values back, so there is nothing to
     * clean. Must run before the restore, which clears the baselines.
     */
    suspend fun performLegacyCleanupIfNeeded(): Boolean {
        if (!settingsRepository.needsLegacySettingsCleanup()) return true
        if (settingsRepository.getGamingBaselines().isNotEmpty()) {
            settingsRepository.markLegacySettingsCleanupComplete()
            return true
        }
        if (!privilegeManager.isReady.value) return false

        FrameXLog.i("Performing one-time legacy settings cleanup", tag = TAG)
        val allSucceeded = executeCommandList(LEGACY_CLEANUP_COMMANDS)
        if (allSucceeded) {
            settingsRepository.markLegacySettingsCleanupComplete()
            FrameXLog.i("Legacy settings cleanup completed successfully", tag = TAG)
        }
        return allSucceeded
    }

    /**
     * Restores every baseline recorded for the current/last session. Falls back to a fixed
     * reset-command list, which cannot know the device's real original values, only when no
     * baseline exists at all (crash before any capture, or data cleared). [ResetOutcome
     * .usedLegacyFallback] tells the caller to surface that this happened, per AGENTS.md §2.8:
     * a silent generic guess must not be presented as a precise restore.
     */
    suspend fun resetToDeviceDefaults(
        forceReset: Boolean = false,
        /** A session was just undone from its baselines, so nothing is left to guess at. */
        sessionRestored: Boolean = false
    ): ResetOutcome {
        if (!forceReset && !settingsRepository.needsLegacySettingsCleanup()) {
            return ResetOutcome(success = true, usedLegacyFallback = false)
        }
        if (!privilegeManager.isReady.value) return ResetOutcome(success = false, usedLegacyFallback = false)

        FrameXLog.i("User-triggered device defaults reset", tag = TAG)

        unsuspendAllTrackedPackages()

        val hasBaseline = settingsRepository.getGamingBaselines().isNotEmpty()
        val context = resolveContexts.create(
            targetPackage = settingsRepository.getGamingActiveGamePackage(),
            uid = settingsRepository.getGamingActiveGameUid()
        )
        // The generic list deletes the person's display settings, so it is only for the case
        // where nothing is known about what they were.
        val guessing = !hasBaseline && !sessionRestored
        val success = when {
            hasBaseline -> restorer.restore(context).allReverted
            guessing -> executeCommandList(LEGACY_RESET_COMMANDS)
            else -> true
        }

        settingsRepository.markLegacySettingsCleanupComplete()
        settingsRepository.setGamingActiveGame(null, null)

        FrameXLog.i(
            "Device defaults reset complete (success=$success, legacyFallback=$guessing)",
            tag = TAG
        )
        return ResetOutcome(success = success, usedLegacyFallback = guessing)
    }

    /** Restores tracked apps and keeps any that are still suspended so a retry can find them. */
    private suspend fun unsuspendAllTrackedPackages() {
        val packages = settingsRepository.getGamingAffectedPackages()
        if (packages.isEmpty()) return
        FrameXLog.i("Resetting suspended packages: ${packages.size} apps", tag = TAG)
        settingsRepository.setGamingAffectedPackages(suspendPipeline.unsuspend(packages))
    }

    private suspend fun executeCommandList(commands: List<String>): Boolean {
        if (commands.isEmpty()) return true
        // A subshell keeps every command running and still reports an earlier failure. Service
        // commands that an older Android lacks must not keep the cleanup pending for ever.
        val script = commands.joinToString("; ", prefix = "(rc=0; ", postfix = "; exit \$rc)") {
            if (it.startsWith("cmd ")) "$it || true" else "$it || rc=1"
        }
        return privilegeManager.execExit(script) == 0
    }

    private companion object {
        const val TAG = "GamingDeviceReset"

        val LEGACY_RESET_COMMANDS = listOf(
            "settings delete system min_refresh_rate",
            "settings delete system peak_refresh_rate",
            "settings put secure user_preferred_display_mode_id -1",
            "settings delete system touch_response_speed",
            "cmd power set-fixed-performance-mode-enabled false",
            "cmd thermalservice reset",
            "cmd deviceidle unforce"
        )

        val LEGACY_CLEANUP_COMMANDS = listOf(
            "settings delete system min_refresh_rate",
            "settings delete system peak_refresh_rate",
            "settings put secure user_preferred_display_mode_id -1",
            "settings delete system touch_response_speed",
            "cmd power set-fixed-performance-mode-enabled false",
            "cmd thermalservice reset"
        )
    }
}
