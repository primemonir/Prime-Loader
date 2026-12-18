package com.primemonir.loader.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VerifiedProfileCacheTest {

    @Test
    fun storesAndResolvesIndependentKeysPerProfile() {
        val keyA = "gki_6_6|6.6.102|arm64-v8a|${"a".repeat(64)}|6.6.102-4k"
        val keyB = "custom_payload|6.6.102|arm64-v8a|${"b".repeat(64)}|6.6.102-4k"

        var cache = ""
        cache = VerifiedProfileCache.put(cache, "gki_6_6", keyA)
        cache = VerifiedProfileCache.put(cache, "custom_payload", keyB)

        assertEquals(keyA, VerifiedProfileCache.getForProfile(cache, "gki_6_6"))
        assertEquals(keyB, VerifiedProfileCache.getForProfile(cache, "custom_payload"))
        assertEquals("", VerifiedProfileCache.getForProfile(cache, "gki_6_1"))
    }

    @Test
    fun fallsBackToLegacySingleKeyOnlyWhenProfileMatches() {
        val legacy = "gki_6_6|6.6.102|arm64-v8a|${"a".repeat(64)}|6.6.102-4k"
        assertEquals(legacy, VerifiedProfileCache.getForProfile("", "gki_6_6", legacyFallbackKey = legacy))
        assertEquals("", VerifiedProfileCache.getForProfile("", "gki_6_1", legacyFallbackKey = legacy))
    }

    @Test
    fun removeDeletesOnlyTargetProfileEntry() {
        val keyA = "gki_6_6|6.6.102|arm64-v8a|${"a".repeat(64)}|6.6.102-4k"
        val keyB = "custom_payload|6.6.102|arm64-v8a|${"b".repeat(64)}|6.6.102-4k"

        var cache = VerifiedProfileCache.put("", "gki_6_6", keyA)
        cache = VerifiedProfileCache.put(cache, "custom_payload", keyB)
        cache = VerifiedProfileCache.remove(cache, "custom_payload")

        assertEquals(keyA, VerifiedProfileCache.getForProfile(cache, "gki_6_6"))
        assertEquals("", VerifiedProfileCache.getForProfile(cache, "custom_payload"))
    }

    @Test
    fun handlesMalformedEntriesGracefullyWithoutCrashing() {
        val corrupted = "garbage_line\n:::\nvalid_id:::valid_key\n"
        assertEquals("valid_key", VerifiedProfileCache.getForProfile(corrupted, "valid_id"))
        assertEquals("", VerifiedProfileCache.getForProfile(corrupted, "missing_id"))
    }

    @Test
    fun boundsCacheSizeToPreventUnboundedGrowth() {
        var cache = ""
        for (i in 1..25) {
            cache = VerifiedProfileCache.put(cache, "prof_$i", "prof_$i|k|arm64|${"c".repeat(64)}|vm")
        }
        val parsed = VerifiedProfileCache.parse(cache)
        assertTrue("Expected <= 16 entries, got ${parsed.size}", parsed.size <= 16)
        assertTrue(parsed.containsKey("prof_25"))
    }
}
