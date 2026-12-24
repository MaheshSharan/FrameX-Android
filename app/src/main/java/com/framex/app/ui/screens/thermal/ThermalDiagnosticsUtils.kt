package com.framex.app.ui.screens.thermal

import com.framex.app.ui.components.UiText
import com.framex.app.R
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.remember
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Composable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Warning
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.framex.app.metrics.MetricsEngine
import com.framex.app.metrics.MetricReadStatus
import com.framex.app.metrics.MetricsState
import java.util.Locale

fun getThermalDisplayValue(value: Float, present: Boolean, readStatus: MetricReadStatus): UiText = when (readStatus) {
    MetricReadStatus.NoShizuku -> UiText.Res(R.string.sensor_needs_shizuku)
    MetricReadStatus.PermissionDenied -> UiText.Res(R.string.sensor_restricted)
    MetricReadStatus.HardwareUnsupported,
    MetricReadStatus.EmptyOutput -> UiText.Res(R.string.sensor_unavailable)
    MetricReadStatus.ParseFailed -> UiText.Res(R.string.sensor_parse_failed)
    MetricReadStatus.Loading -> UiText.Res(R.string.sensor_waiting)
    else -> if (present && value > 0f) UiText.Raw(String.format(Locale.US, "%.1f°C", value))
    else UiText.Res(R.string.sensor_unavailable)
}

fun getBatteryDisplayValue(tempC: Float): UiText =
    if (tempC <= 0f) UiText.Res(R.string.sensor_unavailable) else UiText.Raw(String.format(Locale.US, "%.1f°C", tempC))

fun getTopProcessDisplayValue(name: String?, percent: Float, readStatus: MetricReadStatus): UiText = when (readStatus) {
    MetricReadStatus.NoShizuku -> UiText.Res(R.string.sensor_needs_shizuku)
    MetricReadStatus.PermissionDenied -> UiText.Res(R.string.sensor_restricted)
    MetricReadStatus.HardwareUnsupported,
    MetricReadStatus.EmptyOutput -> UiText.Res(R.string.sensor_unavailable)
    MetricReadStatus.ParseFailed -> UiText.Res(R.string.sensor_parse_failed)
    MetricReadStatus.Loading -> UiText.Res(R.string.sensor_waiting)
    MetricReadStatus.NoData -> UiText.Res(R.string.sensor_no_process)
    MetricReadStatus.Ok -> UiText.Raw(
        if (name != null) "$name (${String.format(Locale.US, "%.0f", percent)}%)" else "—"
    )
    else -> UiText.Raw("—")
}

/**
 * Returns a view of the newest samples within [windowSec] of the last one. Samples are ordered
 * by time, so a binary search finds the cut in O(log n) and no elements are copied.
 */
fun List<MetricsEngine.MetricsSnapshot>.lastWindow(windowSec: Int?): List<MetricsEngine.MetricsSnapshot> {
    if (windowSec == null || isEmpty()) return this
    val cutoffMs = last().timestampMs - windowSec * MS_PER_SEC
    var lo = 0
    var hi = size
    while (lo < hi) {
        val mid = (lo + hi) ushr 1
        if (this[mid].timestampMs < cutoffMs) lo = mid + 1 else hi = mid
    }
    return subList(lo, size)
}

private const val MS_PER_SEC = 1000L

/** Localized "%d s" and "%d min %02d s" patterns, resolved once per composition. */
@Immutable
data class DurationFormats(val seconds: String, val minutesSeconds: String)

@Composable
fun rememberDurationFormats(): DurationFormats {
    val seconds = stringResource(R.string.thermal_duration_sec)
    val minutesSeconds = stringResource(R.string.thermal_duration_min_sec)
    return remember(seconds, minutesSeconds) { DurationFormats(seconds, minutesSeconds) }
}

fun formatDurationMinSec(totalSec: Int, formats: DurationFormats): String {
    val safe = totalSec.coerceAtLeast(0)
    val mins = safe / 60
    return if (mins > 0) {
        String.format(Locale.getDefault(), formats.minutesSeconds, mins, safe % 60)
    } else {
        String.format(Locale.getDefault(), formats.seconds, safe)
    }
}

private data class ReadingCardStyle(val color: Color, val icon: ImageVector)

private fun styleForLabel(label: String): ReadingCardStyle = when (label) {
    "CPU" -> ReadingCardStyle(Color(0xFFF87171), Icons.Default.Memory)
    "GPU" -> ReadingCardStyle(Color(0xFF60A5FA), Icons.Default.Speed)
    "SKIN" -> ReadingCardStyle(Color(0xFFFBBF24), Icons.Default.Thermostat)
    "NPU" -> ReadingCardStyle(Color(0xFFA78BFA), Icons.Default.DeveloperBoard)
    "BATTERY" -> ReadingCardStyle(Color(0xFF34D399), Icons.Default.BatteryChargingFull)
    "JANK RATE" -> ReadingCardStyle(Color(0xFFFB7185), Icons.Default.Warning)
    "TOP PROCESS" -> ReadingCardStyle(Color(0xFF22D3EE), Icons.Default.Layers)
    else -> ReadingCardStyle(Color(0xFFF472B6), Icons.Default.LocalFireDepartment)
}

fun plateBgForLabel(label: String): Color = styleForLabel(label).color.copy(alpha = 0.14f)
fun plateBorderForLabel(label: String): Color = styleForLabel(label).color.copy(alpha = 0.28f)
fun iconColorForLabel(label: String): Color = styleForLabel(label).color
fun iconForLabel(label: String): ImageVector = styleForLabel(label).icon

/** Marks a sample as "no reading" so charts leave a gap instead of plotting zero. */
internal fun Float.orNoReading(): Float = if (this > 0f) this else Float.NaN

/** SoC temperature, falling back to the battery sensor on devices that expose no CPU sensor. */
internal fun MetricsState.socOrBatteryC(): Float = if (thermalCpuC > 0f) thermalCpuC else batteryTempC

/** Peak and average of the positive readings [selector] picks; (0, 0) when there are none. */
internal fun List<MetricsEngine.MetricsSnapshot>.peakAvg(selector: (MetricsState) -> Float): Pair<Float, Float> {
    var peak = 0f
    var sum = 0f
    var count = 0
    for (snapshot in this) {
        val value = selector(snapshot.state)
        if (value > 0f) {
            if (value > peak) peak = value
            sum += value
            count++
        }
    }
    return peak to if (count > 0) sum / count else 0f
}

/** Change since [earlier]; 0 unless both readings are valid, so a gap never shows as a swing. */
internal fun readingDelta(current: Float, earlier: Float?): Float =
    if (earlier != null && earlier > 0f && current > 0f) current - earlier else 0f
