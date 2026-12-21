package com.framex.app.gaming

import com.framex.app.privilege.PrivilegeManager
import com.framex.app.utils.ShellSanitizer
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Brings suspended apps back and checks the result against what Android reports, because a
 * shell exit code of 0 does not prove the app is running again.
 */
@Singleton
class GamingSuspendPipeline @Inject constructor(
    private val privilegeManager: PrivilegeManager,
    private val scanner: SuspendedAppsScanner
) {

    /**
     * Unsuspends in one batch and retries each package the batch reported as failed. Returns the
     * packages that Android still reports as suspended afterwards, which also catches a call
     * that exited with 0 and changed nothing. Suspensions set by another party stay in the
     * result without costing a shell call each.
     */
    suspend fun unsuspend(packages: Set<String>): Set<String> {
        if (packages.isEmpty()) return emptySet()
        val batch = privilegeManager.suspendPackages(packages.toList(), suspended = false)
        val failed = batch?.failedPackages?.toSet() ?: packages
        val retryFailed = failed.filterTo(HashSet()) { !unsuspendOne(it) }
        return retryFailed + stillSuspended(packages)
    }

    /** True when the shell accepted the call; an unsafe package name never reaches the shell. */
    private suspend fun unsuspendOne(pkg: String): Boolean {
        val safe = ShellSanitizer.sanitizePackageName(pkg) ?: return false
        return privilegeManager.execExit("cmd package unsuspend --user 0 $safe") == 0
    }

    private suspend fun stillSuspended(packages: Set<String>): Set<String> =
        scanner.suspendedPackages()?.intersect(packages) ?: emptySet()
}
