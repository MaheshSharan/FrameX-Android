package com.framex.app.sessions

import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.Mutex
import androidx.datastore.preferences.core.stringPreferencesKey
import android.content.Context
import com.framex.app.metrics.MetricsEngine
import com.framex.app.repository.FrameXPreferenceStore
import com.framex.app.utils.FrameXLog
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Saved Gaming Mode sessions, newest first and capped at [MAX_SESSIONS]. Summaries live in the
 * preference store for the lists; each timeline is a CSV file under [TIMELINE_DIR], removed
 * together with its summary.
 */
@Singleton
class SessionHistoryRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val store: FrameXPreferenceStore
) {
    private val _sessions = MutableStateFlow(decode(store.getString(KEY, null)))
    val sessions: StateFlow<List<GameSessionSummary>> = _sessions.asStateFlow()

    /** add and clear read the list and write it back; one at a time keeps both steps together. */
    private val writeLock = Mutex()

    init {
        // The store may not have loaded when this is built; the list follows it once it has.
        store.observeKey(KEY) { prefs -> _sessions.value = decode(prefs[stringPreferencesKey(KEY)]) }
    }

    private val timelineDir: File get() = File(context.filesDir, TIMELINE_DIR)

    fun find(startedAtMs: Long): GameSessionSummary? = _sessions.value.firstOrNull { it.startedAtMs == startedAtMs }

    /** File of the session's timeline; it may not exist for sessions saved without one. */
    fun timelineFile(startedAtMs: Long): File = File(timelineDir, "$startedAtMs.csv")

    suspend fun add(summary: GameSessionSummary, timeline: List<MetricsEngine.MetricsSnapshot>) = writeLock.withLock {
        // Never write before the saved list is known, or an early save would replace it.
        store.awaitLoaded()
        withContext(Dispatchers.IO) {
            runCatching {
                timelineDir.mkdirs()
                timelineFile(summary.startedAtMs).writeText(SessionTimelineCodec.encode(summary.startedAtMs, timeline))
            }.onFailure { FrameXLog.e("Session timeline not saved", it, tag = TAG) }
        }
        val kept = (listOf(summary) + _sessions.value).take(MAX_SESSIONS)
        val dropped = _sessions.value.filter { old -> kept.none { it.startedAtMs == old.startedAtMs } }
        save(kept)
        withContext(Dispatchers.IO) { dropped.forEach { timelineFile(it.startedAtMs).delete() } }
    }

    suspend fun timeline(startedAtMs: Long): List<MetricsEngine.MetricsSnapshot> = withContext(Dispatchers.IO) {
        val file = timelineFile(startedAtMs)
        if (!file.exists()) return@withContext emptyList()
        runCatching { SessionTimelineCodec.decode(startedAtMs, file.readText()) }
            .onFailure { FrameXLog.w("Session timeline unreadable", it, tag = TAG) }
            .getOrDefault(emptyList())
    }

    suspend fun clear() = writeLock.withLock {
        store.awaitLoaded()
        save(emptyList())
        withContext(Dispatchers.IO) { timelineDir.deleteRecursively() }
    }

    // Earlier builds also kept sessions without a game; those are not shown any more.
    private fun decode(json: String?): List<GameSessionSummary> =
        SessionSummaryJson.decode(json).filter { it.packageName.isNotEmpty() }

    private fun save(list: List<GameSessionSummary>) {
        _sessions.value = list
        store.putString(KEY, SessionSummaryJson.encode(list))
    }

    private companion object {
        const val TAG = "SessionHistory"
        const val KEY = "session_summaries"
        const val TIMELINE_DIR = "session_history"
        const val MAX_SESSIONS = 50
    }
}
