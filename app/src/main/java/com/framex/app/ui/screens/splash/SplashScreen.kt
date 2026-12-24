package com.framex.app.ui.screens.splash

import com.framex.app.ui.theme.tracking
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.framex.app.R
import com.framex.app.ui.components.SignatureMismatchDialog
import com.framex.app.ui.components.UpdateDialog
import com.framex.app.ui.seasonal.SnowfallOverlay
import com.framex.app.ui.screens.splash.components.SplashAnimatedLogo

private val SplashBackgroundColor = Color(0xFF0A0A0A)

/** The logo plays once while the update check runs, then the app opens. */
@Composable
fun SplashScreen(
    state: SplashUiState,
    onEvent: (SplashUiEvent) -> Unit,
    modifier: Modifier = Modifier
) {
    var isLogoComplete by remember { mutableStateOf(false) }
    val currentOnEvent by rememberUpdatedState(onEvent)

    // Leaves as soon as the logo has played and the update check has nothing to show.
    LaunchedEffect(isLogoComplete, state.isCheckFinished, state.updateInfoState) {
        if (isLogoComplete && state.isCheckFinished && state.updateInfoState == null) {
            currentOnEvent(SplashUiEvent.ProceedToNextScreen)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SplashBackgroundColor),
        contentAlignment = Alignment.Center
    ) {
        SnowfallOverlay(flakeCount = 22)

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            SplashAnimatedLogo(
                onLogoComplete = { isLogoComplete = true }
            )
        }

        // Subdued Footer
        Text(
            text = stringResource(R.string.splash_powered_by_shizuku),
            color = Color.White.copy(alpha = 0.40f),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Light,
            letterSpacing = tracking(1.sp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 32.dp)
        )

        // Update Dialog Over Splash
        state.updateInfoState?.let { info ->
            UpdateDialog(
                updateInfo = info,
                downloadState = state.downloadState,
                onDownloadAndInstallClicked = {
                    onEvent(SplashUiEvent.ResumeOrDownloadUpdate)
                },
                onCancelDownload = {
                    onEvent(SplashUiEvent.CancelOrResetDownload)
                },
                onRemindLaterClicked = {
                    onEvent(SplashUiEvent.DismissUpdateDialog)
                }
            )
        }

        // Signature Mismatch Dialog
        state.signatureErrorMessage?.let { msg ->
            SignatureMismatchDialog(
                errorMessage = msg,
                onUninstallClicked = {
                    onEvent(SplashUiEvent.HandleSignatureMismatchUninstall)
                },
                onDismiss = {
                    onEvent(SplashUiEvent.DismissSignatureError)
                }
            )
        }
    }
}
