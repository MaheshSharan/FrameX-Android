package com.framex.app.metrics

import com.framex.app.R
import androidx.annotation.StringRes
import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.runtime.Immutable
import com.framex.app.device.DeviceDiagnosticManager
import com.framex.app.utils.FrameXLog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.BufferedWriter
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Selectable telemetry metrics for per-app session profiling and graphing.
 */
enum class RecordableMetric(
    val id: String,
    @StringRes val labelRes: Int,
    val engineModules: Set<String>
) {
    FPS("fps", R.string.metric_fps, setOf(MODULE_FPS)),
    FRAME_TIME("frame_time", R.string.metric_frame_time, setOf(MODULE_FPS)),
    TEMPERATURES("temperatures", R.string.metric_temperatures, setOf(MODULE_THERMAL, MODULE_TEMP)),
    CPU_USAGE("cpu_usage", R.string.metric_cpu_usage, setOf(MODULE_CPU, MODULE_CPU_CLUSTER)),
    CPU_FREQUENCY("cpu_frequency", R.string.metric_cpu_frequency, setOf(MODULE_CPU, MODULE_CPU_CLUSTER)),
    POWER("power", R.string.metric_power, setOf(MODULE_POWER, MODULE_BATTERY_LEVEL, MODULE_TEMP)),
    RAM("ram", R.string.metric_ram, setOf(MODULE_RAM));

    companion object {
        val DEFAULT_SET: Set<RecordableMetric> = entries.toSet()

        /** What a Gaming Mode session can record: everything the session charts can draw. */
        val SESSION_OPTIONS: List<RecordableMetric> = listOf(FPS, FRAME_TIME, TEMPERATURES, POWER, CPU_USAGE, CPU_FREQUENCY)

        /** Picked by default: the readings the overlay already takes, so recording costs little. */
        val SESSION_DEFAULT_IDS: Set<String> = setOf(FPS.id, FRAME_TIME.id, TEMPERATURES.id, POWER.id)
    }
}

@Immutable
data class SessionRecordingConfig(
    val targetPackageName: String? = null,
    val targetAppLabel: String = "System-Wide", // Matches SYSTEM_WIDE_TARGET; kept stable for exported CSV.
    val targetAppVersion: String = "",
    val selectedMetrics: Set<RecordableMetric> = RecordableMetric.DEFAULT_SET
)

@Immutable
data class SessionMetadataHeader(
    val deviceModel: String,
    val socIdentifier: String,
    val androidVersion: String,
    val kernelVersion: String,
    val maxRefreshRateHz: Int,
    val targetAppLabel: String,
    val targetPackageName: String,
    val targetAppVersion: String,
    val startTimeFormatted: String,
    val selectedMetrics: Set<RecordableMetric>,
    /** Why Android last ended FrameX, which tells a crash apart from the system killing it. */
    val lastExitReason: String? = null
)

/**
 * Production-grade, non-blocking Session Logger.
 *
 * Uses a bounded Coroutine [Channel] (capacity = 512, [BufferOverflow.DROP_OLDEST])
 * and streams snapshots to disk in 5-second background chunks on [Dispatchers.IO] with
 * crash-safe hardware/app metadata headers. Zero disk I/O ever touches the main thread.
 */
@Singleton
class SessionLogger @Inject constructor(
    @ApplicationContext private val context: Context,
    private val metricsEngine: MetricsEngine,
    private val deviceDiagnosticManager: DeviceDiagnosticManager
) {
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _config = MutableStateFlow(SessionRecordingConfig())
    val config: StateFlow<SessionRecordingConfig> = _config.asStateFlow()

    private val _lastMetadata = MutableStateFlow<SessionMetadataHeader?>(null)
    val lastMetadata: StateFlow<SessionMetadataHeader?> = _lastMetadata.asStateFlow()

    private val _recordedSnapshots = MutableStateFlow<List<MetricsEngine.MetricsSnapshot>>(emptyList())
    val recordedSnapshots: StateFlow<List<MetricsEngine.MetricsSnapshot>> = _recordedSnapshots.asStateFlow()

    @Volatile private var _recordingStartTimestampMs: Long = 0L
    val recordingStartTimestampMs: Long get() = _recordingStartTimestampMs

    private var snapshotChannel: Channel<MetricsEngine.MetricsSnapshot>? = null
    private var collectorJob: Job? = null
    @Volatile private var writerJob: Job? = null
    @Volatile private var stopSignal: CompletableDeferred<Unit>? = null
    @Volatile private var activeSessionFile: File? = null
    private val recordedBuffer = ArrayDeque<MetricsEngine.MetricsSnapshot>(1800)
    private val bufferLock = Any()

    fun updateConfig(newConfig: SessionRecordingConfig) {
        _config.value = newConfig
        if (_isRecording.value) {
            val requiredModules = newConfig.selectedMetrics.flatMap { it.engineModules }.toSet() + MODULE_TOP_PROCESS
            metricsEngine.setScreenOverrideModules(requiredModules, requesterKey = REQUESTER_KEY)
        }
    }

    fun startRecording(customConfig: SessionRecordingConfig = _config.value) {
        if (_isRecording.value) return
        _config.value = customConfig

        val startMs = System.currentTimeMillis()
        _recordingStartTimestampMs = startMs

        synchronized(bufferLock) {
            recordedBuffer.clear()
            _recordedSnapshots.value = emptyList()
        }

        val requiredModules = customConfig.selectedMetrics
            .flatMap { it.engineModules }
            .toSet() + MODULE_TOP_PROCESS
        metricsEngine.setScreenOverrideModules(requiredModules, requesterKey = REQUESTER_KEY)

        val dir = File(context.filesDir, LOG_DIR).apply { mkdirs() }
        val fileTag = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(startMs)
        val file = File(dir, "framex_session_$fileTag.csv")
        activeSessionFile = file
        deleteOldRecordings(dir, keep = file)

        val channel = Channel<MetricsEngine.MetricsSnapshot>(
            capacity = CHANNEL_CAPACITY,
            onBufferOverflow = BufferOverflow.DROP_OLDEST
        )
        snapshotChannel = channel
        _lastMetadata.value = null
        val stop = CompletableDeferred<Unit>().also { stopSignal = it }
        _isRecording.value = true

        // Producer: non-blocking O(1) offer into ring-buffered channel on each new snapshot
        collectorJob = ioScope.launch {
            var lastSeenTimestamp = startMs - 1L
            metricsEngine.snapshotHistory.collect { history ->
                val latest = history.lastOrNull() ?: return@collect
                if (latest.timestampMs > lastSeenTimestamp) {
                    lastSeenTimestamp = latest.timestampMs
                    channel.trySend(latest)
                    // The full copy is only made while a screen is showing the recording.
                    val snapshotCopy = synchronized(bufferLock) {
                        if (recordedBuffer.size >= MAX_SESSION_SAMPLES) {
                            recordedBuffer.removeFirst()
                        }
                        recordedBuffer.add(latest)
                        if (_recordedSnapshots.subscriptionCount.value > 0) recordedBuffer.toList() else null
                    }
                    if (snapshotCopy != null) _recordedSnapshots.value = snapshotCopy
                }
            }
        }

        // Consumer: writes crash-safe header immediately and flushes chunks every 5 seconds
        writerJob = ioScope.launch {
            // Reading device properties starts a process, so the header is built off the caller's thread.
            val metadata = buildMetadataHeader(customConfig, startMs)
            _lastMetadata.value = metadata
            writeSessionStream(file, metadata, channel, stop)
        }
    }

    /** Stops recording and returns once the last rows are on disk. */
    suspend fun stopRecordingAndAwait() {
        val writer = writerJob
        stopRecording()
        writer?.join()
    }

    /** Keeps the newest recordings so they cannot grow without limit. */
    private fun deleteOldRecordings(dir: File, keep: File) {
        dir.listFiles().orEmpty()
            .filter { it != keep }
            .sortedByDescending { it.lastModified() }
            .drop(MAX_KEPT_RECORDINGS - 1)
            .forEach { if (!it.delete()) FrameXLog.w("Could not delete an old recording: ${it.name}") }
    }

    fun stopRecording() {
        if (!_isRecording.value) return
        _isRecording.value = false
        metricsEngine.setScreenOverrideModules(emptySet(), requesterKey = REQUESTER_KEY)
        collectorJob?.cancel()
        collectorJob = null
        // Copies were skipped while no screen was watching, so publish the whole recording now.
        _recordedSnapshots.value = synchronized(bufferLock) { recordedBuffer.toList() }
        snapshotChannel?.close()
        snapshotChannel = null
        // Wakes the writer so the last rows reach disk now, not after the next flush interval.
        stopSignal?.complete(Unit)
        stopSignal = null
    }

    private suspend fun writeSessionStream(
        file: File,
        metadata: SessionMetadataHeader,
        channel: Channel<MetricsEngine.MetricsSnapshot>,
        stop: CompletableDeferred<Unit>
    ) {
        val dateFormat = SimpleDateFormat(ROW_TIME_PATTERN, Locale.US)
        val chunkBuffer = ArrayList<MetricsEngine.MetricsSnapshot>(16)

        runCatching {
            BufferedWriter(OutputStreamWriter(FileOutputStream(file, false), Charsets.UTF_8), WRITER_BUFFER_BYTES).use { writer ->
                writeCrashSafeHeader(writer, metadata)
                writer.flush()

                while (kotlin.coroutines.coroutineContext.isActive) {
                    val stopped = withTimeoutOrNull(CHUNK_FLUSH_INTERVAL_MS) { stop.await() } != null
                    chunkBuffer.clear()
                    while (true) {
                        val item = channel.tryReceive().getOrNull() ?: break
                        chunkBuffer.add(item)
                    }
                    if (chunkBuffer.isNotEmpty()) {
                        for (snap in chunkBuffer) {
                            writer.write(formatCsvRow(dateFormat, snap))
                        }
                        writer.flush()
                    }
                    if (stopped || channel.isClosedForReceive) break
                }

                // Drain any remaining items after stopRecording() closes the channel
                while (true) {
                    val remaining = channel.tryReceive().getOrNull() ?: break
                    writer.write(formatCsvRow(dateFormat, remaining))
                }
                writer.flush()
            }
        }.onFailure { FrameXLog.e("Session log could not be written", it, tag = TAG) }
    }

    private fun writeCrashSafeHeader(writer: BufferedWriter, meta: SessionMetadataHeader) {
        writer.write("# FrameX Performance & Thermal Telemetry Session\n")
        writer.write("# Device Model: ${meta.deviceModel}\n")
        writer.write("# SoC Platform: ${meta.socIdentifier}\n")
        writer.write("# Android OS: ${meta.androidVersion} | Kernel: ${meta.kernelVersion}\n")
        meta.lastExitReason?.let { writer.write("# Last app exit: $it\n") }
        writer.write("# Display Max Refresh Rate: ${meta.maxRefreshRateHz} Hz\n")
        writer.write("# Target App: ${meta.targetAppLabel} (${meta.targetPackageName.ifEmpty { "system" }}) ${meta.targetAppVersion}\n")
        writer.write("# Session Start: ${meta.startTimeFormatted}\n")
        writer.write("# Recorded Metrics: ${meta.selectedMetrics.joinToString(",") { it.id }}\n")
        writer.write(
            "timestamp,fps,frame_time_ms,janky_frames,cpu_mhz,cpu_percent," +
                "cpu_cluster_eff_mhz,cpu_cluster_perf_mhz,cpu_cluster_ultra_mhz," +
                "ram_used_gb,ram_total_gb,battery_temp_c,battery_level_pct,power_watts," +
                "network_rx_kbps,network_tx_kbps,ping_ms," +
                "thermal_cpu_c,thermal_gpu_c,thermal_npu_c,thermal_skin_c,thermal_status,is_throttling," +
                "top_process,top_process_cpu_percent\n"
        )
    }

    private fun formatCsvRow(
        fmt: SimpleDateFormat,
        snap: MetricsEngine.MetricsSnapshot
    ): String {
        val s = snap.state
        return buildString(192) {
            append(fmt.format(snap.timestampMs)).append(',')
            append(s.fps).append(',')
            append(s.frameTimeMs).append(',')
            append(s.jankyFrames).append(',')
            append(s.cpuMhz).append(',')
            append(s.cpuPercentage ?: "").append(',')
            append(s.cpuClusterEffMhz ?: 0).append(',')
            append(s.cpuClusterPerfMhz ?: 0).append(',')
            append(s.cpuClusterUltraMhz ?: 0).append(',')
            append(String.format(Locale.US, "%.2f", s.ramUsedGb)).append(',')
            append(String.format(Locale.US, "%.2f", s.ramTotalGb)).append(',')
            append(String.format(Locale.US, "%.1f", s.batteryTempC)).append(',')
            append(s.batteryLevel).append(',')
            append(String.format(Locale.US, "%.2f", s.powerWatts)).append(',')
            append(String.format(Locale.US, "%.1f", s.networkRxKbps)).append(',')
            append(String.format(Locale.US, "%.1f", s.networkTxKbps)).append(',')
            append(s.pingMs).append(',')
            append(String.format(Locale.US, "%.1f", s.thermalCpuC)).append(',')
            append(String.format(Locale.US, "%.1f", s.thermalGpuC)).append(',')
            append(String.format(Locale.US, "%.1f", s.thermalNpuC)).append(',')
            append(String.format(Locale.US, "%.1f", s.thermalSkinC)).append(',')
            append(s.thermalStatus).append(',')
            append(s.isThrottling).append(',')
            append(s.topProcessName.orEmpty().replace(CSV_UNSAFE, ";")).append(',')
            append(String.format(Locale.US, "%.1f", s.topProcessCpuPercent)).append('\n')
        }
    }

    private fun lastExitReason(): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val manager = context.getSystemService(ActivityManager::class.java) ?: return null
        val exit = manager.getHistoricalProcessExitReasons(context.packageName, 0, 1).firstOrNull()
            ?: return null
        return "reason=${exit.reason} importance=${exit.importance} ${exit.description.orEmpty()}".trim()
    }

    private fun buildMetadataHeader(
        cfg: SessionRecordingConfig,
        startMs: Long
    ): SessionMetadataHeader {
        val kernel = System.getProperty("os.version") ?: "Unknown"
        val startFormatted = SimpleDateFormat(ROW_TIME_PATTERN, Locale.US).format(startMs)
        val maxHz = deviceDiagnosticManager.getMaxHardwareRefreshRate().toInt().coerceAtLeast(60)

        return SessionMetadataHeader(
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}",
            socIdentifier = deviceDiagnosticManager.socIdentifier(),
            androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            kernelVersion = kernel,
            maxRefreshRateHz = maxHz,
            targetAppLabel = cfg.targetAppLabel,
            targetPackageName = cfg.targetPackageName.orEmpty(),
            targetAppVersion = cfg.targetAppVersion,
            startTimeFormatted = startFormatted,
            selectedMetrics = cfg.selectedMetrics,
            lastExitReason = lastExitReason()
        )
    }

    /**
     * Returns a CSV of the session for sharing. A finished recording is already complete on
     * disk, so that file is returned as it is. While recording, the complete rows written so
     * far are copied, so the live file is never reopened. Only when the file is missing do the
     * samples held in memory (the latest hour) become the export.
     */
    suspend fun exportToFile(): File? = withContext(Dispatchers.IO) {
        val active = activeSessionFile
        if (!_isRecording.value && active != null) {
            withTimeoutOrNull(WRITER_JOIN_MS) { writerJob?.join() }
            if (active.length() > 0) return@withContext active
        }
        val dir = File(context.filesDir, LOG_DIR).apply { mkdirs() }
        val target = File(dir, "${active?.nameWithoutExtension ?: "framex_session"}_export.csv")
        if (active != null && copyCompleteRows(active, target)) return@withContext target
        writeMemoryExport(target)
    }

    /** Copies up to the last full line; the writer may have flushed half of the newest row. */
    private fun copyCompleteRows(source: File, target: File): Boolean {
        val bytes = runCatching { source.readBytes() }.getOrNull() ?: return false
        val end = bytes.lastIndexOf('\n'.code.toByte())
        if (end < 0) return false
        target.writeBytes(bytes.copyOf(end + 1))
        return true
    }

    private fun writeMemoryExport(target: File): File? {
        val snapshots = synchronized(bufferLock) { recordedBuffer.toList() }
            .ifEmpty {
                if (_recordingStartTimestampMs == 0L) emptyList()
                else metricsEngine.snapshotHistory.value.filter { it.timestampMs >= _recordingStartTimestampMs }
            }
        if (snapshots.isEmpty()) return null
        val meta = _lastMetadata.value ?: buildMetadataHeader(_config.value, _recordingStartTimestampMs)
        val dateFormat = SimpleDateFormat(ROW_TIME_PATTERN, Locale.US)
        BufferedWriter(OutputStreamWriter(FileOutputStream(target, false), Charsets.UTF_8), WRITER_BUFFER_BYTES)
            .use { writer ->
                writeCrashSafeHeader(writer, meta)
                for (snap in snapshots) writer.write(formatCsvRow(dateFormat, snap))
            }
        return target
    }

    companion object {
        private const val TAG = "SessionLogger"
        private const val LOG_DIR = "session_logs"
        private const val MAX_KEPT_RECORDINGS = 20
        private const val WRITER_BUFFER_BYTES = 8192
        private const val WRITER_JOIN_MS = 3_000L
        private const val ROW_TIME_PATTERN = "yyyy-MM-dd HH:mm:ss"
        internal val CSV_UNSAFE = Regex("[,\"\\r\\n]")
        private const val REQUESTER_KEY = SESSION_LOG_REQUESTER
        private const val CHANNEL_CAPACITY = 512
        private const val CHUNK_FLUSH_INTERVAL_MS = 5_000L
        private const val MAX_SESSION_SAMPLES = 3600
    }
}
