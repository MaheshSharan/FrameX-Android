package com.framex.app.gaming

import androidx.compose.runtime.Immutable

/** An installed app as listed in the whitelist sections. */
@Immutable
data class AppInfo(
    val packageName: String,
    val label: String,
    val isGame: Boolean = false
)
