package com.framex.app.ui.screens.performance.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.framex.app.R
import com.framex.app.ui.screens.performance.LOAD_HISTORY_SECONDS
import com.framex.app.ui.screens.performance.LoadSample
import com.framex.app.ui.theme.FrameXMotion

private const val SLIDE_MS = 350
private const val COLUMN_SHARE = 0.62f
private const val OLDEST_ALPHA = 0.22f
private const val UNSELECTED_ALPHA = 0.3f
private val MemoryColor = Color(0xFFDDE3EA)

/**
 * The last minute as one column per second, newest on the right: processor load rises from the
 * centre line and memory in use hangs below it. Sliding a finger across picks a second, reported
 * through [onSelect] as seconds ago, or null when the finger lifts.
 */
@Composable
fun LoadTrace(
    samples: List<LoadSample>,
    selectedSecondsAgo: Int?,
    onSelect: (Int?) -> Unit,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val reduceMotion = FrameXMotion.rememberReduceMotion()
    // Read only while drawing, so the slide costs redraws and never recompositions.
    val slide = remember(samples, reduceMotion) { Animatable(if (reduceMotion) 1f else 0f) }
    // Moves the trace one column to the left each time a second is added.
    LaunchedEffect(slide) { slide.animateTo(1f, tween(SLIDE_MS, easing = FrameXMotion.StandardEasing)) }

    val sampleCount by rememberUpdatedState(samples.size)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val cpuReadings = remember(samples) { samples.mapNotNull { it.cpuPercent } }
    val description = stringResource(
        R.string.cd_load_trace,
        cpuReadings.minOrNull() ?: 0,
        cpuReadings.maxOrNull() ?: 0
    )

    Canvas(
        modifier = modifier
            .clipToBounds()
            .semantics { contentDescription = description }
            .pointerInput(Unit) {
                val pick = { x: Float ->
                    if (sampleCount > 0) {
                        val step = size.width / LOAD_HISTORY_SECONDS.toFloat()
                        currentOnSelect(((size.width - x) / step).toInt().coerceIn(0, sampleCount - 1))
                    }
                }
                detectHorizontalDragGestures(
                    onDragStart = { pick(it.x) },
                    onDragEnd = { currentOnSelect(null) },
                    onDragCancel = { currentOnSelect(null) },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        pick(change.position.x)
                    }
                )
            }
    ) {
        val step = size.width / LOAD_HISTORY_SECONDS
        val slideOffset = if (selectedSecondsAgo == null) step * (1f - slide.value) else 0f
        drawEmptySeconds(step)
        samples.asReversed().forEachIndexed { secondsAgo, sample ->
            val age = secondsAgo / (LOAD_HISTORY_SECONDS - 1f)
            val alpha = when (selectedSecondsAgo) {
                null -> 1f - age * (1f - OLDEST_ALPHA)
                secondsAgo -> 1f
                else -> UNSELECTED_ALPHA
            }
            val left = size.width - step * (secondsAgo + 1) + slideOffset
            drawSecond(sample, left, step * COLUMN_SHARE, accent, alpha)
        }
    }
}

/** Faint marks on the centre line, so the first minute reads as filling up, not as broken. */
private fun DrawScope.drawEmptySeconds(step: Float) {
    val mark = 1.5.dp.toPx()
    for (index in 0 until LOAD_HISTORY_SECONDS) {
        drawRect(
            color = Color.White.copy(alpha = 0.14f),
            topLeft = Offset(index * step, center.y - mark / 2f),
            size = Size(step * COLUMN_SHARE, mark)
        )
    }
}

private fun DrawScope.drawSecond(sample: LoadSample, left: Float, width: Float, accent: Color, alpha: Float) {
    val gap = 2.dp.toPx()
    val reach = size.height / 2f - gap
    val shortest = 2.dp.toPx()
    val corner = CornerRadius(width / 2f)
    sample.cpuPercent?.let { percent ->
        val height = (reach * percent / 100f).coerceIn(shortest, reach)
        drawRoundRect(accent, Offset(left, center.y - gap - height), Size(width, height), corner, alpha = alpha)
    }
    sample.ramPercent?.let { percent ->
        val height = (reach * percent / 100f).coerceIn(shortest, reach)
        drawRoundRect(MemoryColor, Offset(left, center.y + gap), Size(width, height), corner, alpha = alpha * 0.7f)
    }
}
