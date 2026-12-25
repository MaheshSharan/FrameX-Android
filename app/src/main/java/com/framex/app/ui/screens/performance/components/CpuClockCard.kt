package com.framex.app.ui.screens.performance.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.framex.app.R
import com.framex.app.ui.screens.performance.CpuMinute
import com.framex.app.ui.screens.performance.SECONDS_PER_MINUTE
import com.framex.app.ui.theme.FrameXMotion

private const val DEGREES_PER_SECOND = 360f / SECONDS_PER_MINUTE
private const val TICK_MS = 350
private const val OLDEST_ALPHA = 0.4f
private const val UNLIT_ALPHA = 0.22f

/** Length of a spoke the hand has never reached, so the ring looks whole from the start. */
private const val UNLIT_LOAD = 45f

/** Share of the dial radius where the spokes start; the figure sits inside it. */
private const val INNER_SHARE = 0.56f

/**
 * A minute is a dial: the hand passes one mark a second and lights a spoke as long as the load.
 * The whole ring is always there; spokes the hand has not reached in this run stay unlit.
 */
@Composable
fun CpuClockCard(minute: CpuMinute, modifier: Modifier = Modifier) {
    LiveCard(modifier) {
        Dial(minute, Modifier.matchParentSize().padding(12.dp))
        Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = minute.latest?.let { "$it%" } ?: NO_READING,
                // Sized with the dial, not the font setting, so it always fits inside the ring.
                fontSize = with(LocalDensity.current) { 18.dp.toSp() },
                lineHeight = with(LocalDensity.current) { 20.dp.toSp() },
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1
            )
            Text(
                text = "CPU",
                fontSize = with(LocalDensity.current) { 11.dp.toSp() },
                lineHeight = with(LocalDensity.current) { 13.dp.toSp() },
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFFB0B0B0),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun Dial(minute: CpuMinute, modifier: Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val reduceMotion = FrameXMotion.rememberReduceMotion()
    // Read only while drawing, so a tick costs redraws and never recompositions.
    val tick = remember(minute, reduceMotion) { Animatable(if (reduceMotion) 1f else 0f) }
    // Moves the hand on to the newest mark, then leaves it still until the next second.
    LaunchedEffect(tick) { tick.animateTo(1f, tween(TICK_MS, easing = FrameXMotion.StandardEasing)) }
    val recent = remember(minute) { minute.loads.filterIndexed { slot, _ -> minute.isLit(slot) }.filterNotNull() }
    val description = stringResource(R.string.cd_load_trace, recent.minOrNull() ?: 0, recent.maxOrNull() ?: 0)

    Canvas(modifier.semantics { contentDescription = description }) {
        val radius = size.minDimension / 2f
        for (slot in 0 until SECONDS_PER_MINUTE) {
            val age = minute.ageOf(slot)
            val resting = minute.loads[slot]?.toFloat() ?: UNLIT_LOAD
            rotate(slot * DEGREES_PER_SECOND) {
                if (minute.isLit(slot)) {
                    val fade = 1f - age / (SECONDS_PER_MINUTE - 1f) * (1f - OLDEST_ALPHA)
                    // The newest spoke brightens with the hand instead of popping in.
                    val alpha = if (age == 0) UNLIT_ALPHA + (fade - UNLIT_ALPHA) * tick.value else fade
                    drawSpoke(radius, resting, accent, alpha)
                    drawSecondMark(radius, alpha)
                } else {
                    drawSpoke(radius, resting, accent, UNLIT_ALPHA)
                    drawSecondMark(radius, UNLIT_ALPHA)
                }
            }
        }
        if (minute.litCount > 0) {
            rotate((minute.newestSlot - 1 + tick.value) * DEGREES_PER_SECOND) { drawHand(radius) }
        }
    }
}

private fun DrawScope.drawSpoke(radius: Float, load: Float, color: Color, alpha: Float) {
    val width = 2.6.dp.toPx()
    val start = radius * INNER_SHARE
    val length = ((radius - start) * load / 100f).coerceAtLeast(width)
    drawRoundRect(
        color = color,
        topLeft = Offset(center.x - width / 2f, center.y - start - length),
        size = Size(width, length),
        cornerRadius = CornerRadius(width / 2f),
        alpha = alpha
    )
}

/** The fixed inner ring of the dial, one mark per second. */
private fun DrawScope.drawSecondMark(radius: Float, alpha: Float) {
    val width = 2.dp.toPx()
    val length = 6.dp.toPx()
    drawRoundRect(
        color = Color.White,
        topLeft = Offset(center.x - width / 2f, center.y - radius * INNER_SHARE + 3.dp.toPx()),
        size = Size(width, length),
        cornerRadius = CornerRadius(width / 2f),
        alpha = alpha * 0.7f
    )
}

private fun DrawScope.drawHand(radius: Float) {
    drawLine(
        color = Color.White,
        start = Offset(center.x, center.y - radius * INNER_SHARE + 9.dp.toPx()),
        end = Offset(center.x, center.y - radius),
        strokeWidth = 1.5.dp.toPx(),
        cap = StrokeCap.Round
    )
}
