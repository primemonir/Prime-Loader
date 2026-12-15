package com.primemonir.loader.core

import java.security.KeyFactory
import java.security.PublicKey
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

data class TrustedPublisherKey(
    val keyId: String,
    val displayName: String,
    val keyAlgorithm: String,
    val signatureAlgorithm: String,
    val spkiBase64: String = "",
    val certSha256: String = "",
    val revoked: Boolean = false,
    val revocationReason: String = ""
) {
    fun decodePublicKey(): PublicKey? {
        if (spkiBase64.isBlank()) return null
        return runCatching {
            val der = Base64.getDecoder().decode(spkiBase64.replace(Regex("\\s+"), ""))
            KeyFactory.getInstance(keyAlgorithm).generatePublic(X509EncodedKeySpec(der))
        }.getOrNull()
    }
}

class PublisherKeyRegistry(
    private val keys: List<TrustedPublisherKey> = defaultKeys()
) {
    fun findByKeyId(keyId: String): TrustedPublisherKey? =
        keys.firstOrNull { it.keyId.equals(keyId.trim(), ignoreCase = false) }

    fun findByCertSha256(certSha256: String): TrustedPublisherKey? {
        val norm = UpdateChecker.normalizeHexDigest(certSha256)
        return keys.firstOrNull {
            it.certSha256.isNotBlank() && UpdateChecker.normalizeHexDigest(it.certSha256) == norm
        }
    }

    fun isRevokedCert(certSha256: String): TrustedPublisherKey? =
        findByCertSha256(certSha256)?.takeIf { it.revoked }

    fun activeKeys(): List<TrustedPublisherKey> = keys.filter { !it.revoked }
    fun revokedKeys(): List<TrustedPublisherKey> = keys.filter { it.revoked }

    companion object {
        fun defaultKeys(): List<TrustedPublisherKey> = listOf(
            TrustedPublisherKey(
                keyId = "primemonir-release-2026",
                displayName = "PRIME MÔNÎR Official Release Key (2026)",
                keyAlgorithm = "RSA",
                signatureAlgorithm = "SHA256withRSA",
                spkiBase64 = "",
                certSha256 = UpdateChecker.TRUSTED_PUBLISHER_CERT_SHA256,
                revoked = false
            )
        )
    }
}
