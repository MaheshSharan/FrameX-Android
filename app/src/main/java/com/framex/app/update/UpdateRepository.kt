package com.framex.app.update

import android.content.Context
import com.framex.app.BuildConfig
import com.framex.app.utils.FrameXLog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

data class AppUpdateInfo(
    val versionName: String,
    val releaseNotes: String,
    val downloadUrl: String,
    val assetSize: Long,
    val isUpdateAvailable: Boolean,
    val sha256: String? = null
)

sealed class DownloadState {
    object Idle : DownloadState()
    data class Downloading(val progress: Float, val bytesDownloaded: Long, val totalBytes: Long) : DownloadState()
    data object VerifyingSha : DownloadState()
    data class Completed(val apkFile: File) : DownloadState()
    data class Failed(val error: String) : DownloadState()
}

/**
 * Finds the latest GitHub release and downloads its APK into the cache.
 *
 * The APK is written to a `.part` file and renamed only after the size and checksum checks, so
 * a download that was killed half way can never be mistaken for a finished one.
 */
@Singleton
class UpdateRepository internal constructor(
    private val updatesDir: File,
    private val versionName: String,
    /** Only tests change this, to download from a local server. */
    private val downloadProtocol: String = HTTPS
) {
    @Inject
    constructor(@ApplicationContext context: Context) :
        this(File(context.cacheDir, UPDATES_DIR), BuildConfig.VERSION_NAME)

    private val _downloadState = MutableStateFlow<DownloadState>(DownloadState.Idle)
    val downloadState: StateFlow<DownloadState> = _downloadState.asStateFlow()

    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var downloadJob: Job? = null

    /**
     * Starts a download unless one is already running. The cache check hashes the whole file,
     * so it runs inside the job, off the caller's thread. A job that was cancelled meanwhile
     * never publishes its result.
     */
    @Synchronized
    fun startDownload(downloadUrl: String, targetVersionName: String, expectedSha256: String?) {
        if (downloadJob?.isActive == true) return
        downloadJob = repositoryScope.launch {
            val cached = getCachedApkIfValid(targetVersionName, expectedSha256)
            if (cached != null) {
                _downloadState.value = DownloadState.Completed(cached)
                return@launch
            }
            _downloadState.value = DownloadState.Downloading(0f, 0L, 0L)
            val result = download(downloadUrl, targetVersionName, expectedSha256)
            if (isActive) _downloadState.value = result
        }
    }

    fun requestDownloadOrResume(info: AppUpdateInfo) {
        startDownload(info.downloadUrl, info.versionName, info.sha256)
    }

    /** Cancels a running download and returns to idle. */
    @Synchronized
    fun resetDownloadState() {
        downloadJob?.cancel()
        downloadJob = null
        _downloadState.value = DownloadState.Idle
    }

    fun getCachedApkIfValid(targetVersionName: String, expectedSha256: String?): File? {
        val apkFile = apkFile(targetVersionName)
        if (!apkFile.exists()) return null
        if (expectedSha256.isNullOrBlank()) return null
        if (computeSha256(apkFile).equals(expectedSha256, ignoreCase = true)) return apkFile
        apkFile.delete()
        return null
    }

    /** Removes downloads of versions that are not newer than the installed one, and part files. */
    fun cleanupStaleUpdateApks() {
        updatesDir.listFiles()?.filter(::isStale)?.forEach { it.delete() }
    }

    private fun isStale(file: File): Boolean {
        val name = file.name
        if (name.endsWith(PART_SUFFIX)) return true
        if (!name.startsWith(APK_PREFIX) || !name.endsWith(APK_SUFFIX)) return false
        return !VersionCompare.isHigher(name.removePrefix(APK_PREFIX).removeSuffix(APK_SUFFIX), versionName)
    }

    suspend fun checkForUpdates(): Result<AppUpdateInfo> = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = openConnection(GITHUB_LATEST_RELEASE_URL).apply {
                requestMethod = "GET"
                setRequestProperty("Accept", "application/vnd.github.v3+json")
            }
            httpError(connection.responseCode)?.let { return@withContext Result.failure(IOException(it)) }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            parseRelease(body, versionName)?.let { Result.success(it) }
                ?: Result.failure(IOException("No APK asset attached to the latest release"))
        } catch (e: IOException) {
            Result.failure(e)
        } catch (e: JSONException) {
            Result.failure(IOException("GitHub sent an unreadable release", e))
        } finally {
            connection?.disconnect()
        }
    }

    private fun httpError(code: Int): String? = when (code) {
        HttpURLConnection.HTTP_OK -> null
        HttpURLConnection.HTTP_NOT_FOUND -> "No releases found on GitHub repository"
        HTTP_FORBIDDEN -> "GitHub API rate limit exceeded. Try again later."
        else -> "Server returned HTTP $code"
    }

    /**
     * Downloads, verifies and renames the APK; the returned state is the final one. Each call
     * writes its own temporary file, so a cancelled download that is still unwinding cannot
     * delete or replace the file of the next one.
     */
    private suspend fun download(url: String, targetVersion: String, expectedSha256: String?): DownloadState {
        val target = apkFile(targetVersion)
        updatesDir.mkdirs()
        val part = File.createTempFile(target.name, PART_SUFFIX, updatesDir)
        var connection: HttpURLConnection? = null
        return try {
            if (URL(url).protocol != downloadProtocol) return DownloadState.Failed("Unsupported download address")
            connection = openConnection(url)
            // Closing the connection is what wakes a read that is blocked on a stalled socket.
            val open = connection
            currentCoroutineContext()[Job]?.invokeOnCompletion { open.disconnect() }
            val totalBytes = connection.contentLengthLong
            connection.inputStream.use { input -> part.outputStream().use { copyWithProgress(input, it, totalBytes) } }
            if (totalBytes > 0 && part.length() != totalBytes) {
                return DownloadState.Failed("Downloaded file size mismatch")
            }
            _downloadState.value = DownloadState.VerifyingSha
            val computed = computeSha256(part)
            // Every release publishes a checksum, so a missing one is as suspect as a wrong one.
            if (expectedSha256.isNullOrBlank()) return DownloadState.Failed("This release has no checksum")
            if (!computed.equals(expectedSha256, ignoreCase = true)) {
                return DownloadState.Failed("SHA-256 checksum mismatch (expected $expectedSha256, got $computed)")
            }
            currentCoroutineContext().ensureActive()
            target.delete()
            if (!part.renameTo(target)) return DownloadState.Failed("Could not store the downloaded file")
            DownloadState.Completed(target)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            FrameXLog.w("Update download failed", e, tag = TAG)
            DownloadState.Failed(e.localizedMessage ?: "Download failed")
        } finally {
            part.delete()
            connection?.disconnect()
        }
    }

    private suspend fun copyWithProgress(input: java.io.InputStream, output: java.io.OutputStream, totalBytes: Long) {
        val buffer = ByteArray(BUFFER_BYTES)
        var downloaded = 0L
        var lastReported = 0f
        while (true) {
            currentCoroutineContext().ensureActive()
            val read = input.read(buffer)
            if (read == -1) break
            output.write(buffer, 0, read)
            downloaded += read
            val progress = if (totalBytes > 0) downloaded.toFloat() / totalBytes else 0f
            if (progress - lastReported >= PROGRESS_STEP || progress == 1f) {
                lastReported = progress
                _downloadState.value = DownloadState.Downloading(progress, downloaded, totalBytes)
            }
        }
    }

    private fun openConnection(url: String): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            setRequestProperty("User-Agent", "FrameX-App-$versionName")
        }

    private fun apkFile(version: String) = File(updatesDir, "$APK_PREFIX$version$APK_SUFFIX")

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(BUFFER_BYTES)
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val TAG = "UpdateRepository"
        private const val UPDATES_DIR = "updates"
        private const val APK_PREFIX = "FrameX_v"
        private const val APK_SUFFIX = ".apk"
        private const val PART_SUFFIX = ".part"
        private const val GITHUB_LATEST_RELEASE_URL =
            "https://api.github.com/repos/MaheshSharan/FrameX-Android/releases/latest"
        private const val CONNECT_TIMEOUT_MS = 5000
        private const val READ_TIMEOUT_MS = 8000
        private const val HTTP_FORBIDDEN = 403
        private const val HTTPS = "https"
        private const val BUFFER_BYTES = 8192
        private const val PROGRESS_STEP = 0.02f
        private val SHA256_REGEX = Regex("(?i)sha-?256\\s*:?\\s*([a-f0-9]{64})")

        /**
         * Reads a GitHub release JSON. Returns null when the release has no APK asset. The
         * checksum line is taken out of the notes shown to the user.
         */
        internal fun parseRelease(json: String, installedVersion: String): AppUpdateInfo? {
            val release = JSONObject(json)
            val tag = release.optString("tag_name", "").removePrefix("v")
            val notes = release.optString("body", "No release notes provided.")
            val assets = release.optJSONArray("assets") ?: return null
            var url = ""
            var size = 0L
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                if (!name.endsWith(APK_SUFFIX, ignoreCase = true)) continue
                url = asset.optString("browser_download_url", "")
                size = asset.optLong("size", 0L)
                if (name.contains("release", ignoreCase = true)) break
            }
            if (url.isBlank()) return null
            return AppUpdateInfo(
                versionName = tag,
                releaseNotes = notes.lineSequence().filterNot { SHA256_REGEX.containsMatchIn(it) }
                    .joinToString("\n").trim(),
                downloadUrl = url,
                assetSize = size,
                isUpdateAvailable = VersionCompare.isHigher(tag, installedVersion),
                sha256 = SHA256_REGEX.find(notes)?.groupValues?.get(1)?.lowercase()
            )
        }
    }
}
