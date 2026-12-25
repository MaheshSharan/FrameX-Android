package com.framex.app.ui.screens.performance.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.framex.app.ui.theme.FrameXMotion
import com.framex.app.ui.theme.MemoryViolet
import com.framex.app.ui.theme.MemoryVioletDeep
import java.util.Locale
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

private const val WAVE_MS = 4_000
private const val FULL_TURN = (2 * PI).toFloat()

/** Memory as a tank: the surface is what is in use, and each mark on the wall is one gigabyte. */
@Composable
fun RamTankCard(usedGb: Float, totalGb: Float, modifier: Modifier = Modifier) {
    val hasReading = totalGb > 0f
    val share = if (hasReading) (usedGb / totalGb).coerceIn(0f, 1f) else 0f
    val level = animateFloatAsState(targetValue = share, animationSpec = tween(700), label = "ramLevel")

    LiveCard(modifier) {
        Tank(level, totalGb.roundToInt(), Modifier.matchParentSize())
        LiveCardLabel("RAM", Modifier.align(Alignment.TopStart).padding(LiveCardPadding))
        Text(
            text = if (hasReading) "${(share * 100).roundToInt()}%" else NO_READING,
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = Color.White,
            modifier = Modifier.align(Alignment.TopEnd).padding(horizontal = LiveCardPadding, vertical = 10.dp)
        )
        if (hasReading) {
            Column(Modifier.align(Alignment.BottomStart).padding(horizontal = LiveCardPadding, vertical = 10.dp)) {
                Text(
                    text = String.format(Locale.US, "%.1f", usedGb),
                    style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                    color = Color.White
                )
                Text(
                    text = String.format(Locale.US, "/ %.0f GB", totalGb),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        }
    }
}

/** [level] is passed as state so moving water redraws the canvas without recomposing the card. */
@Composable
private fun Tank(level: State<Float>, gigabytes: Int, modifier: Modifier) {
    val phase = rememberWavePhase()
    val surface = remember { Path() }
    Canvas(modifier) {
        if (level.value > 0f) {
            drawWater(surface, level.value, phase.value, offset = -5.dp.toPx(), color = MemoryViolet.copy(alpha = 0.35f))
            drawWater(surface, level.value, -phase.value + 1f, offset = 2.dp.toPx(), color = MemoryVioletDeep)
        }
        drawGigabyteMarks(gigabytes)
    }
}

/** Runs only while the card is on screen, and stays still when animations are turned off. */
@Composable
private fun rememberWavePhase(): State<Float> {
    if (FrameXMotion.rememberReduceMotion()) return remember { mutableFloatStateOf(0f) }
    return rememberInfiniteTransition(label = "ramWave").animateFloat(
        initialValue = 0f,
        targetValue = FULL_TURN,
        animationSpec = infiniteRepeatable(tween(WAVE_MS, easing = LinearEasing)),
        label = "ramWavePhase"
    )
}

/** Room above a full tank for the label row. */
private val HeadRoom = 42.dp

private fun DrawScope.heightOf(level: Float): Float = size.height - (size.height - HeadRoom.toPx()) * level

private fun DrawScope.drawWater(path: Path, level: Float, phase: Float, offset: Float, color: Color) {
    val top = heightOf(level) + offset
    val swell = 4.dp.toPx()
    val step = 4.dp.toPx()
    path.rewind()
    path.moveTo(0f, size.height)
    var x = 0f
    while (x < size.width + step) {
        path.lineTo(x, top + sin(x / size.width * FULL_TURN + phase) * swell)
        x += step
    }
    path.lineTo(size.width + step, size.height)
    path.close()
    drawPath(path, color)
}

private fun DrawScope.drawGigabyteMarks(gigabytes: Int) {
    for (gigabyte in 1 until gigabytes) {
        val length = (if (gigabyte % 2 == 0) 11.dp else 6.dp).toPx()
        val x = if (layoutDirection == LayoutDirection.Rtl) 0f else size.width - length
        val y = heightOf(gigabyte / gigabytes.toFloat())
        drawRect(Color.White.copy(alpha = 0.45f), Offset(x, y), Size(length, 1.dp.toPx()))
    }
}
