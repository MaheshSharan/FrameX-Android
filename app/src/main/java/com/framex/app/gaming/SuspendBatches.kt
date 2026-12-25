package com.framex.app.gaming

import com.framex.app.privilege.SuspendOutcome

/**
 * Suspends in batches so each has its own shell deadline. The second value holds the apps
 * Android refused: a batch with no success at all may simply have timed out, so it proves
 * nothing. The outcome is null when no batch ran.
 */
internal suspend fun suspendInBatches(
    candidates: List<String>,
    batchSize: Int,
    suspendBatch: suspend (List<String>) -> SuspendOutcome?
): Pair<SuspendOutcome?, Set<String>> {
    val batches = candidates.chunked(batchSize).map { it to suspendBatch(it) }
    if (batches.all { it.second == null }) return null to emptySet()
    val failed = batches.flatMap { (batch, outcome) -> outcome?.failedPackages ?: batch }
    val refused = batches.mapNotNull { it.second }
        .filter { it.successCount > 0 }
        .flatMap { it.failedPackages }
        .toSet()
    return SuspendOutcome(failed, batches.sumOf { it.second?.successCount ?: 0 }) to refused
}
