package com.framex.app.ui.seasonal

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.framex.app.ui.theme.FrameXMotion
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private class SnowFlake(
    var x: Float,
    var y: Float,
    val radiusDp: Float,
    val speedPerSec: Float,
    val driftAmp: Float,
    val driftFreq: Float,
    val phase: Float,
    val alpha: Float
)

/**
 * Lightweight, allocation-free snowfall background overlay.
 * Pauses automatically when [LocalSeasonalActive] is false, off-screen, or Reduce Motion is enabled.
 */
@Composable
fun SnowfallOverlay(
    modifier: Modifier = Modifier,
    flakeCount: Int = 26
) {
    if (!LocalSeasonalActive.current) return

    val reduceMotion = FrameXMotion.rememberReduceMotion()
    val flakes = remember(flakeCount) {
        val rng = Random(20261225)
        Array(flakeCount) {
            SnowFlake(
                x = rng.nextFloat(),
                y = rng.nextFloat(),
                radiusDp = 1.1f + rng.nextFloat() * 1.7f,
                speedPerSec = 0.035f + rng.nextFloat() * 0.055f,
                driftAmp = 0.008f + rng.nextFloat() * 0.015f,
                driftFreq = 0.6f + rng.nextFloat() * 0.9f,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                alpha = 0.22f + rng.nextFloat() * 0.42f
            )
        }
    }

    var frameClockNanos by remember { mutableLongStateOf(0L) }
    LaunchedEffect(reduceMotion, flakes) {
        if (reduceMotion) return@LaunchedEffect
        var lastNanos = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - lastNanos).coerceIn(0L, 50_000_000L)) / 1_000_000_000f
            lastNanos = now
            val tSec = now / 1_000_000_000f
            for (flake in flakes) {
                flake.y += flake.speedPerSec * dt
                if (flake.y > 1.04f) flake.y = -0.04f
                flake.x = (flake.x + sin(tSec * flake.driftFreq + flake.phase) * flake.driftAmp * dt)
                    .let { if (it < -0.03f) 1.03f else if (it > 1.03f) -0.03f else it }
            }
            frameClockNanos = now
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        // Read frameClockNanos inside draw scope so only Canvas invalidates, never parent composables.
        @Suppress("UNUSED_EXPRESSION")
        frameClockNanos
        val w = size.width
        val h = size.height
        for (flake in flakes) {
            drawCircle(
                color = Color.White.copy(alpha = flake.alpha),
                radius = flake.radiusDp * density,
                center = Offset(flake.x * w, flake.y * h)
            )
        }
    }
}
