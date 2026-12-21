package com.framex.app.ui.screens.performance.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.framex.app.R
import com.framex.app.ui.theme.FrameXBorders
import com.framex.app.ui.theme.FrameXShapes
import com.framex.app.ui.theme.FrameXSpacing

/**
 * Recovery card for apps that stay suspended outside a Gaming Mode session. It is only listed
 * while there is something to restore and no session is running.
 */
fun LazyListScope.SuspendedAppsSection(
    suspendedCount: Int,
    isRestoring: Boolean,
    sessionBusy: Boolean,
    onRestore: () -> Unit
) {
    if (suspendedCount <= 0 || sessionBusy) return
    item(key = "suspended_apps_recovery") {
        SuspendedAppsContent(
            suspendedCount = suspendedCount,
            isRestoring = isRestoring,
            onRestore = onRestore
        )
    }
}

@Composable
private fun SuspendedAppsContent(
    suspendedCount: Int,
    isRestoring: Boolean,
    onRestore: () -> Unit,
    modifier: Modifier = Modifier
) {
    var confirming by rememberSaveable { mutableStateOf(false) }

    Column(modifier = modifier.padding(horizontal = FrameXSpacing.XLarge)) {
        Text(
            text = stringResource(R.string.perf_suspended_title),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = FrameXSpacing.XSmall, bottom = FrameXSpacing.Small)
        )
        Card(
            modifier = Modifier.fillMaxWidth().testTag("suspended_apps_card"),
            shape = FrameXShapes.Medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(FrameXBorders.ActiveBorderWidth, FrameXBorders.CardStroke)
        ) {
            Column(modifier = Modifier.padding(FrameXSpacing.Standard)) {
                Text(
                    text = stringResource(R.string.perf_suspended_body, suspendedCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(FrameXSpacing.Medium))
                Button(
                    onClick = { confirming = true },
                    enabled = !isRestoring,
                    modifier = Modifier.fillMaxWidth().testTag("suspended_apps_restore")
                ) {
                    Text(stringResource(R.string.perf_suspended_action))
                }
            }
        }
        Spacer(modifier = Modifier.height(FrameXSpacing.XLarge))
    }

    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(R.string.perf_suspended_confirm_title)) },
            text = { Text(stringResource(R.string.perf_suspended_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirming = false
                        onRestore()
                    },
                    modifier = Modifier.testTag("suspended_apps_confirm")
                ) { Text(stringResource(R.string.perf_suspended_confirm_yes)) }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirming = false },
                    modifier = Modifier.testTag("suspended_apps_cancel")
                ) {
                    Text(stringResource(R.string.perf_suspended_confirm_cancel))
                }
            }
        )
    }
}
