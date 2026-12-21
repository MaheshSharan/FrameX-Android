package com.framex.app.gaming

import com.framex.app.privilege.SuspendOutcome

/** One audit entry naming every eligible app that stays running and why. */
internal fun SystemAuditLogRepository.logSuspendPlan(plan: SuspendPlan) {
    val kept = plan.kept.entries.joinToString("; ") { (pkg, reasons) -> "$pkg (${reasons.joinToString(", ")})" }
    addLog(
        action = "APPS: Suspend plan",
        details = "${plan.candidates.size} to suspend, ${plan.kept.size} kept running" +
            if (kept.isEmpty()) "" else ": $kept",
        status = LogStatus.INFO
    )
}

/** Records a dropped call or the packages the shell refused to suspend. */
internal fun SystemAuditLogRepository.logSuspendFailures(result: SuspendOutcome?) {
    when {
        result == null -> addLog("APPS: Suspend failed", "Backend not connected or call dropped", LogStatus.FAILED)
        result.failedPackages.isNotEmpty() ->
            addLog("APPS: Suspend failed", result.failedPackages.joinToString(", "), LogStatus.FAILED)
    }
}
