package com.framex.app.ui.screens.thermal

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.framex.app.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.framex.app.permissions.ShizukuIntents

@Composable
fun ThermalDiagnosticsRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ThermalDiagnosticsViewModel = hiltViewModel()
) {
    // The charts are only sampled while this screen is started.
    LifecycleStartEffect(viewModel) {
        viewModel.setScreenPolling(true)
        onStopOrDispose { viewModel.setScreenPolling(false) }
    }

    val platformInfo by viewModel.platformInfo.collectAsStateWithLifecycle()
    val metricsState by viewModel.metricsState.collectAsStateWithLifecycle()
    val snapshotHistory by viewModel.snapshotHistory.collectAsStateWithLifecycle()
    val recordedSnapshots by viewModel.recordedSnapshots.collectAsStateWithLifecycle()
    val isRecording by viewModel.isRecording.collectAsStateWithLifecycle()
    val recordingConfig by viewModel.recordingConfig.collectAsStateWithLifecycle()
    val lastMetadata by viewModel.lastMetadata.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val isShizukuAvailable by viewModel.isShizukuAvailable.collectAsStateWithLifecycle()
    val hasShizukuPermission by viewModel.hasShizukuPermission.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshShizukuState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val sampleCount = viewModel.recordedSampleCount(snapshotHistory)

    ThermalDiagnosticsScreen(
        metricsState = metricsState,
        snapshotHistory = snapshotHistory,
        recordedSnapshots = recordedSnapshots,
        recordingConfig = recordingConfig,
        installedApps = installedApps,
        platformInfo = platformInfo,
        maxRefreshRateHz = viewModel.maxRefreshRateHz,
        sessionTimestamp = lastMetadata?.startTimeFormatted ?: stringResource(R.string.thermal_live_telemetry),
        isRecording = isRecording,
        sampleCount = sampleCount,
        isShizukuAvailable = isShizukuAvailable,
        hasShizukuPermission = hasShizukuPermission,
        onSelectApp = viewModel::selectTargetApp,
        onToggleMetric = viewModel::toggleRecordedMetric,
        onNavigateBack = onNavigateBack,
        onOpenShizuku = { ShizukuIntents.launch(context) },
        onRequestShizukuPermission = viewModel::requestShizukuPermission,
        onToggleRecording = viewModel::toggleRecording,
        onExportCsv = {
            viewModel.exportSession(
                onReady = { file ->
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/csv"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.thermal_export_subject, file.name))
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, context.getString(R.string.thermal_export_chooser)))
                },
                onEmpty = {
                    Toast.makeText(context, R.string.thermal_export_empty, Toast.LENGTH_SHORT).show()
                }
            )
        },
        onCopyReport = {
            val activeList = recordedSnapshots.ifEmpty { snapshotHistory }
            val summary = buildDiagnosticSummaryText(metricsState, activeList)
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.thermal_report_clip_label), summary))
            Toast.makeText(context, R.string.thermal_report_copied, Toast.LENGTH_LONG).show()
        },
        modifier = modifier
    )
}
