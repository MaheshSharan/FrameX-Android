package com.framex.app.gaming

import com.framex.app.privilege.PrivilegeManager
import com.framex.app.repository.SettingsRepository
import com.framex.app.utils.FrameXLog
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Crash-recovery steps that sit outside the catalog restore: lifting a thermal override that
 * was left on, and removing keys that versions predating baselines wrote.
 */
@Singleton
class GamingDeviceReset @Inject constructor(
    private val privilegeManager: PrivilegeManager,
    private val settingsRepository: SettingsRepository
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
