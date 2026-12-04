package com.framex.app.ui.screens.performance.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.framex.app.R

/** Confirms switching off an app that holds a default role such as SMS, keyboard or VPN. */
@Composable
fun RoleSwitchWarningDialog(
    appLabel: String,
    roleLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AlertDialog(
        modifier = modifier.testTag("role_switch_warning"),
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.perf_role_warning_title, appLabel)) },
        text = { Text(stringResource(R.string.perf_role_warning_body, roleLabel)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.perf_role_warning_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.perf_role_warning_cancel)) }
        }
    )
}
