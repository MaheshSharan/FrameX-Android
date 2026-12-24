package com.framex.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.semantics.Role

/**
 * A click with no grey highlight, for the headers that open and close a section. The moving
 * chevron is their feedback.
 */
fun Modifier.quietClickable(onClickLabel: String? = null, onClick: () -> Unit): Modifier = composed {
    clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClickLabel = onClickLabel,
        role = Role.Button,
        onClick = onClick
    )
}
