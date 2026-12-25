package com.framex.app.privilege.root

import com.framex.app.testing.TestShell
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RootShellCancellationIntegrationTest {

    @get:Rule
    val folder = TemporaryFolder()

    /** The su stand-in never answers the uid check, like a grant dialog nobody has answered. */
    @Test
    fun cancellingTheFirstRequestKillsTheUnverifiedShell() = runBlocking {
        val beat = File(folder.root, "beat")
        val script = File(folder.root, "su.sh")
        script.writeText(
            "PATH=\"/usr/bin:/bin:\$PATH\"\n" +
                "while :; do echo x >> '${beat.invariantSeparatorsPath}'; sleep 0.1; done\n"
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val shell = RootShell(listOf(listOf(TestShell.require(), script.invariantSeparatorsPath)), scope)
        try {
            val request = launch(Dispatchers.IO) { shell.open() }
            withTimeout(START_WAIT_MS) { while (beat.length() == 0L) delay(20) }

            request.cancelAndJoin()
            delay(SETTLE_MS)
            val afterCancel = beat.length()
            delay(SETTLE_MS)

            assertEquals("the shell is still running", afterCancel, beat.length())
        } finally {
            scope.cancel()
        }
    }

    private companion object {
        const val START_WAIT_MS = 5_000L
        const val SETTLE_MS = 500L
    }
}
