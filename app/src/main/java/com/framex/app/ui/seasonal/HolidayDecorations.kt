package com.framex.app.ui.seasonal

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.framex.app.ui.theme.FrameXMotion
import kotlin.math.PI
import kotlin.math.sin

private val BULB_COLORS = listOf(
    Color(0xFFFF3D57), // Crimson
    Color(0xFFFFC93C), // Gold
    Color(0xFF4FE07F), // Pine green
    Color(0xFF45A8FF)  // Ice blue
)

private val WIRE_COLOR = Color(0xFF1F3B2E)

/**
 * Curved evergreen wire with alternating glowing holiday bulbs, matching Cineby's header garland.
 */
@Composable
fun HolidayLightsBar(
    modifier: Modifier = Modifier,
    bulbCount: Int = 14
) {
    if (!LocalSeasonalActive.current) return

    val reduceMotion = FrameXMotion.rememberReduceMotion()
    val phase = if (reduceMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "holidayLights")
        val animated by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2_400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "bulbPhase"
        )
        animated
    }

    val wirePath = remember { Path() }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(18.dp)
    ) {
        val w = size.width
        val swags = 4
        val swagW = w / swags
        val dipPx = 7.dp.toPx()
        val topY = 1.dp.toPx()

        wirePath.reset()
        wirePath.moveTo(0f, topY)
        for (s in 0 until swags) {
            val startX = s * swagW
            val midX = startX + swagW * 0.5f
            val endX = startX + swagW
            wirePath.quadraticBezierTo(midX, topY + dipPx * 2f, endX, topY)
        }
        drawPath(
            path = wirePath,
            color = WIRE_COLOR,
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        )

        val step = w / (bulbCount + 1)
        val bulbRadius = 3.0.dp.toPx()
        val haloRadius = 8.5.dp.toPx()
        for (i in 0 until bulbCount) {
            val x = step * (i + 1)
            val local = ((x % swagW) / swagW).coerceIn(0f, 1f)
            val wireY = topY + 4f * local * (1f - local) * dipPx
            val bulbY = wireY + bulbRadius * 1.35f

            val color = BULB_COLORS[i % BULB_COLORS.size]
            val pulse = if (reduceMotion) 0.85f else 0.50f + 0.50f * sin(phase + i * 1.15f)
            val center = Offset(x, bulbY)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color.copy(alpha = 0.42f * pulse), Color.Transparent),
                    center = center,
                    radius = haloRadius
                ),
                radius = haloRadius,
                center = center
            )
            drawRect(
                color = WIRE_COLOR,
                topLeft = Offset(x - 1.5.dp.toPx(), wireY),
                size = Size(3.dp.toPx(), 2.4.dp.toPx())
            )
            drawCircle(
                color = color.copy(alpha = 0.55f + 0.45f * pulse),
                radius = bulbRadius,
                center = center
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.45f * pulse),
                radius = bulbRadius * 0.42f,
                center = Offset(x - bulbRadius * 0.25f, bulbY - bulbRadius * 0.25f)
            )
        }
    }
}
