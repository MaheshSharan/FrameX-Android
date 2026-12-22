package com.framex.app.sessions

import org.json.JSONArray
import org.json.JSONObject

/** Stores summaries as a JSON array; reading never throws, a damaged entry is skipped. */
internal object SessionSummaryJson {

    fun encode(summaries: List<GameSessionSummary>): String {
        val array = JSONArray()
        summaries.forEach { s ->
            array.put(
                JSONObject()
                    .put("at", s.startedAtMs)
                    .put("sec", s.durationSec)
                    .put("pkg", s.packageName)
                    .put("label", s.label)
                    .put("fps", s.avgFps)
                    .put("temp", s.peakTempC)
                    .put("drop", s.batteryDropPercent ?: NO_DROP)
                    .put("metrics", s.metricIds.joinToString(","))
            )
        }
        return array.toString()
    }

    fun decode(json: String?): List<GameSessionSummary> {
        if (json.isNullOrBlank()) return emptyList()
        val array = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            val o = array.optJSONObject(index) ?: return@mapNotNull null
            val startedAt = o.optLong("at", 0L)
            if (startedAt <= 0L) return@mapNotNull null
            GameSessionSummary(
                startedAtMs = startedAt,
                durationSec = o.optInt("sec", 0),
                packageName = o.optString("pkg", ""),
                label = o.optString("label", ""),
                avgFps = o.optInt("fps", 0),
                peakTempC = o.optInt("temp", 0),
                batteryDropPercent = o.optInt("drop", NO_DROP).takeIf { it != NO_DROP },
                metricIds = o.optString("metrics", "").split(',').filter { it.isNotBlank() }.toSet()
            )
        }
    }

    private const val NO_DROP = -1
}
