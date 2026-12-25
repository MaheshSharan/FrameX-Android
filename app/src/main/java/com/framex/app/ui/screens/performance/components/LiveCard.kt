package com.framex.app.ui.screens.performance.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.framex.app.ui.theme.FrameXBorders
import com.framex.app.ui.theme.FrameXShapes

internal const val NO_READING = "\u2014"
internal val LiveCardPadding = 14.dp

/** The shell the CPU, RAM and FPS cards share, so only their drawings differ. */
@Composable
internal fun LiveCard(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier = modifier
            .clip(FrameXShapes.Card)
            .background(Color(0xFF0F1015))
            .border(1.dp, FrameXBorders.CardStroke, FrameXShapes.Card)
            .semantics(mergeDescendants = true) {},
        content = content
    )
}

@Composable
internal fun LiveCardLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = Color(0xFFB0B0B0),
        maxLines = 1,
        modifier = modifier
    )
}
