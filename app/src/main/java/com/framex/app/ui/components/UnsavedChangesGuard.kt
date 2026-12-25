package com.framex.app.ui.components

import androidx.compose.foundation.layout.Row
import androidx.activity.compose.BackHandler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.framex.app.R

/**
 * Returns the back action for a screen with a draft: it asks before a change is thrown away,
 * for the system gesture and the top bar arrow alike.
 */
@Composable
fun rememberGuardedBack(hasChanges: Boolean, onApply: () -> Unit, onBack: () -> Unit): () -> Unit {
    var asking by remember { mutableStateOf(false) }
    BackHandler(enabled = hasChanges) { asking = true }

    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(stringResource(R.string.unsaved_title)) },
            confirmButton = {
                TextButton(onClick = {
                    asking = false
                    onApply()
                    onBack()
                }) { Text(stringResource(R.string.unsaved_apply)) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { asking = false }) { Text(stringResource(R.string.unsaved_keep)) }
                    TextButton(onClick = {
                        asking = false
                        onBack()
                    }) { Text(stringResource(R.string.unsaved_discard)) }
                }
            }
        )
    }
    return { if (hasChanges) asking = true else onBack() }
}
