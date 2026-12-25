package com.framex.app.ui.screens.performance.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
private const val OLDEST_ALPHA = 0.16f

/** Share of the dial radius where the spokes start; the figure sits inside it. */
private const val INNER_SHARE = 0.56f

/**
 * A minute is a dial: the hand passes one mark a second and writes the load there as a spoke, so
 * a full turn is the last sixty seconds and the oldest marks fade just ahead of the hand.
 */
@Composable
fun CpuClockCard(minute: CpuMinute, modifier: Modifier = Modifier) {
    val latest = minute.loads.lastOrNull()
    LiveCard(modifier) {
        LiveCardLabel("CPU", Modifier.align(Alignment.TopStart).padding(LiveCardPadding))
        Box(
            modifier = Modifier.align(Alignment.Center).padding(top = 14.dp).size(122.dp),
            contentAlignment = Alignment.Center
        ) {
            Dial(minute, Modifier.matchParentSize())
            Text(
                text = latest?.let { "$it%" } ?: NO_READING,
                // Sized with the dial, not the font setting, so it always fits inside the ring.
                fontSize = with(LocalDensity.current) { 19.dp.toSp() },
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = Color.White,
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
    val description = stringResource(R.string.cd_load_trace, minute.loads.minOrNull() ?: 0, minute.loads.maxOrNull() ?: 0)

    Canvas(modifier.semantics { contentDescription = description }) {
        val radius = size.minDimension / 2f
        for (slot in 0 until SECONDS_PER_MINUTE) {
            val load = minute.loadAt(slot)
            val age = minute.ageOf(slot)
            val growth = if (age == 0) tick.value else 1f
            val alpha = 1f - age / (SECONDS_PER_MINUTE - 1f) * (1f - OLDEST_ALPHA)
            rotate(slot * DEGREES_PER_SECOND) {
                if (load == null) drawMark(radius) else drawSpoke(radius, load * growth, accent, alpha)
            }
        }
        if (minute.loads.isNotEmpty()) {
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

/** A second the hand has not reached yet. */
private fun DrawScope.drawMark(radius: Float) {
    val width = 2.dp.toPx()
    drawCircle(Color.White.copy(alpha = 0.14f), width / 2f, Offset(center.x, center.y - radius * INNER_SHARE - width / 2f))
}

private fun DrawScope.drawHand(radius: Float) {
    drawLine(
        color = Color.White,
        start = Offset(center.x, center.y - radius * INNER_SHARE + 5.dp.toPx()),
        end = Offset(center.x, center.y - radius),
        strokeWidth = 1.5.dp.toPx(),
        cap = StrokeCap.Round
    )
}
