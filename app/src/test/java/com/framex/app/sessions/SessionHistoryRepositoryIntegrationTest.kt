package com.framex.app.sessions

import com.framex.app.metrics.MetricsEngine
import com.framex.app.metrics.MetricsState
import com.framex.app.repository.FrameXPreferenceStore
import com.framex.app.testing.RealDataStore
import com.framex.app.testing.TestContext
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SessionHistoryRepositoryIntegrationTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun repository(store: FrameXPreferenceStore = FrameXPreferenceStore()) =
        SessionHistoryRepository(TestContext(folder.root), store)

    private fun summary(at: Long) = GameSessionSummary(at, 60, "com.game", "Game", 60, 40, 1)

    private fun timeline(at: Long) =
        listOf(MetricsEngine.MetricsSnapshot(at + 1_000, MetricsState(fps = 58)))

    @Test
    fun aSavedSessionKeepsItsTimelineUntilHistoryIsCleared() = runBlocking {
        val history = repository()

        history.add(summary(1_000), timeline(1_000))

        assertEquals(listOf(summary(1_000)), history.sessions.value)
        assertEquals(58, history.timeline(1_000).single().state.fps)

        history.clear()
        assertTrue(history.sessions.value.isEmpty())
        assertFalse(history.timelineFile(1_000).exists())
    }

    @Test
    fun onlyTheNewestFiftyAreKeptAndDroppedTimelinesAreDeleted() = runBlocking {
        val history = repository()

        for (at in 1L..51L) history.add(summary(at), timeline(at))

        assertEquals(50, history.sessions.value.size)
        assertEquals(51L, history.sessions.value.first().startedAtMs)
        assertFalse(history.timelineFile(1).exists())
        assertTrue(history.timelineFile(2).exists())
    }

    @Test
    fun savingRightAfterStartDoesNotReplaceTheSavedList() = runBlocking {
        RealDataStore.assumeRewritable()
        val file = File(folder.root, "test.preferences_pb")
        val first = RealDataStore(file)
        val firstStore = FrameXPreferenceStore(first.dataStore)
        repository(firstStore).add(summary(1_000), timeline(1_000))
        assertTrue(firstStore.flush())
        first.close()

        val second = RealDataStore(file)
        val secondStore = FrameXPreferenceStore(second.dataStore)
        val history = repository(secondStore)
        history.add(summary(2_000), timeline(2_000))

        val saved = withTimeout(LOAD_WAIT_MS) { history.sessions.first { it.size == 2 } }
        assertEquals(listOf(2_000L, 1_000L), saved.map { it.startedAtMs })
        second.close()
    }

    private companion object {
        const val LOAD_WAIT_MS = 5_000L
    }
}
