package com.primemonir.loader.core

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream

class UpdateCheckerVerificationTest {

    private val validHash = "a".repeat(64)
    private val trustedCert = UpdateChecker.TRUSTED_PUBLISHER_CERT_SHA256

    @Test
    fun rejectsMissingAndMalformedSha256() {
        assertNull(UpdateChecker.parseAndValidateSha256(""))
        assertNull(UpdateChecker.parseAndValidateSha256("not-a-valid-hash  app.apk"))
        assertEquals(validHash, UpdateChecker.parseAndValidateSha256("$validHash  PrimeLoader-v1.0.2-universal.apk"))
        assertTrue(UpdateChecker.verifySha256Match(validHash, validHash.uppercase()))
        assertFalse(UpdateChecker.verifySha256Match("b".repeat(64), validHash))
    }

    @Test
    fun validatesPackageIdentityMonotonicVersionAndSigningContinuity() {
        assertTrue(UpdateChecker.validateApkMetadataAndSignature("com.primemonir.loader", "com.primemonir.loader", 103L, 102L, "1.0.3", setOf(trustedCert), setOf(trustedCert)).first)
        assertFalse(UpdateChecker.validateApkMetadataAndSignature("com.evil.loader", "com.primemonir.loader", 103L, 102L, "1.0.3", setOf(trustedCert), setOf(trustedCert)).first)
        val (downgradeOk, downgradeMsg) = UpdateChecker.validateApkMetadataAndSignature("com.primemonir.loader", "com.primemonir.loader", 101L, 102L, "1.0.1", setOf(trustedCert), setOf(trustedCert))
        assertFalse(downgradeOk); assertTrue(downgradeMsg.contains("downgrade", ignoreCase = true))
        val (sameVerOk, _) = UpdateChecker.validateApkMetadataAndSignature("com.primemonir.loader", "com.primemonir.loader", 102L, 102L, "1.0.2", setOf(trustedCert), setOf(trustedCert))
        assertFalse(sameVerOk)
        val (emptyCertOk, _) = UpdateChecker.validateApkMetadataAndSignature("com.primemonir.loader", "com.primemonir.loader", 103L, 102L, "1.0.3", emptySet(), setOf(trustedCert))
        assertFalse(emptyCertOk)
        val (mismatchOk, mismatchMsg) = UpdateChecker.validateApkMetadataAndSignature("com.primemonir.loader", "com.primemonir.loader", 103L, 102L, "1.0.3", setOf("F".repeat(64)), setOf(trustedCert))
        assertFalse(mismatchOk); assertTrue(mismatchMsg.contains("Untrusted", ignoreCase = true))
    }

    @Test
    fun validatesTrustedHostsAndBlocksUnsafeRedirectsAndLoops() {
        assertTrue(UpdateChecker.validateTrustedOtaUrl("https://github.com/primemonir/Prime-Loader/releases/download/v1.0.2/app.apk").first)
        assertFalse(UpdateChecker.validateTrustedOtaUrl("http://github.com/primemonir/Prime-Loader/app.apk").first)
        assertFalse(UpdateChecker.validateTrustedOtaUrl("https://evil.example.com/app.apk").first)
        assertFalse(UpdateChecker.validateTrustedOtaUrl("https://attacker@github.com/primemonir/Prime-Loader/app.apk").first)
        assertNotNull(UpdateChecker.resolveAndValidateRedirect("https://github.com/a/b", "https://objects.githubusercontent.com/asset/app.apk", 0).first)
        assertNull(UpdateChecker.resolveAndValidateRedirect("https://github.com/a/b", "https://untrusted.attacker.io/app.apk", 0).first)
        assertNull(UpdateChecker.resolveAndValidateRedirect("https://github.com/a/b", "https://github.com/a/c", UpdateChecker.MAX_REDIRECTS).first)
    }

    @Test
    fun rejectsOversizedDownloadStreams() = runTest {
        val (_, err) = UpdateChecker.copyBoundedStream(ByteArrayInputStream(ByteArray(64 * 1024) { 1 }), 16 * 1024L) { _, _, _ -> }
        assertNotNull(err)
        assertTrue(err!!.contains("exceeded", ignoreCase = true))
    }

    @Test
    fun handlesUnknownContentLengthProgressWithoutJumpingTo95Percent() {
        val p1 = UpdateChecker.computeDownloadProgressPercent(downloadedBytes = 16_384L, declaredContentLength = -1L)
        assertTrue(p1 in 1..5)
        val pKnown = UpdateChecker.computeDownloadProgressPercent(downloadedBytes = 5_000_000L, declaredContentLength = 10_000_000L)
        assertEquals(47, pKnown)
    }

    @Test
    fun copyBoundedStreamAbortsImmediatelyOnCancellation() = runTest {
        var cancelled = false
        val bigData = ByteArray(128 * 1024) { 7 }
        try {
            copyBoundedStreamHelper(bigData)
        } catch (_: CancellationException) {
            cancelled = true
        }
        assertTrue(cancelled)
    }

    private suspend fun copyBoundedStreamHelper(data: ByteArray) {
        var chunks = 0
        kotlinx.coroutines.coroutineScope {
            UpdateChecker.copyBoundedStream(ByteArrayInputStream(data), 1024L * 1024L) { _, _, _ ->
                chunks++
                if (chunks == 1) cancel("Simulated user cancellation")
            }
        }
    }
}
