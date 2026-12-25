package com.framex.app.metrics

import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SessionLogFilesIntegrationTest {

    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun anUnsafeProcessNameStaysInOneCellOfOneRow() {
        val state = MetricsState(topProcessName = "my,app\n\"x\"\r")
        val row = SessionLogFiles.formatRow(
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US),
            MetricsEngine.MetricsSnapshot(1_000L, state)
        )
        val file = folder.newFile("rows.csv").apply { writeText(row) }

        val cells = file.readLines().single().split(',')

        assertEquals(COLUMNS, cells.size)
        assertEquals("my;app;;x;;", cells[COLUMNS - 2])
    }

    @Test
    fun onlyTheNewestRecordingsAreKeptIncludingTheLiveOne() {
        val old = List(5) { i ->
            folder.newFile("s$i.csv").apply { setLastModified((i + 1) * 10_000L) }
        }
        val live = folder.newFile("live.csv").apply { setLastModified(1_000L) }

        SessionLogFiles.deleteOldRecordings(folder.root, keep = live, maxKept = 3)

        val left = folder.root.list().orEmpty().toSet()
        assertEquals(setOf("live.csv", old[4].name, old[3].name), left)
    }

    @Test
    fun exportOfALiveRecordingStopsAtTheLastCompleteRow() {
        val source = folder.newFile("live.csv").apply { writeText("a,1\nb,2\nc,") }
        val target = File(folder.root, "export.csv")

        assertTrue(SessionLogFiles.copyCompleteRows(source, target))
        assertEquals("a,1\nb,2\n", target.readText())
    }

    @Test
    fun aRecordingWithoutACompleteRowIsNotExported() {
        val source = folder.newFile("live.csv").apply { writeText("half") }
        val target = File(folder.root, "export.csv")

        assertFalse(SessionLogFiles.copyCompleteRows(source, target))
        assertFalse(target.exists())
    }

    private companion object {
        const val COLUMNS = 25
    }
}
