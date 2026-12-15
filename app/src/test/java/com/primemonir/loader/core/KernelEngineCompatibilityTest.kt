package com.primemonir.loader.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KernelEngineCompatibilityTest {

    private val validSha = "a".repeat(64)

    private fun bundledProfile(prefix: String = "6.6", arch: String = "arm64-v8a") = DriverProfile(
        id = "gki_${prefix.replace('.', '_')}",
        name = "Kernel $prefix Driver",
        targetKernelPrefix = prefix,
        requiresGki = false,
        targetArch = arch,
        moduleSymbol = "paradise",
        sourceType = ProfileSourceType.BUNDLED_ASSET,
        assetOrFilePath = "drivers/$prefix.ko.sh",
        description = "Test profile"
    )

    @Test
    fun missingKernelIdentityReturnsUnknownAndBlocksBoot() {
        val res = KernelEngine.evaluateCompatibilityCore(
            kernelVersion = "Unknown",
            kernelBranch = "",
            architecture = "arm64-v8a",
            profile = bundledProfile("6.6"),
            matchedAssetName = "6.6.ko.sh",
            inspectedVermagic = "6.6.127-4k-dirty SMP preempt mod_unload modversions aarch64",
            payloadSha256 = validSha,
            previouslyVerifiedKey = ""
        )
        assertEquals(CompatibilityState.UNKNOWN, res.state)
        assertEquals(KernelAbiAssurance.UNKNOWN, res.abiAssurance)
        assertFalse(res.isCompatible)
        assertFalse(res.canAutoExecuteAtBoot)
    }

    @Test
    fun pageSize16kVs4kModuleIsHardBlockedAsIncompatible() {
        val res = KernelEngine.evaluateCompatibilityCore(
            kernelVersion = "6.6.102-android15-8-16k",
            kernelBranch = "6.6",
            architecture = "arm64-v8a",
            profile = bundledProfile("6.6"),
            matchedAssetName = "6.6.ko.sh",
            inspectedVermagic = "6.6.127-4k-g46a034eca005-dirty SMP preempt mod_unload modversions aarch64",
            payloadSha256 = validSha,
            previouslyVerifiedKey = ""
        )
        assertEquals(CompatibilityState.INCOMPATIBLE, res.state)
        assertEquals(KernelAbiAssurance.INCOMPATIBLE, res.abiAssurance)
        assertFalse(res.isCompatible)
        assertFalse(res.canAutoExecuteAtBoot)
    }

    @Test
    fun branchMatchAloneSignalsAbiUncertaintyAndBlocksAutoBoot() {
        val res = KernelEngine.evaluateCompatibilityCore(
            kernelVersion = "6.6.102-android15-8-4k",
            kernelBranch = "6.6",
            architecture = "arm64-v8a",
            profile = bundledProfile("6.6"),
            matchedAssetName = "6.6.ko.sh",
            inspectedVermagic = "6.6.127-4k-g46a034eca005-dirty SMP preempt mod_unload modversions aarch64",
            payloadSha256 = validSha,
            previouslyVerifiedKey = ""
        )
        assertEquals(CompatibilityState.NOT_TESTED, res.state)
        assertEquals(KernelAbiAssurance.UNPROVEN_WITHOUT_LIVE_SYMVERS, res.abiAssurance)
        assertFalse(res.canAutoExecuteAtBoot)
        assertTrue(res.abiLimitationNote.contains("ABI", ignoreCase = true))
    }

    @Test
    fun exactReleaseVerificationRequiresMatchingShaAndInvalidatesOnKernelChange() {
        val profile = bundledProfile("6.6")
        val vm = "6.6.127-4k-g46a034eca005-dirty SMP preempt mod_unload modversions aarch64"
        val key = KernelEngine.buildVerificationKey(profile.id, "6.6.102-android15-8-4k", "arm64-v8a", validSha, vm)

        val verified = KernelEngine.evaluateCompatibilityCore(
            kernelVersion = "6.6.102-android15-8-4k",
            kernelBranch = "6.6",
            architecture = "arm64-v8a",
            profile = profile,
            matchedAssetName = "6.6.ko.sh",
            inspectedVermagic = vm,
            payloadSha256 = validSha,
            previouslyVerifiedKey = key
        )
        assertEquals(CompatibilityState.EXACT_RELEASE_VERIFIED, verified.state)
        assertEquals(KernelAbiAssurance.EXACT_RELEASE_RUNTIME_PROVEN_ONLY, verified.abiAssurance)
        assertTrue(verified.canAutoExecuteAtBoot)

        // Kernel OTA update changes exact release string -> proof MUST invalidate to NOT_TESTED!
        val afterOta = KernelEngine.evaluateCompatibilityCore(
            kernelVersion = "6.6.109-android15-8-4k",
            kernelBranch = "6.6",
            architecture = "arm64-v8a",
            profile = profile,
            matchedAssetName = "6.6.ko.sh",
            inspectedVermagic = vm,
            payloadSha256 = validSha,
            previouslyVerifiedKey = key
        )
        assertEquals(CompatibilityState.NOT_TESTED, afterOta.state)
        assertFalse(afterOta.canAutoExecuteAtBoot)
    }
}
