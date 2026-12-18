package com.primemonir.loader.core

/**
 * Atomic tmpfs Boot-Session Lock State-Machine (v1.0.3).
 *
 * Uses a POSIX-atomic directory lock (`/dev/.prime_core_session.lock.d`) in RAM-backed tmpfs
 * so that even if a loaded kernel driver unlinks itself from `/proc/modules` and `/sys/module`,
 * a second `insmod` attempt within the same boot session (`boot_id` + payload SHA-256) is blocked
 * atomically before touching the kernel — preventing duplicate-load kernel panics.
 *
 * State transitions:
 *   NONE -> PENDING (before insmod) -> LOADED (on exit 0) | FAILED (on non-zero exit / exception)
 */
enum class SessionLockState {
    NONE,
    PENDING,
    LOADED,
    FAILED
}

data class SessionLockRecord(
    val state: SessionLockState = SessionLockState.NONE,
    val bootId: String = "",
    val payloadSha256: String = "",
    val profileId: String = "",
    val timestampMs: Long = 0L
)

enum class LockAcquireDecision {
    ACQUIRE_ALLOWED,
    BLOCKED_ALREADY_LOADED,
    BLOCKED_CONCURRENT_PENDING
}

data class LockAcquireEvaluation(
    val decision: LockAcquireDecision,
    val reason: String,
    val existingRecord: SessionLockRecord? = null
)

object KernelSessionLock {
    const val LOCK_DIR_PATH = "/dev/.prime_core_session.lock.d"
    const val STATE_FILE_PATH = "$LOCK_DIR_PATH/state"
    const val LEGACY_LOCK_FILE_PATH = "/dev/.prime_core_session.lock"
    private const val STALE_PENDING_WINDOW_MS = 90_000L

    fun serialize(record: SessionLockRecord): String = buildString {
        appendLine("state=${record.state.name}")
        appendLine("boot=${record.bootId.trim()}")
        appendLine("sha256=${record.payloadSha256.trim().lowercase()}")
        appendLine("profile=${record.profileId.trim()}")
        appendLine("ts=${record.timestampMs}")
    }

    fun parse(rawContent: String): SessionLockRecord {
        if (rawContent.isBlank()) return SessionLockRecord()
        val map = mutableMapOf<String, String>()
        rawContent.lineSequence().forEach { line ->
            val clean = line.trim()
            val idx = clean.indexOf('=')
            if (idx > 0) {
                map[clean.substring(0, idx).trim().lowercase()] = clean.substring(idx + 1).trim()
            }
        }
        val state = runCatching {
            SessionLockState.valueOf((map["state"] ?: "NONE").uppercase())
        }.getOrDefault(SessionLockState.NONE)
        return SessionLockRecord(
            state = state,
            bootId = map["boot"].orEmpty(),
            payloadSha256 = map["sha256"].orEmpty().lowercase(),
            profileId = map["profile"].orEmpty(),
            timestampMs = map["ts"]?.toLongOrNull() ?: 0L
        )
    }

    /**
     * Pure state-machine evaluator deciding whether an `insmod` attempt may acquire the
     * atomic tmpfs lock in the current boot session.
     */
    fun evaluateAcquire(
        existing: SessionLockRecord?,
        currentBootId: String,
        payloadSha256: String,
        nowMs: Long = System.currentTimeMillis(),
        forceReload: Boolean = false
    ): LockAcquireEvaluation {
        if (forceReload) {
            return LockAcquireEvaluation(
                decision = LockAcquireDecision.ACQUIRE_ALLOWED,
                reason = "Manual force reload override enabled.",
                existingRecord = existing
            )
        }
        if (existing == null || existing.state == SessionLockState.NONE) {
            return LockAcquireEvaluation(
                decision = LockAcquireDecision.ACQUIRE_ALLOWED,
                reason = "No active tmpfs session lock."
            )
        }

        val cleanCurrentBoot = currentBootId.trim()
        val cleanExistingBoot = existing.bootId.trim()
        val sameBoot = cleanCurrentBoot.isBlank() || cleanExistingBoot.isBlank() || cleanCurrentBoot == cleanExistingBoot

        if (!sameBoot) {
            return LockAcquireEvaluation(
                decision = LockAcquireDecision.ACQUIRE_ALLOWED,
                reason = "Previous lock belonged to an older boot session; stale lock will be replaced.",
                existingRecord = existing
            )
        }

        return when (existing.state) {
            SessionLockState.LOADED -> {
                val shaNote = if (payloadSha256.isNotBlank() && existing.payloadSha256.equals(payloadSha256, ignoreCase = true)) {
                    "identical payload SHA-256 (${payloadSha256.take(12)})"
                } else {
                    "profile '${existing.profileId.ifBlank { "active" }}'"
                }
                LockAcquireEvaluation(
                    decision = LockAcquireDecision.BLOCKED_ALREADY_LOADED,
                    reason = "Atomic tmpfs lock shows driver already LOADED in this boot ($shaNote). Blocking duplicate insmod to prevent kernel panic.",
                    existingRecord = existing
                )
            }
            SessionLockState.PENDING -> {
                val ageMs = (nowMs - existing.timestampMs).coerceAtLeast(0L)
                if (existing.timestampMs > 0L && ageMs > STALE_PENDING_WINDOW_MS) {
                    LockAcquireEvaluation(
                        decision = LockAcquireDecision.ACQUIRE_ALLOWED,
                        reason = "Stale PENDING lock (${ageMs / 1000}s old) recovered for retry.",
                        existingRecord = existing
                    )
                } else {
                    LockAcquireEvaluation(
                        decision = LockAcquireDecision.BLOCKED_CONCURRENT_PENDING,
                        reason = "Another kernel load is currently PENDING in this boot session. Wait for completion before retrying.",
                        existingRecord = existing
                    )
                }
            }
            SessionLockState.FAILED -> {
                LockAcquireEvaluation(
                    decision = LockAcquireDecision.ACQUIRE_ALLOWED,
                    reason = "Previous attempt ended in FAILED state; allowing clean retry.",
                    existingRecord = existing
                )
            }
            SessionLockState.NONE -> LockAcquireEvaluation(
                decision = LockAcquireDecision.ACQUIRE_ALLOWED,
                reason = "No active lock."
            )
        }
    }

    /**
     * Generates the POSIX-atomic shell command to acquire the tmpfs directory lock and write
     * the initial `PENDING` metadata file.
     */
    fun buildAcquirePendingShell(
        bootId: String,
        payloadSha256: String,
        profileId: String,
        timestampMs: Long,
        allowResetExisting: Boolean
    ): String {
        val safeBoot = sanitizeToken(bootId)
        val safeSha = sanitizeToken(payloadSha256.lowercase())
        val safeProf = sanitizeToken(profileId)
        val prefix = if (allowResetExisting) "rm -rf '$LOCK_DIR_PATH' '$LEGACY_LOCK_FILE_PATH' 2>/dev/null; " else ""
        return buildString {
            append(prefix)
            append("if mkdir '$LOCK_DIR_PATH' 2>/dev/null; then ")
            append("chmod 700 '$LOCK_DIR_PATH'; ")
            append("printf 'state=PENDING\\nboot=%s\\nsha256=%s\\nprofile=%s\\nts=%s\\n' '$safeBoot' '$safeSha' '$safeProf' '$timestampMs' > '$STATE_FILE_PATH.tmp' && ")
            append("chmod 600 '$STATE_FILE_PATH.tmp' && mv -f '$STATE_FILE_PATH.tmp' '$STATE_FILE_PATH' && echo 'LOCK_ACQUIRED'; ")
            append("else echo 'LOCK_CONTENDED'; fi")
        }
    }

    /**
     * Atomically transitions the lock file to `LOADED` or `FAILED` using tmp-file + `mv`.
     */
    fun buildTransitionShell(
        nextState: SessionLockState,
        bootId: String,
        payloadSha256: String,
        profileId: String,
        timestampMs: Long
    ): String {
        val safeBoot = sanitizeToken(bootId)
        val safeSha = sanitizeToken(payloadSha256.lowercase())
        val safeProf = sanitizeToken(profileId)
        return buildString {
            append("mkdir -p '$LOCK_DIR_PATH' && chmod 700 '$LOCK_DIR_PATH' && ")
            append("printf 'state=%s\\nboot=%s\\nsha256=%s\\nprofile=%s\\nts=%s\\n' '${nextState.name}' '$safeBoot' '$safeSha' '$safeProf' '$timestampMs' > '$STATE_FILE_PATH.tmp' && ")
            append("chmod 600 '$STATE_FILE_PATH.tmp' && mv -f '$STATE_FILE_PATH.tmp' '$STATE_FILE_PATH'")
        }
    }

    private fun sanitizeToken(raw: String): String =
        raw.trim().replace(Regex("[^a-zA-Z0-9._:-]"), "")
}
