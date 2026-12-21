package com.framex.app.ui.components

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource

/**
 * Text a ViewModel can produce without a Context. A string resource is resolved when it is
 * drawn, so it follows the language the person has chosen; [Raw] carries text that has no
 * resource, such as a message from the system.
 */
sealed interface UiText {
    data class Res(@StringRes val id: Int, val args: List<Any> = emptyList()) : UiText
    data class Plural(@PluralsRes val id: Int, val quantity: Int, val args: List<Any> = emptyList()) : UiText
    data class Raw(val value: String) : UiText
}

@Composable
fun UiText.asString(): String = when (this) {
    is UiText.Res -> stringResource(id, *args.toTypedArray())
    is UiText.Plural -> LocalContext.current.resources.getQuantityString(id, quantity, *args.toTypedArray())
    is UiText.Raw -> value
}
