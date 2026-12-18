package com.primemonir.loader.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KernelSessionLockTest {

    private val shaA = "a".repeat(64)

    @Test
    fun serializeAndParseRoundTripPreservesAllFields() {
        val original = SessionLockRecord(
            state = SessionLockState.LOADED,
            bootId = "boot-uuid-1234",
            payloadSha256 = shaA,
            profileId = "gki_6_6",
            timestampMs = 1734500000000L
        )
        val raw = KernelSessionLock.serialize(original)
        val parsed = KernelSessionLock.parse(raw)
        assertEquals(original, parsed)
    }

    @Test
    fun emptyOrNoneLockAllowsAcquire() {
        val eval = KernelSessionLock.evaluateAcquire(
            existing = null,
            currentBootId = "boot-1",
            payloadSha256 = shaA
        )
        assertEquals(LockAcquireDecision.ACQUIRE_ALLOWED, eval.decision)
    }

    @Test
    fun loadedLockInSameBootBlocksDuplicateInsmod() {
        val existing = SessionLockRecord(
            state = SessionLockState.LOADED,
            bootId = "boot-same",
            payloadSha256 = shaA,
            profileId = "gki_6_6",
            timestampMs = 1_000L
        )
        val eval = KernelSessionLock.evaluateAcquire(
            existing = existing,
            currentBootId = "boot-same",
            payloadSha256 = shaA,
            nowMs = 2_000L
        )
        assertEquals(LockAcquireDecision.BLOCKED_ALREADY_LOADED, eval.decision)
        assertTrue(eval.reason.contains("prevent kernel panic", ignoreCase = true))
    }

    @Test
    fun loadedLockFromPreviousBootAllowsCleanAcquire() {
        val existing = SessionLockRecord(
            state = SessionLockState.LOADED,
            bootId = "boot-old",
            payloadSha256 = shaA,
            profileId = "gki_6_6",
            timestampMs = 1_000L
        )
        val eval = KernelSessionLock.evaluateAcquire(
            existing = existing,
            currentBootId = "boot-new",
            payloadSha256 = shaA
        )
        assertEquals(LockAcquireDecision.ACQUIRE_ALLOWED, eval.decision)
    }

    @Test
    fun freshPendingBlocksConcurrentLoadWhileStalePendingRecovers() {
        val pending = SessionLockRecord(
            state = SessionLockState.PENDING,
            bootId = "boot-1",
            payloadSha256 = shaA,
            profileId = "gki_6_6",
            timestampMs = 10_000L
        )
        val freshEval = KernelSessionLock.evaluateAcquire(
            existing = pending,
            currentBootId = "boot-1",
            payloadSha256 = shaA,
            nowMs = 25_000L
        )
        assertEquals(LockAcquireDecision.BLOCKED_CONCURRENT_PENDING, freshEval.decision)

        val staleEval = KernelSessionLock.evaluateAcquire(
            existing = pending,
            currentBootId = "boot-1",
            payloadSha256 = shaA,
            nowMs = 130_000L
        )
        assertEquals(LockAcquireDecision.ACQUIRE_ALLOWED, staleEval.decision)
    }

    @Test
    fun failedStateAllowsCleanRetry() {
        val failed = SessionLockRecord(
            state = SessionLockState.FAILED,
            bootId = "boot-1",
            payloadSha256 = shaA,
            profileId = "gki_6_6",
            timestampMs = 10_000L
        )
        val eval = KernelSessionLock.evaluateAcquire(
            existing = failed,
            currentBootId = "boot-1",
            payloadSha256 = shaA
        )
        assertEquals(LockAcquireDecision.ACQUIRE_ALLOWED, eval.decision)
    }
}
