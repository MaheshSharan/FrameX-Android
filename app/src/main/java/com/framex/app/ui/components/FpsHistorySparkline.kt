package com.framex.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** Compact live FPS sparkline rendered inside Expanded overlay mode without per-frame Path allocations. */
@Composable
fun FpsHistorySparkline(
    values: List<Int>,
    modifier: Modifier = Modifier
) {
    val linePath = remember { Path() }
    val fillPath = remember { Path() }

    Canvas(modifier = modifier) {
        val count = minOf(values.size, MAX_SPARKLINE_SAMPLES)
        if (count < 2 || size.width <= 0f || size.height <= 0f) return@Canvas

        val startIndex = values.size - count
        var minValue = Int.MAX_VALUE
        var maxValue = Int.MIN_VALUE
        for (i in startIndex until values.size) {
            val v = values[i]
            if (v < minValue) minValue = v
            if (v > maxValue) maxValue = v
        }
        val minF = minValue.coerceAtLeast(0).toFloat()
        val maxF = maxValue.toFloat().coerceAtLeast(minF + 1f)
        val range = (maxF - minF).coerceAtLeast(1f)
        val pad = 3.dp.toPx()
        val chartHeight = size.height - pad * 2f

        linePath.reset()
        fillPath.reset()
        var lastX = 0f
        var lastY = 0f
        for (offset in 0 until count) {
            val x = size.width * offset / (count - 1).toFloat()
            val normalized = ((values[startIndex + offset] - minF) / range).coerceIn(0f, 1f)
            val y = size.height - pad - normalized * chartHeight
            if (offset == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
            lastX = x
            lastY = y
        }
        fillPath.lineTo(lastX, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                listOf(Color(0xFF67E8F9).copy(alpha = 0.24f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            brush = Brush.horizontalGradient(
                listOf(Color(0xFF38BDF8), Color(0xFF6EE7B7))
            ),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
        val last = Offset(lastX, lastY)
        drawCircle(Color(0xFF6EE7B7), radius = 3.dp.toPx(), center = last)
        drawCircle(Color.White.copy(alpha = 0.9f), radius = 1.2.dp.toPx(), center = last)
    }
}

private const val MAX_SPARKLINE_SAMPLES = 36
