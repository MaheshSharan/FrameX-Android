package com.framex.app.update

import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import com.framex.app.R
import com.framex.app.utils.FrameXLog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

sealed class InstallResult {
    object Success : InstallResult()
    object PermissionRequired : InstallResult()
    data class SignatureMismatch(val errorMessage: String) : InstallResult()
    data class Failed(val reason: String) : InstallResult()

    /** The person closed the system installer; nothing needs to be shown. */
    object Aborted : InstallResult()
}

@Singleton
open class UpdateInstaller @Inject constructor(
    @ApplicationContext private val context: Context
) {
    open fun canInstallPackages(): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }

    open suspend fun installApk(
        apkFile: File,
        onResult: (InstallResult) -> Unit
    ) = withContext(Dispatchers.IO) {
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            withContext(Dispatchers.Main) {
                onResult(InstallResult.Failed("APK file is missing or corrupted (0 bytes)"))
            }
            return@withContext
        }

        // Copying and syncing the APK stays off the main thread; only the report goes back.
        val failure = performStandardPackageInstall(context, apkFile)
        if (failure != null) withContext(Dispatchers.Main) { onResult(failure) }
    }

    /** Null once the session is committed; [UpdateInstallerReceiver] reports from then on. */
    private fun performStandardPackageInstall(context: Context, apkFile: File): InstallResult? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            return InstallResult.PermissionRequired
        }

        var session: PackageInstaller.Session? = null
        var committed = false
        try {
            val packageInstaller = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            val sessionId = packageInstaller.createSession(params)
            session = packageInstaller.openSession(sessionId)

            session.openWrite("package", 0, apkFile.length()).use { output ->
                FileInputStream(apkFile).use { input ->
                    input.copyTo(output)
                }
                session.fsync(output)
            }

            val intent = Intent(context, UpdateInstallerReceiver::class.java)
            val pendingIntentFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pendingIntent = PendingIntent.getBroadcast(context, sessionId, intent, pendingIntentFlags)

            session.commit(pendingIntent.intentSender)
            committed = true
            return null
        } catch (e: RuntimeException) {
            return sessionFailure(e)
        } catch (e: IOException) {
            return sessionFailure(e)
        } finally {
            // A session that was never committed would otherwise stay open on the device.
            runCatching {
                if (!committed) session?.abandon()
                session?.close()
            }
        }
    }

    private fun sessionFailure(e: Exception): InstallResult {
        FrameXLog.w("Package installer session failed", e, tag = TAG)
        return InstallResult.Failed(e.localizedMessage ?: "Failed to launch package installer session")
    }

    fun openUnknownAppSourcesSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        }
    }

    suspend fun handleSignatureMismatch(
        downloadedApkFile: File?,
        targetVersionName: String,
        onAppClosing: () -> Unit
    ) = withContext(Dispatchers.IO) {
        val saved = downloadedApkFile != null && saveToDownloads(downloadedApkFile, targetVersionName)
        withContext(Dispatchers.Main) {
            val message = if (saved) R.string.update_saved_to_downloads else R.string.update_save_failed
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
        // Uninstalling without a saved APK would leave the person with no app to reinstall.
        if (!saved) return@withContext

        withContext(Dispatchers.Main) {
            onAppClosing()
        }

        withContext(Dispatchers.Main) {
            try {
                val uninstallIntent = Intent(Intent.ACTION_DELETE, Uri.parse("package:${context.packageName}")).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(uninstallIntent)
            } catch (e: Exception) {
                FrameXLog.e("Failed to launch uninstaller intent", e)
            }
        }
    }

    /** Android 8 and 9 need a storage permission FrameX does not declare, so they report false. */
    private fun saveToDownloads(apk: File, versionName: String): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || !apk.exists()) return false
        return try {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "FrameX_v$versionName-release.apk")
                put(MediaStore.MediaColumns.MIME_TYPE, "application/vnd.android.package-archive")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val output = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?.let { resolver.openOutputStream(it) } ?: return false
            output.use { out -> apk.inputStream().use { it.copyTo(out) } }
            true
        } catch (e: IOException) {
            FrameXLog.e("Failed to copy APK to Downloads", e, tag = TAG)
            false
        } catch (e: RuntimeException) {
            FrameXLog.e("Failed to copy APK to Downloads", e, tag = TAG)
            false
        }
    }

    private companion object {
        const val TAG = "UpdateInstaller"
    }
}
