package com.framex.app.update

import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.security.MessageDigest
import kotlin.concurrent.thread
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** The whole download, from a local HTTP server to the verified file on disk. */
class UpdateDownloadIntegrationTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val body = ByteArray(100_000) { (it % 251).toByte() }
    private val checksum = MessageDigest.getInstance("SHA-256").digest(body)
        .joinToString("") { "%02x".format(it) }
    private var server: ServerSocket? = null

    @After
    fun tearDown() {
        server?.close()
    }

    /** Answers one request; [declared] larger than the body cuts the download short. */
    private fun serve(declared: Int = body.size): String {
        val socket = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
        server = socket
        thread(isDaemon = true) {
            try {
                socket.accept().use { client ->
                    val request = client.getInputStream().bufferedReader()
                    while (!request.readLine().isNullOrEmpty()) Unit
                    val head = "HTTP/1.1 200 OK\r\nContent-Length: $declared\r\nConnection: close\r\n\r\n"
                    client.getOutputStream().apply {
                        write(head.toByteArray())
                        write(body)
                        flush()
                    }
                }
            } catch (e: IOException) {
                println("Test server closed: ${e.message}")
            }
        }
        return "http://127.0.0.1:${socket.localPort}/app.apk"
    }

    private fun repository() = UpdateRepository(folder.root, "1.0.0", downloadProtocol = "http")

    private fun finish(repository: UpdateRepository, url: String, sha: String?): DownloadState = runBlocking {
        repository.startDownload(url, "2.0.0", sha)
        withTimeout(DOWNLOAD_WAIT_MS) {
            repository.downloadState.first { it is DownloadState.Completed || it is DownloadState.Failed }
        }
    }

    private fun savedFiles(): List<String> = folder.root.list().orEmpty().toList()

    @Test
    fun aMatchingDownloadIsStoredUnderItsVersion() {
        val state = finish(repository(), serve(), checksum)

        val apk = File(folder.root, "FrameX_v2.0.0.apk")
        assertEquals(apk, (state as DownloadState.Completed).apkFile)
        assertTrue(apk.readBytes().contentEquals(body))
        assertEquals(listOf(apk.name), savedFiles())
    }

    @Test
    fun aWrongChecksumLeavesNothingBehind() {
        val state = finish(repository(), serve(), "0".repeat(64))

        assertTrue((state as DownloadState.Failed).error.contains("mismatch"))
        assertEquals(emptyList<String>(), savedFiles())
    }

    @Test
    fun aReleaseWithoutAChecksumIsRejected() {
        val state = finish(repository(), serve(), null)

        assertTrue(state is DownloadState.Failed)
        assertEquals(emptyList<String>(), savedFiles())
    }

    @Test
    fun aTruncatedDownloadIsRejected() {
        val state = finish(repository(), serve(declared = body.size + 500), checksum)

        assertTrue(state is DownloadState.Failed)
        assertEquals(emptyList<String>(), savedFiles())
    }

    @Test
    fun plainHttpIsRefusedOutsideTests() {
        val state = finish(UpdateRepository(folder.root, "1.0.0"), serve(), checksum)

        assertEquals(DownloadState.Failed("Unsupported download address"), state)
    }

    private companion object {
        const val DOWNLOAD_WAIT_MS = 10_000L
    }
}
