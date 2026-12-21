package com.framex.app.sessions

import com.framex.app.repository.FrameXPreferenceStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** The saved session summaries, newest first and capped, kept in the preference store. */
@Singleton
class SessionHistoryRepository @Inject constructor(
    private val store: FrameXPreferenceStore
) {
    private val _sessions = MutableStateFlow(SessionSummaryJson.decode(store.getString(KEY, null)))
    val sessions: StateFlow<List<GameSessionSummary>> = _sessions.asStateFlow()

    fun add(summary: GameSessionSummary) = save((listOf(summary) + _sessions.value).take(MAX_SESSIONS))

    fun clear() = save(emptyList())

    private fun save(list: List<GameSessionSummary>) {
        _sessions.value = list
        store.putString(KEY, SessionSummaryJson.encode(list))
    }

    private companion object {
        const val KEY = "session_summaries"
        const val MAX_SESSIONS = 50
    }
}
