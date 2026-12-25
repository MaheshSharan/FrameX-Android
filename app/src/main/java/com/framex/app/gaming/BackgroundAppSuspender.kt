package com.framex.app.gaming

import android.content.Context
import com.framex.app.privilege.PrivilegeManager
import com.framex.app.privilege.SuspendOutcome
import com.framex.app.repository.SettingsRepository
import com.framex.app.utils.FrameXLog
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** What the activation-time suspend step did, so the engine can report it. */
internal sealed interface SuspendStep {
    /** Every installed app is protected or already suspended. */
    data object NothingToSuspend : SuspendStep

    /** The recovery record did not reach disk, so no app was touched. */
    data object RecordNotSaved : SuspendStep

    /** [held] is what the recovery record now lists as suspended by this session. */
    data class Done(val held: Set<String>) : SuspendStep
}

/**
 * Suspends the background apps when Gaming Mode activates. The candidate set is saved first, so
 * a crash during or after the suspend can still restore every app.
 */
@Singleton
class BackgroundAppSuspender @Inject constructor(
    @ApplicationContext private val context: Context,
    private val candidateResolver: SuspendCandidateResolver,
    private val privilegeManager: PrivilegeManager,
    private val settings: SettingsRepository,
    private val suspendedApps: SuspendedAppsScanner,
    private val auditLog: SystemAuditLogRepository
) {

    /** Runs the step; [onCandidates] is told how many apps are about to be suspended. */
    internal suspend fun suspend(whitelist: Set<String>, onCandidates: (Int) -> Unit): SuspendStep {
        val plan = candidateResolver.resolve(
            context = context,
            whitelist = whitelist,
            launcherGames = settings.launcherGames.value,
            roleOverrides = settings.roleOverrides.value,
            includeSystemApps = settings.deepFreezeEnabled.value,
            frameXSuspended = settings.getGamingAffectedPackages(),
            unsuspendable = settings.getUnsuspendablePackages()
        )
        val candidates = plan.candidates
        auditLog.logSuspendPlan(plan)
        if (candidates.isEmpty()) {
            FrameXLog.i("No apps to suspend: every installed app is protected or already suspended", tag = TAG)
            return SuspendStep.NothingToSuspend
        }
        onCandidates(candidates.size)
        val previous = settings.getGamingAffectedPackages()
        settings.setGamingAffectedPackages(previous + candidates)
        if (!settings.flushRecoveryWrites()) {
            FrameXLog.w("Recovery record not durable; background apps left running", tag = TAG)
            settings.setGamingAffectedPackages(previous)
            auditLog.addLog("APPS: Suspend skipped", "Recovery record could not be saved", LogStatus.FAILED)
            return SuspendStep.RecordNotSaved
        }

        val (result, refused) = suspendInBatches(candidates)
        val failed = result?.failedPackages?.toSet().orEmpty()
        val reported = if (result != null) candidates.filter { it !in failed }.toSet() else emptySet()
        // A lost or failed report line must not drop an app that Android now holds suspended,
        // or nothing would ever restore it. A fully reported batch needs no second look.
        val held = if (result == null || failed.isNotEmpty()) {
            reported + suspendedApps.suspendedPackages().orEmpty().intersect(candidates.toSet())
        } else {
            reported
        }
        // Vendor system apps often reject suspension outright; remembering them keeps later
        // sessions from asking again, and an app that did get suspended is never listed.
        settings.addUnsuspendablePackages(refused - held)
        auditLog.logSuspendFailures(result)
        FrameXLog.i(
            "Suspend finished: requested=${candidates.size} ok=${result?.successCount ?: 0} failed=${failed.size}",
            tag = TAG
        )
        settings.setGamingAffectedPackages(held)
        return SuspendStep.Done(held)
    }

    /**
     * Each batch has its own shell deadline. The second value holds the apps Android refused: a
     * batch with no success at all may simply have timed out, so it proves nothing.
     */
    private suspend fun suspendInBatches(candidates: List<String>): Pair<SuspendOutcome?, Set<String>> {
        val batches = candidates.chunked(BATCH_SIZE).map {
            it to privilegeManager.suspendPackages(it, suspended = true)
        }
        if (batches.all { it.second == null }) return null to emptySet()
        val failed = batches.flatMap { (batch, outcome) -> outcome?.failedPackages ?: batch }
        val refused = batches.mapNotNull { it.second }
            .filter { it.successCount > 0 }
            .flatMap { it.failedPackages }
            .toSet()
        return SuspendOutcome(failed, batches.sumOf { it.second?.successCount ?: 0 }) to refused
    }

    private companion object {
        const val TAG = "BackgroundAppSuspender"
        const val BATCH_SIZE = 40
    }
}
