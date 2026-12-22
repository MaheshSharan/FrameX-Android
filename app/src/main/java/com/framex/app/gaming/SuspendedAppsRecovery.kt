package com.framex.app.gaming

import com.framex.app.repository.SettingsRepository
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/** How many suspended apps came back and how many did not. */
data class RecoveryResult(val restored: Int, val remaining: Int)

/** Restoring is only safe while the engine is idle; any other state is changing the same apps. */
internal fun restoreAllowed(state: GamingModeState): Boolean = state is GamingModeState.Idle

/**
 * Restores apps that are suspended while no Gaming Mode session is running, for example after a
 * session that ended without restoring everything. Android keeps a suspension until the party
 * that set it removes it, so reinstalling FrameX does not clear one. A suspension set by another
 * party, such as Digital Wellbeing, cannot be removed here; it is remembered for this process so
 * it is neither counted nor retried again.
 */
@Singleton
class SuspendedAppsRecovery @Inject constructor(
    private val engine: GamingModeEngine,
    private val scanner: SuspendedAppsScanner,
    private val pipeline: GamingSuspendPipeline,
    private val settings: SettingsRepository,
    private val auditLog: SystemAuditLogRepository
) {
    private val unrestorable: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** Count of apps that a restore can still try, or null when the list cannot be read. */
    suspend fun suspendedCount(): Int? = scanner.suspendedPackages()?.minus(unrestorable)?.size

    /** Null when a session is not idle or the list cannot be read; nothing is changed then. */
    suspend fun restoreAll(): RecoveryResult? = engine.runExclusive {
        if (!restoreAllowed(engine.state.value)) return@runExclusive null
        val suspended = scanner.suspendedPackages() ?: return@runExclusive null
        unrestorable.retainAll(suspended)
        val targets = suspended - unrestorable
        if (targets.isEmpty()) return@runExclusive RecoveryResult(restored = 0, remaining = 0)
        val remaining = pipeline.unsuspend(targets)
        unrestorable += remaining
        settings.setGamingAffectedPackages(settings.getGamingAffectedPackages().intersect(remaining))
        val result = RecoveryResult(restored = targets.size - remaining.size, remaining = remaining.size)
        auditLog.addLog(
            action = "APPS: Restore all suspended",
            details = "${result.restored} restored, ${result.remaining} still suspended",
            status = if (remaining.isEmpty()) LogStatus.SUCCESS else LogStatus.FAILED
        )
        result
    }
}
