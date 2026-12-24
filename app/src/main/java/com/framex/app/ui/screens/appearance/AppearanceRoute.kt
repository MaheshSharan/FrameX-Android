package com.framex.app.ui.screens.appearance

import android.widget.Toast
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import com.framex.app.ui.components.rememberGuardedBack
import androidx.compose.ui.unit.dp
import com.framex.app.ui.screens.appearance.components.AppThemeCard
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun AppearanceRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AppearanceViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(viewModel.effect) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is AppearanceUiEffect.ShowToast -> {
                    Toast.makeText(context, context.getString(effect.messageResId), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val wallpaperColors by viewModel.wallpaperColors.collectAsStateWithLifecycle()
    val pureBlack by viewModel.pureBlack.collectAsStateWithLifecycle()

    AppearanceScreen(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        onNavigateBack = rememberGuardedBack(
            hasChanges = uiState.hasChanges,
            onApply = { viewModel.onEvent(AppearanceUiEvent.SaveChanges) },
            onBack = onNavigateBack
        ),
        modifier = modifier,
        appThemeContent = {
            AppThemeCard(
                wallpaperColors = wallpaperColors,
                pureBlack = pureBlack,
                onWallpaperColors = viewModel::setWallpaperColors,
                onPureBlack = viewModel::setPureBlack,
                modifier = Modifier.padding(bottom = 24.dp)
            )
        }
    )
}
