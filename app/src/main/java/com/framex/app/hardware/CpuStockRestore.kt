package com.framex.app.hardware

/** Puts back the saved governor and the hardware frequency cap; false unless both took. */
internal suspend fun CpuTuningController.restoreStock(policyId: Int, governor: String): Boolean {
    val governorOk = governor.isBlank() || setClusterGovernor(policyId, governor)
    return resetClusterToStock(policyId) && governorOk
}
