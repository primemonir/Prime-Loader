package com.primemonir.loader.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PanicCircuitBreakerTest {

    private val sha = "b".repeat(64)

    @Test
    fun inactivePendingMarkerReturnsNone() {
        val eval = PanicCircuitBreaker.evaluateOnStartup(
            pendingLoadActive = false,
            pendingBootId = "boot-1",
            pendingProfileId = "gki_6_6",
            pendingPayloadSha = sha,
            currentBootId = "boot-2"
        )
        assertEquals(PanicBreakerAction.NONE, eval.action)
    }

    @Test
    fun sameBootPendingMarkerClearsWithoutFalsePositiveQuarantine() {
        val eval = PanicCircuitBreaker.evaluateOnStartup(
            pendingLoadActive = true,
            pendingBootId = "boot-same",
            pendingProfileId = "gki_6_6",
            pendingPayloadSha = sha,
            currentBootId = "boot-same"
        )
        assertEquals(PanicBreakerAction.CLEAR_STALE_SAME_BOOT, eval.action)
    }

    @Test
    fun differentBootPendingMarkerTriggersSuspectedPanicQuarantine() {
        val eval = PanicCircuitBreaker.evaluateOnStartup(
            pendingLoadActive = true,
            pendingBootId = "boot-before-panic",
            pendingProfileId = "gki_6_6",
            pendingPayloadSha = sha,
            currentBootId = "boot-after-reboot"
        )
        assertEquals(PanicBreakerAction.QUARANTINE_SUSPECTED_PANIC, eval.action)
        assertEquals("gki_6_6", eval.quarantinedProfileId)
        assertEquals(sha, eval.quarantinedPayloadSha)
        assertTrue(eval.reason.contains("Suspected Panic", ignoreCase = true))
    }

    @Test
    fun isProfileQuarantinedMatchesByPayloadShaOrProfileId() {
        val settings = UserSettings(
            quarantinedProfileId = "gki_6_6",
            quarantinedPayloadSha = sha,
            quarantinedReason = "Suspected Panic"
        )
        assertTrue(PanicCircuitBreaker.isProfileQuarantined(settings, "gki_6_6", ""))
        assertTrue(PanicCircuitBreaker.isProfileQuarantined(settings, "custom_payload", sha))
        assertFalse(PanicCircuitBreaker.isProfileQuarantined(settings, "gki_6_1", "c".repeat(64)))
    }
}
