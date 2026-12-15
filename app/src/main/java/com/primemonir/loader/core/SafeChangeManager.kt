package com.primemonir.loader.core

import kotlinx.coroutines.CancellationException

/**
 * Audited Safe Change Management:
 *  1. Requires a successful, non-empty, known original-state snapshot BEFORE applying any modification.
 *  2. Rejects modification whenever the original state cannot be read or is unknown.
 *  3. Verifies EVERY applied value against an explicit verification command & expected value.
 *  4. Never marks an operation successful if verification fails (attempts compensating restore & records full audit).
 *  5. Verifies restoration after rollback before marking rollback successful.
 *  6. Preserves complete append-only operation history (including rejected, failed, and interrupted operations).
 *  7. Makes rollback idempotent and failure-aware.
 */
class SafeChangeManager(
    private val history: SystemStateHistory,
    private val executor: suspend (String) -> ShellExecResult = { cmd -> UniversalRootAdapter.exec(cmd, timeoutMs = 8000L) }
) {

    private fun isValidKnownValue(raw: String?): Boolean {
        val v = raw?.trim().orEmpty()
        return v.isNotBlank() &&
            !v.equals("unknown", ignoreCase = true) &&
            !v.equals("null", ignoreCase = true) &&
            !v.equals("n/a", ignoreCase = true)
    }

    /**
     * Reads current live value without modifying system state (used for idempotency checks).
     */
    suspend fun readLiveValue(readCurrentCommand: String): String? {
        val res = executor(readCurrentCommand)
        if (!res.succeeded) return null
        val v = res.stdout.firstOrNull()?.trim().orEmpty()
        return if (isValidKnownValue(v)) v else null
    }

    suspend fun applyWithRollback(
        key: String,
        target: String,
        readCurrentCommand: String,
        applyCommand: String,
        restoreCommandBuilder: (previousValue: String) -> String,
        verifyCommand: String,
        expectedValue: String,
        valueMatcher: (actual: String, expected: String) -> Boolean = { a, e -> a.trim().equals(e.trim(), ignoreCase = true) }
    ): Pair<Boolean, ChangeRecord> {
        val existingActive = history.latestActiveByKey(key)
        var capturedPrior = existingActive?.previousValue.orEmpty()
        var capturedRestoreCmd = existingActive?.restoreCommand.orEmpty()

        try {
            // Step 1: Mandatory original-state snapshot (never proceed if snapshot fails or is unknown!)
            val priorValue: String = if (existingActive != null && isValidKnownValue(existingActive.previousValue)) {
                existingActive.previousValue
            } else {
                val snapRes = executor(readCurrentCommand)
                val captured = if (snapRes.succeeded) snapRes.stdout.firstOrNull()?.trim().orEmpty() else ""
                if (!snapRes.succeeded || !isValidKnownValue(captured)) {
                    val rejected = ChangeRecord(
                        key = key,
                        target = target,
                        previousValue = "",
                        appliedValue = expectedValue,
                        restoreCommand = "",
                        verifyCommand = verifyCommand,
                        status = ChangeStatus.REJECTED_SNAPSHOT_FAILED,
                        detail = "Change rejected: failed to capture known original state (exit=${snapRes.exitCode}, timedOut=${snapRes.timedOut}).",
                        verified = false,
                        rolledBack = false
                    )
                    history.record(rejected)
                    return false to rejected
                }
                captured
            }

            capturedPrior = priorValue
            val restoreCmd = restoreCommandBuilder(priorValue).trim()
            capturedRestoreCmd = restoreCmd
            if (restoreCmd.isBlank() || verifyCommand.isBlank() || expectedValue.isBlank()) {
                val rejected = ChangeRecord(
                    key = key,
                    target = target,
                    previousValue = priorValue,
                    appliedValue = expectedValue,
                    restoreCommand = restoreCmd,
                    verifyCommand = verifyCommand,
                    status = ChangeStatus.REJECTED_SNAPSHOT_FAILED,
                    detail = "Change rejected: missing deterministic restore or verification command.",
                    verified = false,
                    rolledBack = false
                )
                history.record(rejected)
                return false to rejected
            }

            // Step 2: Execute privileged modification
            val applyRes = executor(applyCommand)
            if (!applyRes.succeeded) {
                val failed = ChangeRecord(
                    key = key,
                    target = target,
                    previousValue = priorValue,
                    appliedValue = expectedValue,
                    restoreCommand = restoreCmd,
                    verifyCommand = verifyCommand,
                    status = ChangeStatus.APPLY_FAILED,
                    detail = "Apply command failed (exit=${applyRes.exitCode}, timedOut=${applyRes.timedOut}): ${applyRes.combinedOutput.lastOrNull().orEmpty()}",
                    verified = false,
                    rolledBack = false
                )
                history.record(failed)
                return false to failed
            }

            // Step 3: Mandatory post-apply verification
            val verifyRes = executor(verifyCommand)
            val observed = verifyRes.stdout.firstOrNull()?.trim().orEmpty()
            val verifiedOk = verifyRes.succeeded && valueMatcher(observed, expectedValue)

            if (!verifiedOk) {
                // Attempt compensating rollback immediately because apply could not be verified
                val compRes = executor(restoreCmd)
                val compCheck = executor(verifyCommand)
                val compObserved = compCheck.stdout.firstOrNull()?.trim().orEmpty()
                val compVerified = compRes.succeeded && compCheck.succeeded && valueMatcher(compObserved, priorValue)

                val unverifiedRec = ChangeRecord(
                    key = key,
                    target = target,
                    previousValue = priorValue,
                    appliedValue = observed.ifBlank { expectedValue },
                    restoreCommand = restoreCmd,
                    verifyCommand = verifyCommand,
                    status = ChangeStatus.APPLY_UNVERIFIED,
                    detail = "Apply verification failed (expected '$expectedValue', observed '${observed.ifBlank { "empty" }}'); compensating restore=${if (compVerified) "VERIFIED" else "UNVERIFIED"}.",
                    verified = false,
                    rolledBack = compVerified
                )
                history.record(unverifiedRec)
                if (compVerified) {
                    history.record(
                        ChangeRecord(
                            key = key,
                            target = target,
                            previousValue = priorValue,
                            appliedValue = priorValue,
                            restoreCommand = restoreCmd,
                            verifyCommand = verifyCommand,
                            status = ChangeStatus.ROLLBACK_VERIFIED,
                            detail = "Compensating rollback verified back to '$priorValue'.",
                            verified = true,
                            rolledBack = true
                        )
                    )
                }
                return false to unverifiedRec
            }

            val successRec = ChangeRecord(
                key = key,
                target = target,
                previousValue = priorValue,
                appliedValue = observed,
                restoreCommand = restoreCmd,
                verifyCommand = verifyCommand,
                status = ChangeStatus.APPLIED_VERIFIED,
                detail = "Applied & verified '$observed' (original '$priorValue' snapshotted).",
                verified = true,
                rolledBack = false
            )
            history.record(successRec)
            return true to successRec
        } catch (ce: CancellationException) {
            history.record(
                ChangeRecord(
                    key = key,
                    target = target,
                    previousValue = capturedPrior,
                    appliedValue = expectedValue,
                    restoreCommand = capturedRestoreCmd,
                    verifyCommand = verifyCommand,
                    status = ChangeStatus.INTERRUPTED,
                    detail = "Operation interrupted/cancelled mid-execution.",
                    verified = false,
                    rolledBack = false
                )
            )
            throw ce
        }
    }

    /**
     * Idempotent, verification-enforced rollback:
     *  - If already confirmed rolled back -> returns idempotent success without re-running commands.
     *  - Runs restoreCommand, then verifies live state matches original `previousValue`.
     *  - Only records ROLLBACK_VERIFIED if both restore command AND post-rollback verification succeed.
     *  - Preserves complete history on both success and failure.
     */
    suspend fun rollbackByKey(
        key: String,
        valueMatcher: (actual: String, expected: String) -> Boolean = { a, e -> a.trim().equals(e.trim(), ignoreCase = true) }
    ): Pair<Boolean, String> {
        val allForKey = history.loadAll().filter { it.key == key }
        if (allForKey.isEmpty()) {
            return false to "No change history recorded for '$key'."
        }

        val active = history.latestActiveByKey(key)
        if (active == null) {
            val lastVerifiedRollback = allForKey.lastOrNull { it.status == ChangeStatus.ROLLBACK_VERIFIED }
            return if (lastVerifiedRollback != null) {
                true to "Already restored ${lastVerifiedRollback.target} to '${lastVerifiedRollback.previousValue}' (idempotent)."
            } else {
                false to "No active applied change to roll back for '$key'."
            }
        }

        if (active.restoreCommand.isBlank() || !isValidKnownValue(active.previousValue)) {
            val failRec = ChangeRecord(
                key = key,
                target = active.target,
                previousValue = active.previousValue,
                appliedValue = active.appliedValue,
                restoreCommand = active.restoreCommand,
                verifyCommand = active.verifyCommand,
                status = ChangeStatus.ROLLBACK_FAILED,
                detail = "Rollback aborted: missing verified restore command or original baseline.",
                verified = false,
                rolledBack = false
            )
            history.record(failRec)
            return false to failRec.detail
        }

        try {
            val res = executor(active.restoreCommand)
            if (!res.succeeded) {
                val failRec = ChangeRecord(
                    key = key,
                    target = active.target,
                    previousValue = active.previousValue,
                    appliedValue = active.appliedValue,
                    restoreCommand = active.restoreCommand,
                    verifyCommand = active.verifyCommand,
                    status = ChangeStatus.ROLLBACK_FAILED,
                    detail = "Rollback command failed (exit=${res.exitCode}, timedOut=${res.timedOut}): ${res.combinedOutput.lastOrNull().orEmpty()}",
                    verified = false,
                    rolledBack = false
                )
                history.record(failRec)
                return false to failRec.detail
            }

            // Mandatory restoration verification!
            if (active.verifyCommand.isBlank()) {
                val failRec = ChangeRecord(
                    key = key,
                    target = active.target,
                    previousValue = active.previousValue,
                    appliedValue = active.appliedValue,
                    restoreCommand = active.restoreCommand,
                    verifyCommand = active.verifyCommand,
                    status = ChangeStatus.ROLLBACK_FAILED,
                    detail = "Rollback unverified: missing verification command for ${active.target}.",
                    verified = false,
                    rolledBack = false
                )
                history.record(failRec)
                return false to failRec.detail
            }

            val verifyRes = executor(active.verifyCommand)
            val observed = verifyRes.stdout.firstOrNull()?.trim().orEmpty()
            val restoredVerified = verifyRes.succeeded && valueMatcher(observed, active.previousValue)

            if (!restoredVerified) {
                val failRec = ChangeRecord(
                    key = key,
                    target = active.target,
                    previousValue = active.previousValue,
                    appliedValue = observed.ifBlank { active.appliedValue },
                    restoreCommand = active.restoreCommand,
                    verifyCommand = active.verifyCommand,
                    status = ChangeStatus.ROLLBACK_FAILED,
                    detail = "Rollback verification failed for ${active.target}: expected '${active.previousValue}', observed '${observed.ifBlank { "empty" }}'.",
                    verified = false,
                    rolledBack = false
                )
                history.record(failRec)
                return false to failRec.detail
            }

            val okRec = ChangeRecord(
                key = key,
                target = active.target,
                previousValue = active.previousValue,
                appliedValue = observed,
                restoreCommand = active.restoreCommand,
                verifyCommand = active.verifyCommand,
                status = ChangeStatus.ROLLBACK_VERIFIED,
                detail = "Verified rollback of ${active.target} back to '${active.previousValue}'.",
                verified = true,
                rolledBack = true
            )
            history.record(okRec)
            return true to okRec.detail
        } catch (ce: CancellationException) {
            history.record(
                ChangeRecord(
                    key = key,
                    target = active.target,
                    previousValue = active.previousValue,
                    appliedValue = active.appliedValue,
                    restoreCommand = active.restoreCommand,
                    verifyCommand = active.verifyCommand,
                    status = ChangeStatus.INTERRUPTED,
                    detail = "Rollback interrupted/cancelled mid-execution.",
                    verified = false,
                    rolledBack = false
                )
            )
            throw ce
        }
    }

    suspend fun rollbackAllActive(): Pair<Int, Int> {
        val keys = history.activeKeys()
        var restored = 0
        var failed = 0
        keys.forEach { k ->
            val (ok, _) = rollbackByKey(k)
            if (ok) restored++ else failed++
        }
        if (restored > 0 && failed > 0) {
            history.record(
                ChangeRecord(
                    key = "__rollback_all__",
                    target = "Batch Rollback",
                    previousValue = "${keys.size} active",
                    appliedValue = "$restored restored / $failed failed",
                    restoreCommand = "",
                    status = ChangeStatus.PARTIAL_FAILURE,
                    detail = "Partial rollback failure: $restored restored, $failed failed.",
                    verified = false,
                    rolledBack = false
                )
            )
        }
        return restored to failed
    }

    fun recentHistory(limit: Int = 30): List<ChangeRecord> = history.loadAll().takeLast(limit).reversed()
}
