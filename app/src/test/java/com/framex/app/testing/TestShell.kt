package com.framex.app.testing

import java.io.File
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue

/** The local POSIX shell behind the shell tests. Missing shells fail in CI and skip elsewhere. */
internal object TestShell {

    private val found: String? by lazy {
        val fixed = listOf("/bin/sh", "C:/Program Files/Git/usr/bin/sh.exe")
        val onPath = System.getenv("PATH").orEmpty().split(File.pathSeparatorChar)
            .flatMap { listOf("$it/sh", "$it/sh.exe") }
        (fixed + onPath).firstOrNull { File(it).isFile }
    }

    fun require(): String {
        val shell = found
        if (shell == null && System.getenv("CI") != null) fail("CI needs a POSIX shell for this test")
        assumeTrue("No POSIX shell; install Git for Windows to run this test", shell != null)
        return checkNotNull(shell)
    }

    /**
     * A command that starts a shell with [first] ahead of the standard tools on PATH. It goes
     * through a script file because quoting inline arguments differs between platforms.
     */
    fun command(first: File): List<String> {
        val launcher = File(first, "launch.sh")
        launcher.writeText(
            "PATH=\"/usr/bin:/bin:\$PATH\"\n" +
                "PATH=\"\$(cd \"\$(dirname \"\$0\")\" && pwd):\$PATH\"\n" +
                "export PATH\n" +
                "exec sh\n"
        )
        return listOf(require(), launcher.invariantSeparatorsPath)
    }

    /** The uid the shell reports, which is what a root shell session is verified against. */
    fun uid(command: List<String>): String {
        val process = ProcessBuilder(command).redirectErrorStream(true).start()
        process.outputStream.bufferedWriter().use { it.write("id -u\n") }
        return process.inputStream.bufferedReader().use { it.readText() }.trim()
    }
}
