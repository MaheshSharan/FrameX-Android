package com.framex.app.gaming.ledger

import androidx.annotation.Keep
import androidx.annotation.StringRes
import com.framex.app.R
import androidx.compose.runtime.Immutable

enum class Stage(@StringRes val labelRes: Int) {
    MEMORY(R.string.stage_memory),
    APPS(R.string.stage_apps),
    POWER(R.string.stage_power),
    NETWORK(R.string.stage_network),
    DISPLAY(R.string.stage_display),
    TOUCH(R.string.stage_touch),
    GYRO(R.string.stage_gyro),
    KERNEL(R.string.stage_kernel),
    HANDSHAKE(R.string.stage_handshake),
    DND(R.string.stage_dnd)
}

enum class OpStatus {
    APPLIED,
    FAILED,
    SKIPPED
}

enum class OpPriority {
    PRIMARY,
    DETAIL
}

@Keep
@Immutable
data class AppliedOp(
    val stage: Stage,
    val key: String,
    val displayValue: String,
    val rawCommand: String,
    val status: OpStatus,
    val priority: OpPriority,
    val timestamp: Long = System.currentTimeMillis()
)

@Immutable
data class StageSummary(
    val stage: Stage,
    val primaryOps: List<AppliedOp>,
    val detailOps: List<AppliedOp>,
    val totalCount: Int,
    val ranCount: Int,
    val appliedCount: Int,
    val failedCount: Int,
    val skippedCount: Int,
    val status: StageStatus
)

enum class StageStatus {
    ACTIVE,
    PARTIAL,
    FAILED,
    SKIPPED
}

@Immutable
data class LedgerSummary(
    val stages: List<StageSummary>,
    val totalApplied: Int,
    val totalFailed: Int,
    val totalSkipped: Int,
    val totalOps: Int
)
