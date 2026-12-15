package com.primemonir.loader.core

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

class RootShellManagerExecutionTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun hasPosixSh(): Boolean = File("/bin/sh").exists() || File("/usr/bin/sh").exists()
    private fun shPath(): String = if (File("/bin/sh").exists()) "/bin/sh" else "/usr/bin/sh"

    @Test
    fun enforcesHardTimeoutAndTerminatesHangingProcess() = runBlocking {
        assumeTrue("POSIX /bin/sh required for subprocess timeout test", hasPosixSh())
        val marker = File(tempFolder.root, "timeout_leaked.marker")
        val res = RootShellManager.runBoundedProcess(
            argv = listOf(shPath(), "-c", "echo started; sleep 10; touch '${marker.absolutePath}'"),
            timeoutMs = 300L
        )
        assertTrue(res.timedOut)
        assertFalse(res.succeeded)
        assertEquals(124, res.exitCode)
        assertTrue(res.durationMs < 4000L)
        assertTrue(res.stderr.any { it.contains("timed out", ignoreCase = true) })
        assertFalse("Timed-out child must not complete work after timeout", marker.exists())
    }

    @Test
    fun propagatesCoroutineCancellationAndCleansUpSubprocess() = runBlocking {
        assumeTrue("POSIX /bin/sh required for subprocess cancellation test", hasPosixSh())
        val marker = File(tempFolder.root, "cancelled_leaked.marker")
        var cancelled = false
        val job = launch {
            try {
                RootShellManager.runBoundedProcess(
                    argv = listOf(shPath(), "-c", "sleep 2; touch '${marker.absolutePath}'"),
                    timeoutMs = 8000L
                )
            } catch (_: CancellationException) {
                cancelled = true
            }
        }
        delay(200L)
        job.cancel()
        job.join()
        assertTrue(cancelled)
        delay(400L)
        assertFalse("Cancelled subprocess must not survive to write marker", marker.exists())
    }

    @Test
    fun truncatesOversizedStdoutAndStderrSafely() = runBlocking {
        val payload = (1..300).joinToString("\n") { "output_line_$it" }
        val trunc = AtomicBoolean(false)
        val lines = RootShellManager.readBoundedStream(
            stream = ByteArrayInputStream(payload.toByteArray()),
            maxBytes = 200, maxLines = 15, truncatedFlag = trunc
        )
        assertTrue(trunc.get())
        assertTrue(lines.size <= 15)

        if (hasPosixSh()) {
            val res = RootShellManager.runBoundedProcess(
                argv = listOf(shPath(), "-c", "i=0; while [ \$i -lt 500 ]; do echo line_\$i; i=\$((i+1)); done"),
                timeoutMs = 4000L, maxBytesPerStream = 256, maxLinesPerStream = 10
            )
            assertTrue(res.succeeded)
            assertTrue(res.stdoutTruncated)
            assertTrue(res.stdout.size <= 10)
        }
    }
}
