package com.framex.app.ui.screens.permissions.setup

import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.framex.app.R
import com.framex.app.permissions.AppPermission

private val VendorsWithExtraSwitches = setOf("xiaomi", "redmi", "poco", "oppo", "oneplus", "realme")

/** Lists exactly what will be turned on; nothing runs before the confirm button. */
@Composable
fun PermissionSetupDialog(
    state: PermissionSetupUiState,
    onToggle: (AppPermission) -> Unit,
    onSelectAll: () -> Unit,
    onConfirm: () -> Unit,
    onOpen: (AppPermission) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AlertDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.perm_setup_dialog_title)) },
        text = { SetupList(state, onToggle, onSelectAll, onOpen) },
        confirmButton = {
            if (state.isFinished) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.perm_setup_done)) }
            } else {
                TextButton(onClick = onConfirm, enabled = !state.isRunning && state.selectedCount > 0) {
                    Text(stringResource(R.string.perm_setup_confirm, state.selectedCount))
                }
            }
        },
        dismissButton = {
            if (!state.isFinished) {
                TextButton(onClick = onDismiss, enabled = !state.isRunning) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        }
    )
}

@Composable
private fun SetupList(
    state: PermissionSetupUiState,
    onToggle: (AppPermission) -> Unit,
    onSelectAll: () -> Unit,
    onOpen: (AppPermission) -> Unit
) {
    val editable = !state.isRunning && !state.isFinished
    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        Text(
            text = stringResource(R.string.perm_setup_dialog_note),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        state.rows.forEach { row -> SetupRowItem(row, editable, onToggle, onOpen) }
        if (editable && state.selectedCount < state.rows.size) {
            TextButton(onClick = onSelectAll) { Text(stringResource(R.string.perm_setup_select_all)) }
        }
        if (state.isFinished) SetupHints(state.rows)
    }
}

@Composable
private fun SetupRowItem(
    row: SetupRow,
    editable: Boolean,
    onToggle: (AppPermission) -> Unit,
    onOpen: (AppPermission) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(
                value = row.selected,
                enabled = editable,
                role = Role.Checkbox,
                onValueChange = { onToggle(row.permission) }
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = row.selected, onCheckedChange = null, enabled = editable)
        Text(text = stringResource(row.titleRes), modifier = Modifier.weight(1f).padding(horizontal = 12.dp))
        when (row.progress) {
            GrantProgress.WAITING -> Unit
            GrantProgress.WORKING -> CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            GrantProgress.GRANTED -> Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = stringResource(R.string.perm_setup_granted),
                tint = MaterialTheme.colorScheme.primary
            )
            GrantProgress.NEEDS_USER -> TextButton(onClick = { onOpen(row.permission) }) {
                Text(stringResource(R.string.perm_setup_open))
            }
        }
    }
}

/** Explains the two known reasons a grant is refused. */
@Composable
private fun SetupHints(rows: List<SetupRow>) {
    val refused = rows.filter { it.progress == GrantProgress.NEEDS_USER }
    if (refused.isEmpty()) return
    val restricted = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        refused.any { it.permission in SensitivePermissions || it.permission == AppPermission.OVERLAY }
    if (restricted) {
        Text(stringResource(R.string.perm_setup_restricted), style = MaterialTheme.typography.bodySmall)
    }
    if (Build.MANUFACTURER.lowercase() in VendorsWithExtraSwitches) {
        Text(stringResource(R.string.perm_setup_vendor), style = MaterialTheme.typography.bodySmall)
    }
}
