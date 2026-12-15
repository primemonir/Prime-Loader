package com.primemonir.loader.core

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.Signature
import java.util.Base64
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ModuleTrustManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val validProp = "id=prime_test_mod\nname=Prime Test\nversion=1.2.0\nversionCode=120\nauthor=Prime\n"

    private fun createZip(name: String, entries: List<Pair<String, ByteArray>>): File {
        val f = tempFolder.newFile(name)
        ZipOutputStream(f.outputStream()).use { zos ->
            entries.forEach { (k, v) -> zos.putNextEntry(ZipEntry(k)); zos.write(v); zos.closeEntry() }
        }
        return f
    }

    private fun sha256Hex(file: File): String =
        MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }

    private fun generateRsaKeyPair(): KeyPair =
        KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()

    private fun createSignedPlmod(
        name: String,
        keyPair: KeyPair,
        keyId: String,
        tamperSig: Boolean = false,
        tamperInnerPayload: Boolean = false,
        extraEntry: Pair<String, ByteArray>? = null
    ): File {
        val innerZip = createZip("${name}_inner.zip", listOf("module.prop" to validProp.toByteArray(), "service.sh" to "#!/system/bin/sh\nexit 0\n".toByteArray()))
        val metaJson = JSONObject().apply {
            put("formatVersion", 1); put("moduleId", "prime_test_mod"); put("name", "Prime Test")
            put("version", "1.2.0"); put("publisherKeyId", keyId); put("payloadSha256", sha256Hex(innerZip))
        }.toString().toByteArray(Charsets.UTF_8)
        val sigBytes = Signature.getInstance("SHA256withRSA").apply { initSign(keyPair.private); update(metaJson) }.sign()
        if (tamperSig) sigBytes[0] = (sigBytes[0].toInt() xor 0xFF).toByte()
        val payloadBytes = if (tamperInnerPayload) {
            createZip("${name}_evil_inner.zip", listOf("module.prop" to validProp.toByteArray(), "service.sh" to "#!/system/bin/sh\necho evil\n".toByteArray())).readBytes()
        } else innerZip.readBytes()

        val outerEntries = mutableListOf(
            "PLMOD-META/plmod.json" to metaJson,
            "PLMOD-META/signature.sig" to Base64.getEncoder().encodeToString(sigBytes).toByteArray(Charsets.UTF_8),
            "payload.zip" to payloadBytes
        )
        if (extraEntry != null) outerEntries.add(extraEntry)
        return createZip(name, outerEntries)
    }

    @Test
    fun verifiesValidSignedPlmodAndExtractsWithShaVerification() {
        val kp = generateRsaKeyPair()
        val spki = Base64.getEncoder().encodeToString(kp.public.encoded)
        val reg = PublisherKeyRegistry(listOf(TrustedPublisherKey("pub_active", "Trusted Pub", "RSA", "SHA256withRSA", spkiBase64 = spki)))
        val plmod = createSignedPlmod("valid.plmod", kp, "pub_active")
        val rep = ModuleTrustManager.inspectModulePackage(plmod, "valid.plmod", false, reg)
        assertEquals("PLMOD", rep.packageFormat)
        assertEquals(PublisherAuthStatus.VERIFIED_TRUSTED_PUBLISHER, rep.publisherAuth)
        assertEquals(ModuleTrustLevel.TRUSTED_SIGNED, rep.trustLevel)
        assertEquals(CodeSafetyAssurance.NOT_AUTOMATICALLY_VERIFIABLE, rep.codeSafety)
        assertTrue(rep.isAllowedToInstall)
        assertEquals(64, rep.innerPayloadSha256.length)

        val outGood = File(tempFolder.root, "out_good.zip")
        assertTrue(ModuleTrustManager.extractPlmodPayload(plmod, outGood, rep.innerPayloadSha256))
        assertTrue(outGood.exists())

        val outBad = File(tempFolder.root, "out_bad.zip")
        assertFalse(ModuleTrustManager.extractPlmodPayload(plmod, outBad, "0".repeat(64)))
        assertFalse(outBad.exists())
    }

    @Test
    fun rejectsRevokedPublisherAndInvalidSignatureEvenInReviewOnlyMode() {
        val kp = generateRsaKeyPair()
        val spki = Base64.getEncoder().encodeToString(kp.public.encoded)
        val revokedReg = PublisherKeyRegistry(listOf(TrustedPublisherKey("pub_rev", "Revoked", "RSA", "SHA256withRSA", spkiBase64 = spki, revoked = true, revocationReason = "Compromised")))
        val revRep = ModuleTrustManager.inspectModulePackage(createSignedPlmod("rev.plmod", kp, "pub_rev"), "rev.plmod", true, revokedReg)
        assertEquals(PublisherAuthStatus.REVOKED_PUBLISHER, revRep.publisherAuth)
        assertEquals(ModuleTrustLevel.REJECTED, revRep.trustLevel)
        assertFalse(revRep.isAllowedToInstall)

        val activeReg = PublisherKeyRegistry(listOf(TrustedPublisherKey("pub_active", "Active", "RSA", "SHA256withRSA", spkiBase64 = spki)))
        val tampRep = ModuleTrustManager.inspectModulePackage(createSignedPlmod("tamp.plmod", kp, "pub_active", tamperSig = true), "tamp.plmod", true, activeReg)
        assertEquals(PublisherAuthStatus.INVALID_SIGNATURE, tampRep.publisherAuth)
        assertEquals(ModuleTrustLevel.REJECTED, tampRep.trustLevel)
        assertFalse(tampRep.isAllowedToInstall)
    }

    @Test
    fun rejectsTamperedInnerPayloadAndUnauthenticatedExtraEntriesInPlmod() {
        val kp = generateRsaKeyPair()
        val spki = Base64.getEncoder().encodeToString(kp.public.encoded)
        val reg = PublisherKeyRegistry(listOf(TrustedPublisherKey("pub_active", "Active", "RSA", "SHA256withRSA", spkiBase64 = spki)))

        val tamperedPayload = createSignedPlmod("tamp_inner.plmod", kp, "pub_active", tamperInnerPayload = true)
        val rep1 = ModuleTrustManager.inspectModulePackage(tamperedPayload, "tamp_inner.plmod", true, reg)
        assertEquals(ModuleTrustLevel.REJECTED, rep1.trustLevel)
        assertTrue(rep1.rejectionReason.contains("SHA-256", ignoreCase = true))

        val extraFile = createSignedPlmod("extra_entry.plmod", kp, "pub_active", extraEntry = "sneaky.sh" to "echo hi".toByteArray())
        val rep2 = ModuleTrustManager.inspectModulePackage(extraFile, "extra_entry.plmod", true, reg)
        assertEquals(ModuleTrustLevel.REJECTED, rep2.trustLevel)
        assertTrue(rep2.rejectionReason.contains("Unexpected unauthenticated entry", ignoreCase = true))
    }

    @Test
    fun rejectsUnknownPublisherAndUnsignedStandardZipByDefault() {
        val kp = generateRsaKeyPair()
        val emptyReg = PublisherKeyRegistry(emptyList())
        val unkRep = ModuleTrustManager.inspectModulePackage(createSignedPlmod("unk.plmod", kp, "unknown_key"), "unk.plmod", false, emptyReg)
        assertEquals(PublisherAuthStatus.UNTRUSTED_PUBLISHER, unkRep.publisherAuth)
        assertFalse(unkRep.isAllowedToInstall)

        val stdZip = createZip("std.zip", listOf("module.prop" to validProp.toByteArray()))
        val stdDef = ModuleTrustManager.inspectModulePackage(stdZip, "std.zip", false, emptyReg)
        assertEquals(PublisherAuthStatus.UNSIGNED_STANDARD_ZIP, stdDef.publisherAuth)
        assertFalse(stdDef.isAllowedToInstall)

        val stdRev = ModuleTrustManager.inspectModulePackage(stdZip, "std.zip", true, emptyReg)
        assertEquals(ModuleTrustLevel.UNVERIFIED_REVIEW_ONLY, stdRev.trustLevel)
        assertTrue(stdRev.isAllowedToInstall)
    }

    @Test
    fun rejectsDuplicateManifestZipBombAndPathTraversalWithSpecificReasons() {
        val dupZip = createZip("dup.zip", listOf("module.prop" to validProp.toByteArray(), "./module.prop" to validProp.toByteArray()))
        val dupRep = ModuleTrustManager.inspectModuleZip(dupZip, allowReviewOnlyWorkflow = true)
        assertEquals(ModuleTrustLevel.REJECTED, dupRep.trustLevel)
        assertTrue(dupRep.rejectionReason.contains("Duplicate", ignoreCase = true))

        val bombZip = createZip("bomb.zip", listOf("module.prop" to validProp.toByteArray(), "big.bin" to ByteArray(200 * 1024) { 65 }))
        val bombRep = ModuleTrustManager.inspectModuleZip(bombZip, allowReviewOnlyWorkflow = true, maxTotalUncompressedBytes = 64L * 1024L)
        assertEquals(ModuleTrustLevel.REJECTED, bombRep.trustLevel)
        assertTrue(bombRep.rejectionReason.contains("decompression limit", ignoreCase = true))

        val evilZip = createZip("evil.zip", listOf("module.prop" to validProp.toByteArray(), "../../etc/hosts" to "x".toByteArray()))
        val evilRep = ModuleTrustManager.inspectModuleZip(evilZip, allowReviewOnlyWorkflow = true)
        assertEquals(ModuleTrustLevel.REJECTED, evilRep.trustLevel)
        assertTrue(evilRep.rejectionReason.contains("traversal", ignoreCase = true))
    }
}
