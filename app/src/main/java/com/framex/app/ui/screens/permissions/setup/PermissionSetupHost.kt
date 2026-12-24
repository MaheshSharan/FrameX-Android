package com.framex.app.ui.screens.permissions.setup

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.framex.app.R
import com.framex.app.permissions.AppPermission
import com.framex.app.ui.screens.permissions.rememberPermissionGranter

/** The "Set up everything" button and its consent dialog; shows nothing when nothing applies. */
@Composable
fun PermissionSetupHost(
    modifier: Modifier = Modifier,
    viewModel: PermissionSetupViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val openSystemScreen = rememberPermissionGranter {}

    if (state.isAvailable) {
        Button(onClick = viewModel::open, modifier = modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Text(stringResource(R.string.perm_setup_all_title))
        }
    }
    if (state.isOpen) {
        PermissionSetupDialog(
            state = state,
            onToggle = viewModel::toggle,
            onSelectAll = viewModel::selectAll,
            onConfirm = viewModel::grantSelected,
            onOpen = { permission: AppPermission -> openSystemScreen(permission) },
            onDismiss = viewModel::close
        )
    }
}
