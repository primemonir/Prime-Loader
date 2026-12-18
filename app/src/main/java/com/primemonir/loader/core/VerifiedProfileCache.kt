package com.primemonir.loader.core

/**
 * Per-Profile Compatibility Cache (v1.0.3 Final).
 *
 * Stores exact-release runtime verification keys independently per `profileId`
 * (e.g. `auto_adaptive`, `gki_6_6`, `custom_payload`) so switching profiles never
 * clobbers a previously verified profile's proof.
 *
 * Pure Kotlin (zero Android/org.json dependency) with bounded size (max 16 entries)
 * and transparent fallback to the legacy single `verifiedProfileKey` field.
 */
object VerifiedProfileCache {

    private const val MAX_ENTRIES = 16
    private const val SEP = ":::"

    fun parse(raw: String): LinkedHashMap<String, String> {
        val out = LinkedHashMap<String, String>()
        if (raw.isBlank()) return out
        raw.lineSequence().forEach { line ->
            val trimmed = line.trim()
            val idx = trimmed.indexOf(SEP)
            if (idx > 0) {
                val id = trimmed.substring(0, idx).trim()
                val key = trimmed.substring(idx + SEP.length).trim()
                if (id.isNotBlank() && key.isNotBlank()) {
                    out[id] = key
                }
            }
        }
        return out
    }

    fun serialize(map: Map<String, String>): String {
        if (map.isEmpty()) return ""
        val entries = map.entries
            .filter { it.key.isNotBlank() && it.value.isNotBlank() }
            .toList()
            .takeLast(MAX_ENTRIES)
        return entries.joinToString("\n") { (id, key) ->
            "${sanitizeId(id)}$SEP${key.trim()}"
        }
    }

    fun put(raw: String, profileId: String, verifiedKey: String): String {
        val cleanId = sanitizeId(profileId)
        val cleanKey = verifiedKey.trim()
        if (cleanId.isBlank() || cleanKey.isBlank()) return raw
        val map = parse(raw)
        map.remove(cleanId) // refresh LRU order
        map[cleanId] = cleanKey
        return serialize(map)
    }

    fun remove(raw: String, profileId: String): String {
        val cleanId = sanitizeId(profileId)
        if (cleanId.isBlank() || raw.isBlank()) return raw
        val map = parse(raw)
        map.remove(cleanId)
        return serialize(map)
    }

    /**
     * Resolves the stored verification key for [profileId], falling back to the
     * legacy single-key preference only if that legacy key belongs to [profileId].
     */
    fun getForProfile(
        raw: String,
        profileId: String,
        legacyFallbackKey: String = ""
    ): String {
        val cleanId = sanitizeId(profileId)
        if (cleanId.isBlank()) return ""
        val map = parse(raw)
        map[cleanId]?.let { if (it.isNotBlank()) return it }
        if (legacyFallbackKey.startsWith("$cleanId|")) {
            return legacyFallbackKey
        }
        return ""
    }

    private fun sanitizeId(raw: String): String =
        raw.trim().replace(Regex("[\\r\\n]"), "").replace(SEP, "")
}
