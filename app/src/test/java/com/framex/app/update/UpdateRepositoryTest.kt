package com.framex.app.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.MessageDigest

class UpdateRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun repo(installed: String = "1.6.1") = UpdateRepository(folder.root, installed)

    private fun sha(bytes: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun apk(version: String, content: String = "apk"): File =
        File(folder.root, "FrameX_v$version.apk").apply { writeText(content) }

    @Test
    fun cachedApk_withMatchingChecksum_isUsed() {
        val file = apk("1.6.2", "payload")
        assertEquals(file, repo().getCachedApkIfValid("1.6.2", sha("payload".toByteArray())))
    }

    @Test
    fun cachedApk_withWrongChecksum_isDeleted() {
        val file = apk("1.6.2", "payload")
        assertNull(repo().getCachedApkIfValid("1.6.2", "0".repeat(64)))
        assertFalse(file.exists())
    }

    @Test
    fun partFile_isNeverTreatedAsACachedApk() {
        File(folder.root, "FrameX_v1.6.2.apk.part").writeText("half")
        assertNull(repo().getCachedApkIfValid("1.6.2", null))
    }

    @Test
    fun cleanup_removesPartFilesAndVersionsThatAreNotNewer() {
        File(folder.root, "FrameX_v1.6.2.apk.part").writeText("half")
        val old = apk("1.6.1")
        val newer = apk("1.6.3")

        repo().cleanupStaleUpdateApks()

        assertFalse(File(folder.root, "FrameX_v1.6.2.apk.part").exists())
        assertFalse(old.exists())
        assertTrue(newer.exists())
    }

    @Test
    fun parseRelease_prefersTheReleaseApk_andSplitsOutTheChecksum() {
        val hash = "a".repeat(64)
        val json = """
            {"tag_name":"v1.6.2","body":"Fixes\nSHA-256: $hash","assets":[
              {"name":"FrameX_v1.6.2-debug.apk","browser_download_url":"https://x/debug","size":1},
              {"name":"FrameX_v1.6.2-release.apk","browser_download_url":"https://x/release","size":2}]}
        """.trimIndent()

        val info = UpdateRepository.parseRelease(json, "1.6.1")

        assertEquals("https://x/release", info?.downloadUrl)
        assertEquals(hash, info?.sha256)
        assertEquals("Fixes", info?.releaseNotes)
        assertEquals("1.6.2", info?.versionName)
        assertTrue(info?.isUpdateAvailable == true)
    }

    @Test
    fun parseRelease_withoutAnApkAsset_isNull() {
        val json = """{"tag_name":"v1.6.2","body":"x","assets":[{"name":"notes.txt","browser_download_url":"u"}]}"""
        assertNull(UpdateRepository.parseRelease(json, "1.6.1"))
    }

    @Test
    fun parseRelease_sameVersion_isNotAnUpdate() {
        val json = """{"tag_name":"v1.6.1","body":"x","assets":[{"name":"a.apk","browser_download_url":"u"}]}"""
        assertFalse(UpdateRepository.parseRelease(json, "1.6.1")?.isUpdateAvailable == true)
    }
}
