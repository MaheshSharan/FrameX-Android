package com.framex.app.ui.screens.sessiondetail.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.framex.app.R
import com.framex.app.ui.theme.FrameXBorders
import com.framex.app.ui.theme.FrameXShapes
import com.framex.app.ui.theme.StatusEmerald
import kotlin.math.roundToInt

private val Amber = Color(0xFFF59E0B)
private val Red = Color(0xFFEF4444)
private val RingTrack = Color.White.copy(alpha = 0.08f)

/**
 * Average FPS as a ring against the display's refresh rate, with a one-line verdict and the two
 * numbers that explain it: the lowest FPS and the hottest SoC reading.
 */
@Composable
fun SessionHero(
    avgFps: Float,
    refreshRateHz: Int,
    minFps: String,
    peakTemp: String,
    modifier: Modifier = Modifier
) {
    val hasFps = avgFps > 0f
    val ratio = if (refreshRateHz > 0) (avgFps / refreshRateHz).coerceIn(0f, 1f) else 0f
    val tint = when {
        !hasFps -> Color(0xFF9E9E9E)
        ratio >= NEAR_RATIO -> StatusEmerald
        ratio >= PLAYABLE_RATIO -> Amber
        else -> Red
    }
    val verdict = when {
        !hasFps -> "\u2014"
        ratio >= NEAR_RATIO -> stringResource(R.string.session_verdict_near, refreshRateHz)
        ratio >= PLAYABLE_RATIO -> stringResource(R.string.session_verdict_below, refreshRateHz)
        else -> stringResource(R.string.session_verdict_low)
    }
    val avgText = if (avgFps > 0f) String.format(java.util.Locale.US, "%.1f", avgFps) else "\u2014"
    val avgLabel = stringResource(R.string.session_avg_fps)
    val detail = stringResource(R.string.session_hero_detail, minFps, peakTemp)

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = FrameXShapes.Card,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(FrameXBorders.ActiveBorderWidth, FrameXBorders.CardStroke)
    ) {
        Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(112.dp)
                    .clearAndSetSemantics { contentDescription = "$avgText $avgLabel" },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(112.dp)) {
                    val stroke = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(RingTrack, startAngle = -90f, sweepAngle = 360f, useCenter = false, style = stroke)
                    drawArc(tint, startAngle = -90f, sweepAngle = 360f * ratio, useCenter = false, style = stroke)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = avgText, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Text(text = avgLabel, color = Color(0xFF9E9E9E), fontSize = 11.sp)
                }
            }
            Spacer(modifier = Modifier.width(18.dp))
            Column {
                Text(text = verdict, color = tint, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.size(4.dp))
                Text(text = detail, color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
    }
}

/** Ring share at or above which the average counts as "near" the refresh rate. */
private const val NEAR_RATIO = 0.9f

/** Ring share at or above which the session still counts as playable. */
private const val PLAYABLE_RATIO = 0.6f

internal fun Float.oneDecimal(): String = if (this > 0f) ((this * 10).roundToInt() / 10f).toString() else "\u2014"
