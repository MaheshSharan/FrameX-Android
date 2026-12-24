package com.framex.app.ui.screens.performance.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.framex.app.R
import com.framex.app.ui.theme.FrameXSpacing
import com.framex.app.ui.theme.StatusEmerald
import com.framex.app.ui.theme.StatusRed
import java.util.Locale
import kotlin.math.roundToInt

private const val IDLE_FPS_CEILING = 5
private const val NO_READING = "\u2014"

/** Live CPU, memory and frame time. Every number and bar comes from a real reading. */
@Composable
fun SystemHealthGaugesSection(
    ramPercentage: Float,
    cpuPercentage: Float?,
    ramUsedGb: Float,
    ramTotalGb: Float,
    fps: Int = 0,
    modifier: Modifier = Modifier
) {
    // A screen that hardly redraws, FrameX's own for one, reports a few frames per second. That is
    // not the frame time of anything being played, so no reading is shown for it.
    val hasFrameReading = fps > IDLE_FPS_CEILING
    val frameTimeMs = if (hasFrameReading) 1000f / fps.toFloat() else 0f
    val frameTimeText = when {
        !hasFrameReading -> NO_READING
        frameTimeMs < 10f -> String.format(Locale.US, "%.1f ms", frameTimeMs)
        else -> "${frameTimeMs.roundToInt()} ms"
    }
    val ramText = String.format(Locale.US, "%.1f GB", ramUsedGb)
    val ramTotalText = String.format(Locale.US, "/ %.0f GB", ramTotalGb)

    Column(modifier = modifier.padding(horizontal = FrameXSpacing.XLarge)) {
        Text(
            text = stringResource(R.string.perf_live_performance),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            modifier = Modifier.padding(bottom = 12.dp, start = 4.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ReadingTile(
                label = "CPU",
                value = cpuPercentage?.let { "${it.toInt()}%" } ?: NO_READING,
                fraction = cpuPercentage?.div(100f),
                accent = StatusRed,
                modifier = Modifier.weight(1f)
            )
            ReadingTile(
                label = "RAM",
                value = ramText,
                detail = ramTotalText,
                fraction = ramPercentage / 100f,
                accent = StatusEmerald,
                modifier = Modifier.weight(1f)
            )
            ReadingTile(
                label = stringResource(R.string.perf_frame_time_title),
                value = frameTimeText,
                detail = if (hasFrameReading) stringResource(R.string.perf_approx_fps, fps) else null,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ReadingTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    fraction: Float? = null,
    detail: String? = null,
    accent: Color = StatusEmerald
) {
    Column(
        modifier = modifier
            .semantics(mergeDescendants = true) {}
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF0F1015))
            .border(1.dp, Color.White.copy(alpha = 0.05f), RoundedCornerShape(16.dp))
            .padding(12.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = Color.Gray, maxLines = 1)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (fraction != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.08f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .background(accent)
                )
            }
        }
        if (detail != null || fraction == null) {
            Text(text = detail ?: NO_READING, style = MaterialTheme.typography.labelSmall, color = Color.Gray)
        }
    }
}
