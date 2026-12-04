package com.framex.app.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.framex.app.R

/** Corner radius shared by the overlay's clip, background and border so they always line up. */
val OVERLAY_CORNER_RADIUS: Dp = 8.dp

/**
 * Overlay container backgrounds. The saved setting is the ordinal, so new entries go at the end.
 */
enum class BackgroundOption(val color: Color, @StringRes val labelRes: Int) {
    BLACK(Color.Black, R.string.appearance_bg_black),
    NAVY(Color(0xFF0D1117), R.string.appearance_bg_navy),
    CHARCOAL(Color(0xFF1C1C1E), R.string.appearance_bg_charcoal),
    CLEAR(Color.Transparent, R.string.appearance_bg_clear);

    companion object {
        fun fromIndex(index: Int): BackgroundOption = entries.getOrElse(index) { BLACK }
    }
}

/** Which colour a border is drawn in. */
enum class BorderTint { ACCENT, WHITE }

/**
 * Overlay container borders, each defined by how it is drawn so the Appearance preview and the
 * real overlay can never disagree. The saved setting is the ordinal, so new entries go at the end.
 *
 * Ghost is the only dashed style on purpose: a faint solid line is easy to mistake for Subtle
 * or for no border at all, especially on a dark container.
 */
enum class BorderStyleOption(
    @StringRes val labelRes: Int,
    val strokeWidth: Dp,
    val alpha: Float,
    val tint: BorderTint,
    val dashed: Boolean
) {
    ACCENT(R.string.appearance_border_accent, 1.dp, 1f, BorderTint.ACCENT, dashed = false),
    NONE(R.string.appearance_border_none, 0.dp, 0f, BorderTint.WHITE, dashed = false),
    SUBTLE(R.string.appearance_border_subtle, 1.dp, 0.2f, BorderTint.WHITE, dashed = false),
    GHOST(R.string.appearance_border_ghost, 1.dp, 0.35f, BorderTint.WHITE, dashed = true);

    /** The stroke colour, or null when this style draws nothing. */
    fun color(accent: Color): Color? {
        if (strokeWidth == 0.dp) return null
        val base = if (tint == BorderTint.ACCENT) accent else Color.White
        return base.copy(alpha = alpha)
    }

    companion object {
        fun fromIndex(index: Int): BorderStyleOption = entries.getOrElse(index) { ACCENT }
    }
}

private val GHOST_DASH_ON = 6.dp
private val GHOST_DASH_OFF = 4.dp

/**
 * Draws [style] around the overlay container. Solid styles use the stock border; the dashed one
 * is drawn from a cached stroke so no path effect is allocated per frame.
 */
fun Modifier.overlayBorder(style: BorderStyleOption, accent: Color): Modifier {
    val color = style.color(accent) ?: return this
    return if (style.dashed) {
        this.dashedBorder(style.strokeWidth, color)
    } else {
        this.border(style.strokeWidth, color, RoundedCornerShape(OVERLAY_CORNER_RADIUS))
    }
}

private fun Modifier.dashedBorder(width: Dp, color: Color): Modifier = drawWithCache {
    val strokeWidthPx = width.toPx()
    val stroke = Stroke(
        width = strokeWidthPx,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(GHOST_DASH_ON.toPx(), GHOST_DASH_OFF.toPx()))
    )
    // The stroke is centred on its path, so inset by half its width to stay inside the bounds.
    val inset = strokeWidthPx / 2f
    val radius = CornerRadius((OVERLAY_CORNER_RADIUS.toPx() - inset).coerceAtLeast(0f))
    onDrawBehind {
        drawRoundRect(
            color = color,
            topLeft = Offset(inset, inset),
            size = Size(size.width - strokeWidthPx, size.height - strokeWidthPx),
            cornerRadius = radius,
            style = stroke
        )
    }
}
