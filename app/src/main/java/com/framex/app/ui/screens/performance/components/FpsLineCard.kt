package com.framex.app.ui.screens.performance.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.framex.app.R
import com.framex.app.ui.theme.FrameXMotion
import com.framex.app.ui.theme.StatusEmerald
import java.util.Locale
import kotlin.math.roundToInt

private const val IDLE_FPS_CEILING = 5
private const val SLIDE_MS = 350
private const val STALE_ALPHA = 0.45f
private const val HEAD_ROOM = 1.1f

/** The rates worth a guide line, chosen from the fastest reading so slow phones fill the chart. */
internal fun fpsGuides(history: List<Int>): List<Int> {
    val fastest = history.maxOrNull() ?: 0
    return when {
        fastest <= 66 -> listOf(30, 60)
        fastest <= 96 -> listOf(60, 90)
        fastest <= 126 -> listOf(60, 120)
        else -> listOf(60, 144)
    }
}

/** The last minute of frame rate, with the current rate and its frame time beside it. */
@Composable
fun FpsLineCard(fps: Int, isStale: Boolean, history: List<Int>, modifier: Modifier = Modifier) {
    // FrameX's own screen hardly redraws, so a few frames a second is not a rate to show.
    val hasReading = fps > IDLE_FPS_CEILING
    LiveCard(modifier) {
        Row(Modifier.fillMaxWidth().fillMaxHeight().padding(LiveCardPadding)) {
            Column(
                modifier = Modifier.fillMaxHeight().widthIn(min = 72.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                LiveCardLabel("FPS")
                Text(
                    text = if (hasReading) "$fps" else NO_READING,
                    style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"),
                    color = Color.White,
                    maxLines = 1,
                    modifier = Modifier.alpha(if (isStale) STALE_ALPHA else 1f)
                )
                LiveCardLabel(if (hasReading) frameTimeText(fps) else NO_READING)
            }
            FpsLine(history, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

private fun frameTimeText(fps: Int): String {
    val milliseconds = 1000f / fps
    return if (milliseconds < 10f) String.format(Locale.US, "%.1f ms", milliseconds) else "${milliseconds.roundToInt()} ms"
}

@Composable
private fun FpsLine(history: List<Int>, modifier: Modifier) {
    val reduceMotion = FrameXMotion.rememberReduceMotion()
    // Read only while drawing, so the slide costs redraws and never recompositions.
    val slide = remember(history, reduceMotion) { Animatable(if (reduceMotion) 1f else 0f) }
    // Moves the line one reading to the left each time a new one arrives.
    LaunchedEffect(slide) { slide.animateTo(1f, tween(SLIDE_MS, easing = FrameXMotion.StandardEasing)) }

    val guides = remember(history) { fpsGuides(history) }
    val measurer = rememberTextMeasurer()
    val guideStyle = MaterialTheme.typography.labelSmall.copy(color = Color(0xFF9E9E9E))
    val line = remember { Path() }
    val fill = remember { Path() }
    val description = stringResource(R.string.cd_sparkline_chart)

    Canvas(modifier.semantics { contentDescription = description }) {
        val ceiling = guides.last() * HEAD_ROOM
        val left = 30.dp.toPx()
        guides.forEach { drawGuide(it, ceiling, left, measurer, guideStyle) }
        if (history.size < 2) return@Canvas

        val step = (size.width - left) / (history.size - 1)
        val shift = step * (1f - slide.value)
        line.rewind()
        history.forEachIndexed { index, value ->
            val x = left + step * index + shift
            val y = yOf(value, ceiling)
            if (index == 0) {
                line.moveTo(x, y)
            } else {
                val middle = x - step / 2f
                line.cubicTo(middle, yOf(history[index - 1], ceiling), middle, y, x, y)
            }
        }
        fill.rewind()
        fill.addPath(line)
        fill.lineTo(left + step * (history.size - 1) + shift, size.height)
        fill.lineTo(left + shift, size.height)
        fill.close()
        clipRect(left = left) {
            drawPath(fill, StatusEmerald.copy(alpha = 0.16f))
            drawPath(line, StatusEmerald, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

private fun DrawScope.yOf(fps: Int, ceiling: Float): Float {
    val inset = 2.dp.toPx()
    return size.height - inset - (size.height - inset * 2f) * (fps / ceiling).coerceIn(0f, 1f)
}

private fun DrawScope.drawGuide(fps: Int, ceiling: Float, left: Float, measurer: TextMeasurer, style: TextStyle) {
    val y = yOf(fps, ceiling)
    val dash = 2.dp.toPx()
    drawLine(
        color = Color.White.copy(alpha = 0.22f),
        start = Offset(left, y),
        end = Offset(size.width, y),
        strokeWidth = 1.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash * 2.5f))
    )
    val text = measurer.measure("$fps", style)
    drawText(text, topLeft = Offset(left - 6.dp.toPx() - text.size.width, y - text.size.height / 2f))
}
