package com.framex.app.ui.screens.thermal

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.framex.app.R

/** The recording target as shown on screen; app names stay as they are, the system target is translated. */
@Composable
fun targetDisplayLabel(label: String): String =
    if (label == SYSTEM_WIDE_TARGET) stringResource(R.string.thermal_target_system_wide) else label
