package com.framex.app.ui.screens.onboarding

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.framex.app.permissions.ShizukuIntents
import com.framex.app.ui.screens.permissions.setup.PermissionSetupHost
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.framex.app.ui.components.ToastEffect
import com.framex.app.ui.screens.permissions.rememberPermissionGranter

@Composable
fun OnboardingRoute(
    onFinishOnboarding: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val grantPermission = rememberPermissionGranter {
        viewModel.onEvent(OnboardingUiEvent.RefreshPermissions)
    }
    ToastEffect(viewModel.toasts)
    val context = LocalContext.current

    OnboardingScreen(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        onGrantPermission = grantPermission,
        onFinishOnboarding = {
            viewModel.onEvent(OnboardingUiEvent.CompleteOnboarding)
            onFinishOnboarding()
        },
        modifier = modifier,
        onLaunchShizuku = { ShizukuIntents.launch(context) },
        setupContent = { PermissionSetupHost(Modifier.padding(bottom = 10.dp)) }
    )
}
