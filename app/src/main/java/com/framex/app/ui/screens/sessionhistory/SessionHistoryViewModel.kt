package com.framex.app.ui.screens.sessionhistory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.framex.app.sessions.GameSessionSummary
import com.framex.app.sessions.SessionHistoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SessionHistoryViewModel @Inject constructor(
    private val history: SessionHistoryRepository
) : ViewModel() {

    val sessions: StateFlow<List<GameSessionSummary>> = history.sessions

    fun clear() {
        viewModelScope.launch { history.clear() }
    }
}
