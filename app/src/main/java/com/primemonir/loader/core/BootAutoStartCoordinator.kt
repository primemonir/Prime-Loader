package com.primemonir.loader.core

import kotlinx.coroutines.CancellationException

object BootAutoStartCoordinator {

    const val STALE_ATTEMPT_WINDOW_MS = 5 * 60 * 1000L

    enum class BootOutcome {
        SKIPPED_DISABLED,
        SKIPPED_NO_OPT_IN_ACTIONS,
        WATCHDOG_TRIPPED,
        PREFLIGHT_FAILED,
        COMPLETED_SAFE,
        COMPLETED_WITH_PARTIAL_FAILURE,
        INTERRUPTED_OR_FAILED
    }

    data class BootRunSummary(
        val outcome: BootOutcome,
        val kernelPayloadExecuted: Boolean = false,
        val kernelPayloadSkippedReason: String = "",
        val tweaksApplied: List<String> = emptyList(),
        val tweaksFailed: List<String> = emptyList(),
        val tweaksSkippedAlreadyActive: List<String> = emptyList(),
        val tweaksSkippedUnsupported: List<String> = emptyList(),
        val detail: String = ""
    )

    interface BootHooks {
        fun nowMs(): Long = System.currentTimeMillis()
        suspend fun readSettings(): UserSettings
        suspend fun readCurrentBootId(): String
        suspend fun markBootAttemptStarted(bootId: String, nowMs: Long)
        suspend fun markBootAttemptFinished()
        suspend fun tripBootloopWatchdog()
        suspend fun delayBoot(seconds: Int)
        suspend fun probeEnvironment(): RootEnvironment
        suspend fun probeCapabilities(env: RootEnvironment): CapabilitySet
        suspend fun evaluateSelectedProfile(env: RootEnvironment, settings: UserSettings): Pair<DriverProfile, ProfileCompatibility>
        suspend fun isDriverAlreadyActive(env: RootEnvironment, profile: DriverProfile, settings: UserSettings): Pair<Boolean, String>
        suspend fun executeVerifiedProfile(env: RootEnvironment, profile: DriverProfile, settings: UserSettings, bootSessionId: String): Boolean
        suspend fun isMemoryOptimizerAlreadyActive(): Boolean
        suspend fun applyMemoryOptimizerWithRollback(): Boolean
        suspend fun isIoBoostAlreadyActive(): Boolean
        suspend fun applyIoBoostWithRollback(): Boolean
        suspend fun applyThermalGuardWithRollback(thresholdC: Int): Boolean
    }

    suspend fun runBootSequence(hooks: BootHooks): BootRunSummary {
        val settings = hooks.readSettings()
        if (!settings.autoStartWithBoot) {
            return BootRunSummary(BootOutcome.SKIPPED_DISABLED, detail = "Boot auto-start disabled by user.")
        }

        val hasAnyOptIn = settings.bootApplyKernelDriver ||
            settings.bootApplyMemoryOptimizer ||
            settings.bootApplyIoBoost ||
            settings.bootApplyThermalGuard

        if (!hasAnyOptIn) {
            return BootRunSummary(BootOutcome.SKIPPED_NO_OPT_IN_ACTIONS, detail = "No per-operation boot actions explicitly opted in.")
        }

        val currentBootId = hooks.readCurrentBootId()
        val now = hooks.nowMs()

        val prevAttemptDifferentBoot = settings.bootPendingAttempt &&
            settings.bootAttemptBootId.isNotBlank() &&
            currentBootId.isNotBlank() &&
            settings.bootAttemptBootId != currentBootId

        val staleSameBootAttempt = settings.bootPendingAttempt &&
            settings.bootAttemptBootId == currentBootId &&
            settings.bootAttemptStartedAtMs > 0L &&
            (now - settings.bootAttemptStartedAtMs) > STALE_ATTEMPT_WINDOW_MS

        if (settings.bootloopWatchdogEnabled &&
            settings.bootPendingAttempt &&
            !staleSameBootAttempt &&
            (settings.consecutiveBootFailures >= 1 || prevAttemptDifferentBoot)
        ) {
            hooks.tripBootloopWatchdog()
            return BootRunSummary(BootOutcome.WATCHDOG_TRIPPED, detail = "Bootloop watchdog tripped on interrupted previous boot; user preferences preserved.")
        }

        hooks.markBootAttemptStarted(currentBootId, now)
        return try {
            hooks.delayBoot(settings.bootDelaySeconds)

            val env = hooks.probeEnvironment()
            if (!env.isRootGranted || env.kernelBranch.isBlank() || env.kernelVersion.equals("Unknown", true)) {
                hooks.markBootAttemptFinished()
                return BootRunSummary(BootOutcome.PREFLIGHT_FAILED, detail = "Preflight failed: root or kernel identity unavailable.")
            }

            val caps = hooks.probeCapabilities(env)
            if (!caps.probed || !caps.rootGranted) {
                hooks.markBootAttemptFinished()
                return BootRunSummary(BootOutcome.PREFLIGHT_FAILED, detail = "Preflight failed: capability probe incomplete.")
            }

            var kernelExecuted = false
            var kernelSkipReason = ""
            var hadFailure = false

            if (settings.bootApplyKernelDriver) {
                val (profile, compat) = hooks.evaluateSelectedProfile(env, settings)
                if (PanicCircuitBreaker.isProfileQuarantined(settings, profile.id, "")) {
                    kernelSkipReason = "Blocked by Panic Circuit Breaker quarantine (${settings.quarantinedReason.ifBlank { "Suspected Panic" }})."
                } else if (compat.state != CompatibilityState.EXACT_RELEASE_VERIFIED || !compat.canAutoExecuteAtBoot) {
                    kernelSkipReason = "Blocked unverified payload (state=${compat.state.name})."
                } else {
                    val (alreadyActive, bootId) = hooks.isDriverAlreadyActive(env, profile, settings)
                    if (alreadyActive) {
                        kernelSkipReason = "Driver already active in current boot session."
                    } else {
                        kernelExecuted = hooks.executeVerifiedProfile(env, profile, settings, bootId)
                        if (!kernelExecuted) {
                            hadFailure = true
                            kernelSkipReason = "Verified profile execution failed."
                        }
                    }
                }
            } else {
                kernelSkipReason = "Kernel driver boot opt-in disabled."
            }

            val applied = mutableListOf<String>()
            val failed = mutableListOf<String>()
            val skippedActive = mutableListOf<String>()
            val skippedUnsupported = mutableListOf<String>()

            if (settings.bootApplyMemoryOptimizer) {
                if (!caps.canWriteVmSysctl) skippedUnsupported.add("memory_optimizer")
                else if (hooks.isMemoryOptimizerAlreadyActive()) skippedActive.add("memory_optimizer")
                else if (hooks.applyMemoryOptimizerWithRollback()) applied.add("memory_optimizer")
                else { failed.add("memory_optimizer"); hadFailure = true }
            }

            if (settings.bootApplyIoBoost) {
                if (!caps.canWriteIoQueue) skippedUnsupported.add("io_boost")
                else if (hooks.isIoBoostAlreadyActive()) skippedActive.add("io_boost")
                else if (hooks.applyIoBoostWithRollback()) applied.add("io_boost")
                else { failed.add("io_boost"); hadFailure = true }
            }

            if (settings.bootApplyThermalGuard) {
                if (!caps.canWriteCpuFreq) skippedUnsupported.add("thermal_guard")
                else if (hooks.applyThermalGuardWithRollback(settings.thermalThresholdC)) applied.add("thermal_guard")
                else { failed.add("thermal_guard"); hadFailure = true }
            }

            hooks.markBootAttemptFinished()
            val outcome = if (hadFailure) BootOutcome.COMPLETED_WITH_PARTIAL_FAILURE else BootOutcome.COMPLETED_SAFE
            BootRunSummary(
                outcome = outcome,
                kernelPayloadExecuted = kernelExecuted,
                kernelPayloadSkippedReason = kernelSkipReason,
                tweaksApplied = applied,
                tweaksFailed = failed,
                tweaksSkippedAlreadyActive = skippedActive,
                tweaksSkippedUnsupported = skippedUnsupported,
                detail = if (hadFailure) "Boot sequence finished with partial failure(s): $failed" else "Boot sequence completed safely."
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            BootRunSummary(
                outcome = BootOutcome.INTERRUPTED_OR_FAILED,
                detail = "Boot sequence interrupted: ${t.message ?: t.javaClass.simpleName}"
            )
        }
    }
}
