package com.framex.app.ui.screens.about

import com.framex.app.utils.FrameXLog
import android.content.Context
import android.content.ClipboardManager
import android.content.ClipData
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.framex.app.R
import com.framex.app.ui.screens.gamefeatures.GameFeaturesRoute
import com.framex.app.update.DownloadState

@Composable
fun AboutRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    /** Set on the settings page; null shows the About page. */
    onOpenAbout: (() -> Unit)? = null,
    gamingFirst: Boolean = false,
    viewModel: AboutViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Handle One-shot effects
    LaunchedEffect(Unit) {
        viewModel.effect.collect { effect ->
            when (effect) {
                is AboutUiEffect.ShowToast -> {
                    Toast.makeText(context, effect.message, Toast.LENGTH_SHORT).show()
                }
                is AboutUiEffect.OpenUnknownSourcesSettings -> {
                    viewModel.openUnknownAppSourcesSettings()
                }
                is AboutUiEffect.InstallFailed -> Toast.makeText(
                    context,
                    context.getString(R.string.update_install_failed, effect.reason),
                    Toast.LENGTH_LONG
                ).show()
                is AboutUiEffect.OpenBrowser -> {
                    runCatching {
                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(effect.url)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(intent)
                    }
                }
            }
        }
    }

    // Auto-install on download completed
    LaunchedEffect(state.downloadState) {
        val currentDownload = state.downloadState
        if (currentDownload is DownloadState.Completed) {
            viewModel.onEvent(AboutUiEvent.InstallDownloadedApk(currentDownload.apkFile))
        }
    }

    // Check install permission when returning to app
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onEvent(AboutUiEvent.OnResumeCheckInstallPermission)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    if (onOpenAbout != null) {
        SettingsScreen(
            state = state,
            onEvent = viewModel::onEvent,
            onNavigateBack = onNavigateBack,
            onOpenAbout = onOpenAbout,
            modifier = modifier,
            gamingFirst = gamingFirst,
            gameFeatures = { GameFeaturesRoute() }
        )
        return
    }

    AboutScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onNavigateBack = onNavigateBack,
        onOpenUrl = { url -> openLink(context, url) },
        modifier = modifier
    )
}

/** Without a mail app or browser the address is copied, so the tap is never silent. */
private fun openLink(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        FrameXLog.w("No app can open $url", e)
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText("FrameX", url.removePrefix("mailto:")))
        Toast.makeText(context, R.string.link_copied, Toast.LENGTH_LONG).show()
    }
}
