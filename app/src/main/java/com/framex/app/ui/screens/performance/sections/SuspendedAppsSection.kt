package com.framex.app.ui.screens.performance.sections

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.framex.app.R
import com.framex.app.ui.theme.FrameXBorders
import com.framex.app.ui.theme.FrameXShapes
import com.framex.app.ui.theme.FrameXSpacing

private val SuspendedAccent = Color(0xFFF59E0B)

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
        SuspendedHeader(suspendedCount)
        Spacer(modifier = Modifier.height(FrameXSpacing.Medium))
        Card(
            modifier = Modifier.fillMaxWidth().testTag("suspended_apps_card"),
            shape = FrameXShapes.Card,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(FrameXBorders.ActiveBorderWidth, FrameXBorders.CardStroke)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(FrameXSpacing.Medium),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(SuspendedAccent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.PauseCircle,
                        contentDescription = null,
                        tint = SuspendedAccent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(FrameXSpacing.Medium))
                Text(
                    text = stringResource(R.string.perf_suspended_hint),
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(FrameXSpacing.Medium))
                OutlinedButton(
                    onClick = { confirming = true },
                    enabled = !isRestoring,
                    shape = FrameXShapes.Small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    modifier = Modifier.height(36.dp).testTag("suspended_apps_restore")
                ) {
                    Text(
                        text = stringResource(R.string.perf_suspended_confirm_yes),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(FrameXSpacing.XLarge))
    }

    if (confirming) {
        RestoreConfirmDialog(
            onConfirm = {
                confirming = false
                onRestore()
            },
            onDismiss = { confirming = false }
        )
    }
}

/** Same title-and-count header the Game Launcher and App Whitelist sections use. */
@Composable
private fun SuspendedHeader(suspendedCount: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.perf_suspended_title),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = Color.White
        )
        Text(
            text = stringResource(R.string.perf_whitelist_suspended_count, suspendedCount),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
            color = SuspendedAccent
        )
    }
}

@Composable
private fun RestoreConfirmDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.perf_suspended_confirm_title)) },
        text = { Text(stringResource(R.string.perf_suspended_confirm_body)) },
        confirmButton = {
            TextButton(onClick = onConfirm, modifier = Modifier.testTag("suspended_apps_confirm")) {
                Text(stringResource(R.string.perf_suspended_confirm_yes))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("suspended_apps_cancel")) {
                Text(stringResource(R.string.perf_suspended_confirm_cancel))
            }
        }
    )
}
