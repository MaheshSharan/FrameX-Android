package com.framex.app.ui.screens.sessionlogs

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.framex.app.R
import com.framex.app.utils.FrameXLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private const val SHARE_DIR = "shared_logs"
private val FILE_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")

/**
 * Writes [text] to a cache file and opens the system share sheet for it. Older shared logs are
 * removed first so the cache never holds more than the file being shared.
 */
internal suspend fun shareLogFile(context: Context, text: String) {
    val file = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, SHARE_DIR).apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            File(dir, "framex-session-log-${LocalDateTime.now().format(FILE_STAMP)}.txt").apply { writeText(text) }
        }.onFailure { FrameXLog.e("Could not write the session log for sharing", it) }.getOrNull()
    } ?: return
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(send, context.getString(R.string.session_logs_share_chooser))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(chooser)
}
