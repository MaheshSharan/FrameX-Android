package com.framex.app.ui.screens.sessionhistory

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Stateful wrapper for the full list of saved Gaming Mode sessions. */
@Composable
fun SessionHistoryRoute(
    onNavigateBack: () -> Unit,
    onOpenSession: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SessionHistoryViewModel = hiltViewModel()
) {
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    SessionHistoryScreen(
        sessions = sessions,
        onClear = viewModel::clear,
        onOpenSession = onOpenSession,
        onNavigateBack = onNavigateBack,
        modifier = modifier
    )
}
