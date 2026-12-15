package com.primemonir.loader.core

import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.security.Signature
import java.security.cert.Certificate
import java.security.cert.X509Certificate
import java.util.Base64
import java.util.Locale
import java.util.jar.JarEntry
import java.util.jar.JarFile
import java.util.zip.ZipInputStream

object ModuleTrustManager {

    const val MAX_ZIP_BYTES = 128L * 1024L * 1024L
    const val MAX_ENTRIES = 4000
    const val MAX_SINGLE_ENTRY_BYTES = 32L * 1024L * 1024L
    const val MAX_TOTAL_UNCOMPRESSED_BYTES = 128L * 1024L * 1024L
    const val MAX_COMPRESSION_RATIO = 100.0
    const val MAX_MANIFEST_BYTES = 64 * 1024
    const val MAX_SIGNATURE_BYTES = 16 * 1024
    const val MAX_PATH_LENGTH = 256

    private val validIdRegex = Regex("^[a-zA-Z0-9._-]{2,64}$")
    private val validVersionRegex = Regex("^[\\x20-\\x7E]{1,96}$")
    private val strictSha256Regex = Regex("^[a-fA-F0-9]{64}$")

    fun inspectModulePackage(
        file: File,
        displayName: String = file.name,
        allowReviewOnlyWorkflow: Boolean = false,
        keyRegistry: PublisherKeyRegistry = PublisherKeyRegistry(),
        maxTotalUncompressedBytes: Long = MAX_TOTAL_UNCOMPRESSED_BYTES,
        maxCompressionRatio: Double = MAX_COMPRESSION_RATIO
    ): ModuleTrustReport {
        val isPlmod = displayName.endsWith(".plmod", ignoreCase = true) || hasPlmodHeader(file)
        return if (isPlmod) {
            inspectPlmodPackage(file, displayName, allowReviewOnlyWorkflow, keyRegistry, maxTotalUncompressedBytes, maxCompressionRatio)
        } else {
            inspectStandardZip(file, displayName, allowReviewOnlyWorkflow, keyRegistry, maxTotalUncompressedBytes, maxCompressionRatio)
        }
    }

    fun inspectModuleZip(
        file: File,
        displayName: String = file.name,
        allowReviewOnlyWorkflow: Boolean = false,
        trustedPublisherCertsSha256: Set<String> = setOf(UpdateChecker.TRUSTED_PUBLISHER_CERT_SHA256),
        maxTotalUncompressedBytes: Long = MAX_TOTAL_UNCOMPRESSED_BYTES,
        maxCompressionRatio: Double = MAX_COMPRESSION_RATIO
    ): ModuleTrustReport {
        val reg = PublisherKeyRegistry(
            trustedPublisherCertsSha256.mapIndexed { idx, fp ->
                TrustedPublisherKey("pin_$idx", "Pinned Cert #$idx", "RSA", "SHA256withRSA", certSha256 = fp)
            }
        )
        return inspectModulePackage(file, displayName, allowReviewOnlyWorkflow, reg, maxTotalUncompressedBytes, maxCompressionRatio)
    }

    private fun hasPlmodHeader(file: File): Boolean = runCatching {
        if (!file.exists() || file.length() < 22L) return false
        ZipInputStream(file.inputStream().buffered()).use { zis ->
            var seen = 0
            while (seen < 20) {
                val e = zis.nextEntry ?: break
                seen++
                if (e.name.trimStart('.', '/') == "PLMOD-META/plmod.json") return true
            }
        }
        false
    }.getOrDefault(false)

    private fun inspectPlmodPackage(
        file: File,
        displayName: String,
        allowReviewOnlyWorkflow: Boolean,
        keyRegistry: PublisherKeyRegistry,
        maxTotalUncompressedBytes: Long,
        maxCompressionRatio: Double
    ): ModuleTrustReport {
        if (!file.exists() || file.length() < 22L) {
            return rejected(displayName, "PLMOD", "", 0L, PublisherAuthStatus.UNSIGNED_PLMOD, "Archive is missing or empty.")
        }
        val compressedSize = file.length()
        if (compressedSize > MAX_ZIP_BYTES) {
            return rejected(displayName, "PLMOD", "", compressedSize, PublisherAuthStatus.UNSIGNED_PLMOD, "Archive exceeds 128 MB safety limit.")
        }
        val outerSha = computeSha256(file)
        var metaBytes: ByteArray? = null
        var sigText: String? = null
        var payloadTmp: File? = null
        val seenPaths = mutableSetOf<String>()
        var outerEntries = 0
        var outerUncompressed = 0L

        try {
            ZipInputStream(file.inputStream().buffered()).use { zis ->
                val buf = ByteArray(8192)
                while (true) {
                    val entry = zis.nextEntry ?: break
                    outerEntries++
                    if (outerEntries > 64) {
                        return rejected(displayName, "PLMOD", outerSha, compressedSize, PublisherAuthStatus.INVALID_SIGNATURE, ".plmod container has unexpected extra entries.")
                    }
                    val pathErr = validateZipEntryPath(entry.name)
                    if (pathErr != null) {
                        return rejected(displayName, "PLMOD", outerSha, compressedSize, PublisherAuthStatus.INVALID_SIGNATURE, pathErr)
                    }
                    val norm = entry.name.trimStart('.', '/')
                    if (!seenPaths.add(norm.lowercase())) {
                        return rejected(displayName, "PLMOD", outerSha, compressedSize, PublisherAuthStatus.INVALID_SIGNATURE, "Duplicate .plmod entry detected: '$norm'.")
                    }
                    if (entry.isDirectory) { zis.closeEntry(); continue }

                    when (norm) {
                        "PLMOD-META/plmod.json" -> {
                            val baos = ByteArrayOutputStream()
                            var sz = 0L
                            while (true) {
                                val r = zis.read(buf); if (r == -1) break
                                sz += r; outerUncompressed += r
                                if (sz > MAX_MANIFEST_BYTES) return rejected(displayName, "PLMOD", outerSha, compressedSize, PublisherAuthStatus.INVALID_SIGNATURE, "plmod.json exceeds 64 KB limit.")
                                baos.write(buf, 0, r)
                            }
                            metaBytes = baos.toByteArray()
                        }
                        "PLMOD-META/signature.sig" -> {
                            val baos = ByteArrayOutputStream()
                            var sz = 0L
                            while (true) {
                                val r = zis.read(buf); if (r == -1) break
                                sz += r; outerUncompressed += r
                                if (sz > MAX_SIGNATURE_BYTES) return rejected(displayName, "PLMOD", outerSha, compressedSize, PublisherAuthStatus.INVALID_SIGNATURE, "signature.sig exceeds 16 KB limit.")
                                baos.write(buf, 0, r)
                            }
                            sigText = baos.toString(Charsets.UTF_8.name()).trim()
                        }
                        "payload.zip" -> {
                            val tmp = File.createTempFile("plmod_inner_", ".zip", file.parentFile)
                            payloadTmp = tmp
                            var sz = 0L
                            tmp.outputStream().buffered().use { out ->
                                while (true) {
                                    val r = zis.read(buf); if (r == -1) break
                                    sz += r; outerUncompressed += r
                                    if (sz > MAX_ZIP_BYTES || outerUncompressed > maxTotalUncompressedBytes) {
                                        return rejected(displayName, "PLMOD", outerSha, compressedSize, PublisherAuthStatus.INVALID_SIGNATURE, ".plmod payload.zip exceeds size safety limit.")
                                    }
                                    out.write(buf, 0, r)
                                }
                            }
                        }
                        else -> return rejected(displayName, "PLMOD", outerSha, compressedSize, PublisherAuthStatus.INVALID_SIGNATURE, "Unexpected unauthenticated entry in .plmod container: '$norm'.")
                    }
                    zis.closeEntry()
                }
            }

            val rawMeta = metaBytes ?: return rejected(displayName, "PLMOD", outerSha, compressedSize, PublisherAuthStatus.UNSIGNED_PLMOD, "Missing PLMOD-META/plmod.json.")
            val innerFile = payloadTmp ?: return rejected(displayName, "PLMOD", outerSha, compressedSize, PublisherAuthStatus.UNSIGNED_PLMOD, "Missing payload.zip inside .plmod.")
            val rawSig = sigText.orEmpty()

            val meta = runCatching { JSONObject(String(rawMeta, Charsets.UTF_8)) }.getOrNull()
                ?: return rejected(displayName, "PLMOD", outerSha, compressedSize, PublisherAuthStatus.INVALID_SIGNATURE, "Malformed PLMOD-META/plmod.json.")

            if (meta.optInt("formatVersion", 0) != 1) {
                return rejected(displayName, "PLMOD", outerSha, compressedSize, PublisherAuthStatus.INVALID_SIGNATURE, "Unsupported .plmod formatVersion.")
            }
            val metaModId = meta.optString("moduleId", "").trim()
            val metaName = meta.optString("name", "").trim()
            val metaVersion = meta.optString("version", "").trim()
            val keyId = meta.optString("publisherKeyId", "").trim()
            val expectedPayloadSha = meta.optString("payloadSha256", "").trim().lowercase()

            if (!validIdRegex.matches(metaModId) || metaName.isBlank() || metaVersion.isBlank() || !strictSha256Regex.matches(expectedPayloadSha)) {
                return rejected(displayName, "PLMOD", outerSha, compressedSize, PublisherAuthStatus.INVALID_SIGNATURE, "Incomplete or malformed metadata in plmod.json.")
            }

            val actualPayloadSha = computeSha256(innerFile)
            if (!actualPayloadSha.equals(expectedPayloadSha, ignoreCase = true)) {
                return rejected(displayName, "PLMOD", outerSha, compressedSize, PublisherAuthStatus.INVALID_SIGNATURE, "payload.zip SHA-256 does not match signed plmod.json digest.")
            }

            val innerScan = scanModuleZipStructure(innerFile, displayName, maxTotalUncompressedBytes, maxCompressionRatio)
            if (innerScan.error != null) {
                return rejected(displayName, "PLMOD", outerSha, compressedSize, PublisherAuthStatus.INVALID_SIGNATURE, innerScan.error)
            }
            if (innerScan.moduleId != metaModId) {
                return rejected(displayName, "PLMOD", outerSha, compressedSize, PublisherAuthStatus.INVALID_SIGNATURE, "Module ID mismatch between plmod.json ('$metaModId') and payload module.prop ('${innerScan.moduleId}').")
            }

            val (authStatus, certFp, pubNote) = verifyPlmodSignature(rawMeta, rawSig, keyId, keyRegistry)
            val integrity = innerScan.integrity.copy(sha256 = outerSha)
            val warnings = buildScriptWarnings(innerScan)

            if (authStatus == PublisherAuthStatus.REVOKED_PUBLISHER || authStatus == PublisherAuthStatus.INVALID_SIGNATURE) {
                return ModuleTrustReport(
                    fileName = displayName, packageFormat = "PLMOD", integrity = integrity,
                    publisherAuth = authStatus, publisherKeyId = keyId, signerCertSha256 = certFp, publisherNote = pubNote,
                    moduleId = metaModId, moduleName = metaName, moduleVersion = metaVersion, moduleAuthor = innerScan.moduleAuthor,
                    trustLevel = ModuleTrustLevel.REJECTED, reviewOnlyWorkflowSelected = allowReviewOnlyWorkflow,
                    hasPostFsDataScript = innerScan.hasPostFs, hasServiceScript = innerScan.hasService,
                    hasCustomizeScript = innerScan.hasCustomize, hasSePolicyRule = innerScan.hasSePolicy,
                    warnings = warnings, rejectionReason = pubNote
                )
            }

            if (authStatus != PublisherAuthStatus.VERIFIED_TRUSTED_PUBLISHER) {
                if (!allowReviewOnlyWorkflow) {
                    return ModuleTrustReport(
                        fileName = displayName, packageFormat = "PLMOD", integrity = integrity,
                        publisherAuth = authStatus, publisherKeyId = keyId, signerCertSha256 = certFp, publisherNote = pubNote,
                        moduleId = metaModId, moduleName = metaName, moduleVersion = metaVersion, moduleAuthor = innerScan.moduleAuthor,
                        trustLevel = ModuleTrustLevel.REJECTED, reviewOnlyWorkflowSelected = false,
                        hasPostFsDataScript = innerScan.hasPostFs, hasServiceScript = innerScan.hasService,
                        hasCustomizeScript = innerScan.hasCustomize, hasSePolicyRule = innerScan.hasSePolicy,
                        warnings = warnings, rejectionReason = "$pubNote Enable Unverified Review-Only Mode to inspect manually."
                    )
                }
                return ModuleTrustReport(
                    fileName = displayName, packageFormat = "PLMOD", innerPayloadSha256 = expectedPayloadSha, integrity = integrity,
                    publisherAuth = authStatus, publisherKeyId = keyId, signerCertSha256 = certFp, publisherNote = pubNote,
                    moduleId = metaModId, moduleName = metaName, moduleVersion = metaVersion, moduleAuthor = innerScan.moduleAuthor,
                    trustLevel = ModuleTrustLevel.UNVERIFIED_REVIEW_ONLY, reviewOnlyWorkflowSelected = true,
                    hasPostFsDataScript = innerScan.hasPostFs, hasServiceScript = innerScan.hasService,
                    hasCustomizeScript = innerScan.hasCustomize, hasSePolicyRule = innerScan.hasSePolicy,
                    warnings = listOf("UNVERIFIED REVIEW-ONLY MODE: $pubNote") + warnings
                )
            }

            return ModuleTrustReport(
                fileName = displayName, packageFormat = "PLMOD", innerPayloadSha256 = expectedPayloadSha, integrity = integrity,
                publisherAuth = PublisherAuthStatus.VERIFIED_TRUSTED_PUBLISHER, publisherKeyId = keyId,
                signerCertSha256 = certFp, publisherNote = pubNote,
                moduleId = metaModId, moduleName = metaName, moduleVersion = metaVersion, moduleAuthor = innerScan.moduleAuthor,
                trustLevel = ModuleTrustLevel.TRUSTED_SIGNED, reviewOnlyWorkflowSelected = allowReviewOnlyWorkflow,
                hasPostFsDataScript = innerScan.hasPostFs, hasServiceScript = innerScan.hasService,
                hasCustomizeScript = innerScan.hasCustomize, hasSePolicyRule = innerScan.hasSePolicy,
                warnings = warnings
            )
        } finally {
            payloadTmp?.let { runCatching { it.delete() } }
        }
    }

    private fun verifyPlmodSignature(
        metaBytes: ByteArray,
        sigBase64: String,
        keyId: String,
        keyRegistry: PublisherKeyRegistry
    ): Triple<PublisherAuthStatus, String, String> {
        if (sigBase64.isBlank()) {
            return Triple(PublisherAuthStatus.UNSIGNED_PLMOD, "", "PLMOD-META/signature.sig is missing or empty.")
        }
        val keyEntry = keyRegistry.findByKeyId(keyId)
            ?: return Triple(PublisherAuthStatus.UNTRUSTED_PUBLISHER, "", "Unknown publisherKeyId '$keyId' (not in trusted registry).")
        if (keyEntry.revoked) {
            return Triple(
                PublisherAuthStatus.REVOKED_PUBLISHER,
                keyEntry.certSha256,
                "Publisher key '${keyEntry.keyId}' has been REVOKED: ${keyEntry.revocationReason.ifBlank { "compromised/retired" }}."
            )
        }
        val pubKey = keyEntry.decodePublicKey()
            ?: return Triple(PublisherAuthStatus.INVALID_SIGNATURE, keyEntry.certSha256, "Trusted key '${keyEntry.keyId}' has no valid SPKI public key material.")

        return try {
            val sigBytes = Base64.getDecoder().decode(sigBase64.replace(Regex("\\s+"), ""))
            val verifier = Signature.getInstance(keyEntry.signatureAlgorithm)
            verifier.initVerify(pubKey)
            verifier.update(metaBytes)
            if (verifier.verify(sigBytes)) {
                Triple(PublisherAuthStatus.VERIFIED_TRUSTED_PUBLISHER, keyEntry.certSha256, "Cryptographically verified .plmod signature from '${keyEntry.displayName}'.")
            } else {
                Triple(PublisherAuthStatus.INVALID_SIGNATURE, keyEntry.certSha256, "Cryptographic signature mismatch on PLMOD-META/plmod.json.")
            }
        } catch (e: Exception) {
            Triple(PublisherAuthStatus.INVALID_SIGNATURE, keyEntry.certSha256, "Malformed signature encoding or algorithm error: ${e.message ?: "invalid"}")
        }
    }

    private fun inspectStandardZip(
        file: File,
        displayName: String,
        allowReviewOnlyWorkflow: Boolean,
        keyRegistry: PublisherKeyRegistry,
        maxTotalUncompressedBytes: Long,
        maxCompressionRatio: Double
    ): ModuleTrustReport {
        val scan = scanModuleZipStructure(file, displayName, maxTotalUncompressedBytes, maxCompressionRatio)
        if (scan.error != null) {
            return rejected(displayName, "STANDARD_ZIP", scan.integrity.sha256, scan.integrity.sizeBytes, PublisherAuthStatus.UNSIGNED_STANDARD_ZIP, scan.error)
        }

        val (pubStatus, keyId, signerSha, pubNote) = verifyJarSignature(file, keyRegistry)
        val warnings = buildScriptWarnings(scan)

        if (pubStatus == PublisherAuthStatus.INVALID_SIGNATURE || pubStatus == PublisherAuthStatus.REVOKED_PUBLISHER) {
            return ModuleTrustReport(
                fileName = displayName, packageFormat = "STANDARD_ZIP", integrity = scan.integrity,
                publisherAuth = pubStatus, publisherKeyId = keyId, signerCertSha256 = signerSha, publisherNote = pubNote,
                moduleId = scan.moduleId, moduleName = scan.moduleName, moduleVersion = scan.moduleVersion, moduleAuthor = scan.moduleAuthor,
                trustLevel = ModuleTrustLevel.REJECTED, reviewOnlyWorkflowSelected = allowReviewOnlyWorkflow,
                hasPostFsDataScript = scan.hasPostFs, hasServiceScript = scan.hasService,
                hasCustomizeScript = scan.hasCustomize, hasSePolicyRule = scan.hasSePolicy,
                warnings = warnings, rejectionReason = pubNote
            )
        }

        if (pubStatus != PublisherAuthStatus.VERIFIED_TRUSTED_PUBLISHER) {
            if (!allowReviewOnlyWorkflow) {
                val reason = when (pubStatus) {
                    PublisherAuthStatus.UNSIGNED_STANDARD_ZIP ->
                        "Standard Magisk/KSU ZIP is NOT cryptographically publisher-signed. Rejected by default; enable Manual Review-Only Mode to inspect."
                    PublisherAuthStatus.UNTRUSTED_PUBLISHER ->
                        "ZIP signer certificate ($signerSha) is not in the trusted publisher registry. Rejected by default."
                    else -> pubNote
                }
                return ModuleTrustReport(
                    fileName = displayName, packageFormat = "STANDARD_ZIP", integrity = scan.integrity,
                    publisherAuth = pubStatus, publisherKeyId = keyId, signerCertSha256 = signerSha, publisherNote = pubNote,
                    moduleId = scan.moduleId, moduleName = scan.moduleName, moduleVersion = scan.moduleVersion, moduleAuthor = scan.moduleAuthor,
                    trustLevel = ModuleTrustLevel.REJECTED, reviewOnlyWorkflowSelected = false,
                    hasPostFsDataScript = scan.hasPostFs, hasServiceScript = scan.hasService,
                    hasCustomizeScript = scan.hasCustomize, hasSePolicyRule = scan.hasSePolicy,
                    warnings = warnings, rejectionReason = reason
                )
            }
            return ModuleTrustReport(
                fileName = displayName, packageFormat = "STANDARD_ZIP", integrity = scan.integrity,
                publisherAuth = pubStatus, publisherKeyId = keyId, signerCertSha256 = signerSha, publisherNote = pubNote,
                moduleId = scan.moduleId, moduleName = scan.moduleName, moduleVersion = scan.moduleVersion, moduleAuthor = scan.moduleAuthor,
                trustLevel = ModuleTrustLevel.UNVERIFIED_REVIEW_ONLY, reviewOnlyWorkflowSelected = true,
                hasPostFsDataScript = scan.hasPostFs, hasServiceScript = scan.hasService,
                hasCustomizeScript = scan.hasCustomize, hasSePolicyRule = scan.hasSePolicy,
                warnings = listOf("MANUAL REVIEW-ONLY MODE: Standard ZIP has no verified publisher signature. Inspect scripts yourself before flashing.") + warnings
            )
        }

        return ModuleTrustReport(
            fileName = displayName, packageFormat = "SIGNED_JAR_ZIP", integrity = scan.integrity,
            publisherAuth = PublisherAuthStatus.VERIFIED_TRUSTED_PUBLISHER, publisherKeyId = keyId,
            signerCertSha256 = signerSha, publisherNote = pubNote,
            moduleId = scan.moduleId, moduleName = scan.moduleName, moduleVersion = scan.moduleVersion, moduleAuthor = scan.moduleAuthor,
            trustLevel = ModuleTrustLevel.TRUSTED_SIGNED, reviewOnlyWorkflowSelected = allowReviewOnlyWorkflow,
            hasPostFsDataScript = scan.hasPostFs, hasServiceScript = scan.hasService,
            hasCustomizeScript = scan.hasCustomize, hasSePolicyRule = scan.hasSePolicy,
            warnings = warnings
        )
    }

    private data class ZipStructureScan(
        val integrity: FileIntegrityReport,
        val moduleId: String = "",
        val moduleName: String = "",
        val moduleVersion: String = "",
        val moduleAuthor: String = "",
        val hasPostFs: Boolean = false,
        val hasService: Boolean = false,
        val hasCustomize: Boolean = false,
        val hasSePolicy: Boolean = false,
        val error: String? = null
    )

    private fun scanModuleZipStructure(
        file: File,
        displayName: String,
        maxTotalUncompressedBytes: Long,
        maxCompressionRatio: Double
    ): ZipStructureScan {
        if (!file.exists() || file.length() < 22L) {
            return ZipStructureScan(FileIntegrityReport("", 0L, 0L, 0.0, 0, false), error = "Archive is missing or empty.")
        }
        val compressedSize = file.length()
        if (compressedSize > MAX_ZIP_BYTES) {
            return ZipStructureScan(FileIntegrityReport("", compressedSize, 0L, 0.0, 0, false), error = "Archive exceeds 128 MB compressed safety limit.")
        }

        val sha256 = computeSha256(file)
        var hasPostFs = false
        var hasService = false
        var hasCustomize = false
        var hasSePolicy = false
        var propText: String? = null
        var propCount = 0
        var entryCount = 0
        var totalUncompressed = 0L
        val seenExactPaths = mutableSetOf<String>()
        val seenLowerPaths = mutableSetOf<String>()

        fun fail(msg: String) = ZipStructureScan(
            FileIntegrityReport(sha256, compressedSize, totalUncompressed, 0.0, entryCount, false),
            error = msg
        )

        try {
            ZipInputStream(file.inputStream().buffered()).use { zis ->
                val buf = ByteArray(8192)
                while (true) {
                    val entry = zis.nextEntry ?: break
                    entryCount++
                    if (entryCount > MAX_ENTRIES) return fail("Archive exceeds $MAX_ENTRIES entry safety limit.")

                    val pathErr = validateZipEntryPath(entry.name)
                    if (pathErr != null) return fail(pathErr)

                    val normalized = entry.name.trimStart('.', '/')
                    val lowerNorm = normalized.lowercase()
                    if (!seenExactPaths.add(normalized) || !seenLowerPaths.add(lowerNorm)) {
                        return fail("Duplicate or colliding ZIP entry detected: '$normalized'.")
                    }

                    val isManifest = normalized == "module.prop"
                    if (isManifest) propCount++
                    if (propCount > 1) return fail("Duplicate module.prop manifest entries detected — archive rejected.")

                    var entryBytes = 0L
                    val manifestBuf = if (isManifest) StringBuilder() else null
                    while (true) {
                        val read = zis.read(buf)
                        if (read == -1) break
                        entryBytes += read
                        totalUncompressed += read
                        if (entryBytes > MAX_SINGLE_ENTRY_BYTES) {
                            return fail("ZIP bomb / oversized entry rejected: '$normalized' exceeds ${MAX_SINGLE_ENTRY_BYTES / (1024 * 1024)} MB decompressed.")
                        }
                        if (totalUncompressed > maxTotalUncompressedBytes) {
                            return fail("ZIP decompression limit exceeded (> ${maxTotalUncompressedBytes / 1024} KB total uncompressed).")
                        }
                        if (isManifest) {
                            if (entryBytes > MAX_MANIFEST_BYTES) return fail("module.prop exceeds 64 KB safety limit.")
                            manifestBuf?.append(String(buf, 0, read, Charsets.UTF_8))
                        }
                    }

                    if (isManifest) propText = manifestBuf?.toString()
                    when (normalized) {
                        "post-fs-data.sh" -> hasPostFs = true
                        "service.sh" -> hasService = true
                        "customize.sh" -> hasCustomize = true
                        "sepolicy.rule" -> hasSePolicy = true
                    }
                    zis.closeEntry()
                }
            }
        } catch (e: Exception) {
            return fail("Invalid or corrupted ZIP archive ($displayName): ${e.message ?: "parse error"}")
        }

        if (entryCount == 0) return fail("Archive contains no entries.")

        val ratio = if (compressedSize > 0L) totalUncompressed.toDouble() / compressedSize.toDouble() else 0.0
        if (totalUncompressed > 512L * 1024L && ratio > maxCompressionRatio) {
            return fail("Suspicious ZIP compression ratio (${String.format(Locale.US, "%.1f", ratio)}x > ${maxCompressionRatio}x) — potential ZIP bomb rejected.")
        }

        if (propText.isNullOrBlank()) return fail("Missing required root module.prop manifest.")
        val props = parseModuleProp(propText!!)
        val modId = props["id"].orEmpty()
        val modName = props["name"].orEmpty()
        val modVer = props["version"].orEmpty()
        val modVerCode = props["versionCode"].orEmpty()
        val modAuthor = props["author"].orEmpty()

        if (!validIdRegex.matches(modId)) return fail("Invalid or missing 'id' in module.prop ('$modId').")
        if (modName.isBlank() || modName.length > 120 || modName.any { it < ' ' }) return fail("Invalid or missing 'name' in module.prop.")
        if (modVer.isBlank() || !validVersionRegex.matches(modVer)) return fail("Invalid or missing 'version' in module.prop.")
        if (modVerCode.isNotBlank() && modVerCode.toIntOrNull() == null) return fail("Malformed non-integer 'versionCode' in module.prop.")
        if (modAuthor.isBlank() || modAuthor.length > 120 || modAuthor.any { it < ' ' }) return fail("Invalid or missing 'author' in module.prop.")

        return ZipStructureScan(
            integrity = FileIntegrityReport(sha256, compressedSize, totalUncompressed, ratio, entryCount, true),
            moduleId = modId, moduleName = modName, moduleVersion = modVer, moduleAuthor = modAuthor,
            hasPostFs = hasPostFs, hasService = hasService, hasCustomize = hasCustomize, hasSePolicy = hasSePolicy
        )
    }

    private fun buildScriptWarnings(scan: ZipStructureScan): List<String> = buildList {
        if (scan.hasPostFs) add("Contains early-boot root script (post-fs-data.sh) — runs before Android boot completes.")
        if (scan.hasService) add("Contains background root script (service.sh).")
        if (scan.hasCustomize) add("Contains custom root shell installer hook (customize.sh).")
        if (scan.hasSePolicy) add("Contains SELinux policy rules (sepolicy.rule).")
        add("Code safety is NOT_AUTOMATICALLY_VERIFIABLE: file SHA-256 and publisher checks do not prove shell scripts are safe.")
    }

    private data class JarAuthResult(val status: PublisherAuthStatus, val keyId: String, val certSha: String, val note: String)

    private fun verifyJarSignature(file: File, keyRegistry: PublisherKeyRegistry): JarAuthResult {
        return try {
            JarFile(file, true).use { jf ->
                val entries = jf.entries()
                val buf = ByteArray(8192)
                var hasSignatureBlock = false
                var signedFileEntries = 0
                var unsignedFileEntries = 0
                var commonCertFingerprints: Set<String>? = null

                while (entries.hasMoreElements()) {
                    val entry: JarEntry = entries.nextElement()
                    val upper = entry.name.uppercase()
                    if (upper.startsWith("META-INF/") && (upper.endsWith(".RSA") || upper.endsWith(".DSA") || upper.endsWith(".EC"))) {
                        hasSignatureBlock = true
                    }
                    if (entry.isDirectory) continue

                    jf.getInputStream(entry).use { ins -> while (ins.read(buf) != -1) {} }
                    if (upper.startsWith("META-INF/")) continue

                    val certs: Array<Certificate>? = entry.certificates
                    if (certs.isNullOrEmpty()) unsignedFileEntries++
                    else {
                        signedFileEntries++
                        val fps = certs.filterIsInstance<X509Certificate>().map { certSha256(it) }.toSet()
                        commonCertFingerprints = if (commonCertFingerprints == null) fps else commonCertFingerprints.intersect(fps)
                    }
                }

                when {
                    !hasSignatureBlock || signedFileEntries == 0 ->
                        JarAuthResult(PublisherAuthStatus.UNSIGNED_STANDARD_ZIP, "", "", "No cryptographic JAR signature present (standard Magisk/KSU ZIP).")
                    unsignedFileEntries > 0 ->
                        JarAuthResult(PublisherAuthStatus.INVALID_SIGNATURE, "", "", "Partial signature detected: $unsignedFileEntries unsigned file(s) inside signed archive.")
                    commonCertFingerprints.isNullOrEmpty() ->
                        JarAuthResult(PublisherAuthStatus.INVALID_SIGNATURE, "", "", "Inconsistent signing certificates across archive entries.")
                    else -> {
                        val revoked = commonCertFingerprints.firstNotNullOfOrNull { keyRegistry.isRevokedCert(it) }
                        if (revoked != null) {
                            return JarAuthResult(PublisherAuthStatus.REVOKED_PUBLISHER, revoked.keyId, revoked.certSha256, "Signer certificate revoked: ${revoked.revocationReason}")
                        }
                        val trusted = commonCertFingerprints.firstNotNullOfOrNull { fp ->
                            keyRegistry.findByCertSha256(fp)?.takeIf { !it.revoked }
                        }
                        if (trusted != null) {
                            JarAuthResult(PublisherAuthStatus.VERIFIED_TRUSTED_PUBLISHER, trusted.keyId, trusted.certSha256, "Verified JAR X.509 signature from '${trusted.displayName}'.")
                        } else {
                            val firstFp = commonCertFingerprints.first()
                            JarAuthResult(PublisherAuthStatus.UNTRUSTED_PUBLISHER, "", firstFp, "Signed by unrecognized certificate ($firstFp).")
                        }
                    }
                }
            }
        } catch (se: SecurityException) {
            JarAuthResult(PublisherAuthStatus.INVALID_SIGNATURE, "", "", "Signature/digest tampered: ${se.message ?: "SecurityException"}")
        } catch (e: Exception) {
            JarAuthResult(PublisherAuthStatus.INVALID_SIGNATURE, "", "", "Signature verification error: ${e.message ?: "unknown"}")
        }
    }

    fun extractPlmodPayload(plmodFile: File, destFile: File, expectedPayloadSha256: String = ""): Boolean = runCatching {
        ZipInputStream(plmodFile.inputStream().buffered()).use { zis ->
            val buf = ByteArray(8192)
            val md = MessageDigest.getInstance("SHA-256")
            while (true) {
                val e = zis.nextEntry ?: break
                if (e.name.trimStart('.', '/') == "payload.zip") {
                    destFile.outputStream().buffered().use { out ->
                        var sz = 0L
                        while (true) {
                            val r = zis.read(buf); if (r == -1) break
                            sz += r
                            if (sz > MAX_ZIP_BYTES) {
                                destFile.delete()
                                return false
                            }
                            md.update(buf, 0, r)
                            out.write(buf, 0, r)
                        }
                    }
                    val actualSha = md.digest().joinToString("") { "%02x".format(it) }
                    if (expectedPayloadSha256.isNotBlank() && !actualSha.equals(expectedPayloadSha256, ignoreCase = true)) {
                        destFile.delete()
                        return false
                    }
                    return true
                }
                zis.closeEntry()
            }
        }
        false
    }.getOrDefault(false)

    internal fun validateZipEntryPath(rawName: String): String? {
        if (rawName.isBlank()) return "Empty ZIP entry path rejected."
        if (rawName.length > MAX_PATH_LENGTH) return "ZIP entry path exceeds $MAX_PATH_LENGTH characters."
        if ('\u0000' in rawName || rawName.any { it.code < 32 }) return "Control/NUL character in ZIP path rejected."
        if ('\\' in rawName) return "Backslash path separator in ZIP entry rejected: '$rawName'."
        if (rawName.startsWith("/")) return "Absolute ZIP entry path rejected: '$rawName'."
        val segments = rawName.split("/")
        if (segments.any { it == ".." }) return "Unsafe ZIP path traversal ('..') rejected: '$rawName'."
        return null
    }

    private fun certSha256(cert: X509Certificate): String {
        val md = MessageDigest.getInstance("SHA-256")
        return md.digest(cert.encoded).joinToString("") { "%02X".format(it) }
    }

    internal fun parseModuleProp(content: String): Map<String, String> {
        val out = mutableMapOf<String, String>()
        content.lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.isBlank() || line.startsWith("#")) return@forEach
            val idx = line.indexOf('=')
            if (idx > 0) out[line.substring(0, idx).trim()] = line.substring(idx + 1).trim()
        }
        return out
    }

    private fun computeSha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16384)
            var r: Int
            while (input.read(buf).also { r = it } != -1) md.update(buf, 0, r)
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    private fun rejected(fileName: String, fmt: String, sha: String, size: Long, auth: PublisherAuthStatus, reason: String) = ModuleTrustReport(
        fileName = fileName, packageFormat = fmt,
        integrity = FileIntegrityReport(sha, size, 0L, 0.0, 0, false),
        publisherAuth = auth, publisherNote = reason,
        moduleId = "", moduleName = "", moduleVersion = "", moduleAuthor = "",
        trustLevel = ModuleTrustLevel.REJECTED,
        hasPostFsDataScript = false, hasServiceScript = false, hasCustomizeScript = false, hasSePolicyRule = false,
        warnings = listOf(reason), rejectionReason = reason
    )
}
