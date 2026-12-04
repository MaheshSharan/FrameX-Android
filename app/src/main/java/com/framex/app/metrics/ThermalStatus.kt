package com.framex.app.metrics

/** Human-readable name for an Android thermal status level (0 = none ... 6 = shutdown). */
fun thermalStatusLabel(status: Int): String = when (status) {
    0 -> "Normal"
    1 -> "Light Throttling"
    2 -> "Moderate Throttling"
    3 -> "Severe Throttling"
    4 -> "Critical Throttling"
    5 -> "Emergency Mitigation"
    6 -> "System Shutdown"
    else -> "Level $status"
}
