package com.framex.app.ui.screens.sessiondetail

import com.framex.app.metrics.MetricsEngine

/** Enough points for a phone-width chart; more only costs drawing time. */
private const val MAX_CHART_POINTS = 600

/**
 * Thins a long timeline for drawing. Each bucket keeps its lowest and highest FPS sample in time
 * order, so drops and peaks survive; the KPIs are worked out from the full timeline elsewhere.
 */
internal fun downsampleForChart(
    timeline: List<MetricsEngine.MetricsSnapshot>,
    maxPoints: Int = MAX_CHART_POINTS
): List<MetricsEngine.MetricsSnapshot> {
    if (timeline.size <= maxPoints) return timeline
    val bucketSize = (timeline.size + maxPoints / 2 - 1) / (maxPoints / 2)
    val out = ArrayList<MetricsEngine.MetricsSnapshot>(maxPoints)
    for (start in timeline.indices step bucketSize) {
        val bucket = timeline.subList(start, minOf(start + bucketSize, timeline.size))
        val low = bucket.minBy { it.state.fps }
        val high = bucket.maxBy { it.state.fps }
        if (low === high) {
            out.add(low)
        } else if (low.timestampMs <= high.timestampMs) {
            out.add(low); out.add(high)
        } else {
            out.add(high); out.add(low)
        }
    }
    return out
}
