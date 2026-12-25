package com.framex.app.ui.screens.permissions

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.framex.app.ui.screens.permissions.setup.PermissionSetupHost
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.framex.app.permissions.AppPermission
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.framex.app.permissions.ShizukuIntents
import com.framex.app.ui.components.ToastEffect
import com.framex.app.ui.featurediscovery.DiscoveryScreenId
import com.framex.app.ui.featurediscovery.ScreenDiscoveryEffect

@Composable
fun PermissionsRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PermissionsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val grantPermission = rememberPermissionGranter {
        viewModel.onEvent(PermissionsUiEvent.RefreshPermissions)
    }
    ToastEffect(viewModel.toasts)

    // The battery guide helps only someone who tried the battery row and is still without it.
    var triedBattery by rememberSaveable { mutableStateOf(false) }
    val batteryMissing = uiState.items.any { it.permission == AppPermission.BATTERY_OPT && !it.isGranted }
    if (triedBattery && batteryMissing) ScreenDiscoveryEffect(DiscoveryScreenId.PERMISSIONS)

    PermissionsScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onEvent = viewModel::onEvent,
        onGrantPermission = { permission ->
            if (permission == AppPermission.BATTERY_OPT) triedBattery = true
            grantPermission(permission)
        },
        onLaunchShizuku = { ShizukuIntents.launch(context) },
        modifier = modifier,
        setupContent = { PermissionSetupHost(Modifier.padding(bottom = 14.dp)) }
    )
}
