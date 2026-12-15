package com.primemonir.loader.core

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BootAutoStartCoordinatorTest {

    private open class StubBootHooks(
        var settings: UserSettings = UserSettings(autoStartWithBoot = true, bootApplyKernelDriver = true, bootApplyMemoryOptimizer = true, bootApplyIoBoost = true),
        var currentBootId: String = "boot-id-2",
        var compat: ProfileCompatibility = ProfileCompatibility(state = CompatibilityState.NOT_TESTED, isCompatible = true, canAutoExecuteAtBoot = false),
        var memAlreadyActive: Boolean = false,
        var memApplySuccess: Boolean = true,
        var throwOnDelay: Throwable? = null
    ) : BootAutoStartCoordinator.BootHooks {
        var startedCount = 0; var finishedCount = 0; var watchdogTrippedCount = 0; var executedKernel = false; var memApplied = 0
        override suspend fun readSettings() = settings
        override suspend fun readCurrentBootId() = currentBootId
        override suspend fun markBootAttemptStarted(bootId: String, nowMs: Long) { startedCount++ }
        override suspend fun markBootAttemptFinished() { finishedCount++ }
        override suspend fun tripBootloopWatchdog() { watchdogTrippedCount++ }
        override suspend fun delayBoot(seconds: Int) { throwOnDelay?.let { throw it } }
        override suspend fun probeEnvironment() = RootEnvironment(checked = true, isRootGranted = true, kernelVersion = "6.6.102", kernelBranch = "6.6", architecture = "arm64-v8a")
        override suspend fun probeCapabilities(env: RootEnvironment) = CapabilitySet(
            probed = true, rootGranted = true, rootManagerId = "ksu",
            vmSysctl = CapabilityProbeResult("VM", "/proc/sys/vm/swappiness", CapabilityCheckState.SUPPORTED, CapabilityCheckState.SUPPORTED, CapabilityCheckState.SUPPORTED, safeForAutomatedWrite = true),
            ioQueue = CapabilityProbeResult("IO", "/sys/block/sda/queue/read_ahead_kb", CapabilityCheckState.SUPPORTED, CapabilityCheckState.SUPPORTED, CapabilityCheckState.UNSUPPORTED, safeForAutomatedWrite = false)
        )
        override suspend fun evaluateSelectedProfile(env: RootEnvironment, settings: UserSettings) = DriverProfile(
            id = "gki_6_6", name = "Kernel 6.6", targetKernelPrefix = "6.6", requiresGki = false, targetArch = "arm64-v8a",
            moduleSymbol = "paradise", sourceType = ProfileSourceType.BUNDLED_ASSET, assetOrFilePath = "drivers/6.6.ko.sh", description = ""
        ) to compat
        override suspend fun isDriverAlreadyActive(env: RootEnvironment, profile: DriverProfile, settings: UserSettings) = false to currentBootId
        override suspend fun executeVerifiedProfile(env: RootEnvironment, profile: DriverProfile, settings: UserSettings, bootSessionId: String): Boolean { executedKernel = true; return true }
        override suspend fun isMemoryOptimizerAlreadyActive() = memAlreadyActive
        override suspend fun applyMemoryOptimizerWithRollback(): Boolean { memApplied++; return memApplySuccess }
        override suspend fun isIoBoostAlreadyActive() = false
        override suspend fun applyIoBoostWithRollback() = true
        override suspend fun applyThermalGuardWithRollback(thresholdC: Int) = true
    }

    @Test
    fun requiresExplicitPerOperationOptIn() = runTest {
        val hooks = StubBootHooks(settings = UserSettings(autoStartWithBoot = true))
        val summary = BootAutoStartCoordinator.runBootSequence(hooks)
        assertEquals(BootAutoStartCoordinator.BootOutcome.SKIPPED_NO_OPT_IN_ACTIONS, summary.outcome)
        assertEquals(0, hooks.startedCount)
    }

    @Test
    fun blocksUnverifiedKernelPayloadAndSkipsAlreadyActiveAndUnsupportedTweaks() = runTest {
        val hooks = StubBootHooks(compat = ProfileCompatibility(state = CompatibilityState.NOT_TESTED, isCompatible = true, canAutoExecuteAtBoot = false), memAlreadyActive = true)
        val summary = BootAutoStartCoordinator.runBootSequence(hooks)
        assertEquals(BootAutoStartCoordinator.BootOutcome.COMPLETED_SAFE, summary.outcome)
        assertFalse(summary.kernelPayloadExecuted)
        assertEquals(0, hooks.memApplied)
        assertTrue("memory_optimizer" in summary.tweaksSkippedAlreadyActive)
        assertTrue("io_boost" in summary.tweaksSkippedUnsupported)
    }

    @Test
    fun interruptedBootLeavesPendingIntactAndNextBootTripsWatchdog() = runTest {
        val interrupted = StubBootHooks(throwOnDelay = CancellationException("Killed"))
        var cancelled = false
        try { BootAutoStartCoordinator.runBootSequence(interrupted) } catch (_: CancellationException) { cancelled = true }
        assertTrue(cancelled); assertEquals(1, interrupted.startedCount); assertEquals(0, interrupted.finishedCount)

        val nextBoot = StubBootHooks(
            settings = UserSettings(autoStartWithBoot = true, bootApplyKernelDriver = true, bootloopWatchdogEnabled = true, bootPendingAttempt = true, bootAttemptBootId = "boot-id-1"),
            currentBootId = "boot-id-2"
        )
        assertEquals(BootAutoStartCoordinator.BootOutcome.WATCHDOG_TRIPPED, BootAutoStartCoordinator.runBootSequence(nextBoot).outcome)
        assertEquals(1, nextBoot.watchdogTrippedCount)
    }

    @Test
    fun reportsPartialFailureWhenTweakFails() = runTest {
        val hooks = StubBootHooks(compat = ProfileCompatibility(state = CompatibilityState.EXACT_RELEASE_VERIFIED, isCompatible = true, canAutoExecuteAtBoot = true), memApplySuccess = false)
        val summary = BootAutoStartCoordinator.runBootSequence(hooks)
        assertEquals(BootAutoStartCoordinator.BootOutcome.COMPLETED_WITH_PARTIAL_FAILURE, summary.outcome)
        assertTrue(summary.kernelPayloadExecuted)
        assertTrue("memory_optimizer" in summary.tweaksFailed)
    }
}
