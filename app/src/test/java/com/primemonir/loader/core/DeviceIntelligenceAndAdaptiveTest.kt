package com.primemonir.loader.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceIntelligenceAndAdaptiveTest {

    @Test
    fun deviceIntelligenceFlagsRootlessRedStateAndTempRootAccurately() {
        val rootless = DeviceIntelligence.analyze(
            DeviceFullReport(rootGranted = false, verifiedBootState = VerifiedBootState.GREEN),
            CapabilitySet(probed = true, rootGranted = false)
        )
        assertEquals("RESTRICTED", rootless.postureLabel)
        assertEquals("NO_ROOT", rootless.rootConfidence)

        val redState = DeviceIntelligence.analyze(
            DeviceFullReport(rootGranted = true, verifiedBootState = VerifiedBootState.RED, rootPersistence = RootPersistenceType.PERMANENT),
            CapabilitySet(probed = true, rootGranted = true)
        )
        assertEquals("ATTENTION_REQUIRED", redState.postureLabel)
        assertTrue(redState.bootSecurityNotes.any { it.contains("Red State", ignoreCase = true) })

        val tempRoot = DeviceIntelligence.analyze(
            DeviceFullReport(rootGranted = true, verifiedBootState = VerifiedBootState.ORANGE, rootPersistence = RootPersistenceType.TEMPORARY_LKM_JAILBREAK, isJailbreakOrTemp = true, seLinuxMode = "Permissive"),
            CapabilitySet(probed = true, rootGranted = true)
        )
        assertEquals("TEMP_ROOT_CAUTION", tempRoot.postureLabel)
        assertEquals("TEMPORARY", tempRoot.rootConfidence)
        assertTrue(tempRoot.bootSecurityNotes.any { it.contains("Permissive", ignoreCase = true) })
    }

    @Test
    fun adaptiveResourceEngineGeneratesCapabilityAwareRecommendations() {
        val hotEnv = RootEnvironment(
            checked = true, isRootGranted = true,
            telemetry = HardwareTelemetry(ramUsedMb = 7000, ramTotalMb = 8000, swappiness = 60, batteryPercent = 18, cpuTempC = 48f)
        )
        val partialCaps = CapabilitySet(
            probed = true, rootGranted = true, rootManagerId = "kernelsu_next",
            cpuFreq = CapabilityProbeResult("CPUFreq", "/sys/...", CapabilityCheckState.SUPPORTED, CapabilityCheckState.SUPPORTED, CapabilityCheckState.PERMISSION_DENIED, safeForAutomatedWrite = false),
            vmSysctl = CapabilityProbeResult("VMSYS", "/proc/sys/vm/swappiness", CapabilityCheckState.SUPPORTED, CapabilityCheckState.SUPPORTED, CapabilityCheckState.PARTIALLY_SUPPORTED, safeForAutomatedWrite = true)
        )
        val recs = AdaptiveResourceEngine.buildRecommendations(hotEnv, partialCaps, thermalThresholdC = 44)
        val thermal = recs.first { it.id == "thermal_stepdown" }
        val vm = recs.first { it.id == "vm_tune" }
        val doze = recs.first { it.id == "deep_doze" }

        assertFalse(thermal.supported)
        assertTrue(vm.supported)
        assertTrue(doze.supported)
    }

    @Test
    fun adaptiveResourceEngineReturnsNominalWhenWithinMargins() {
        val calmEnv = RootEnvironment(
            checked = true, isRootGranted = true,
            telemetry = HardwareTelemetry(ramUsedMb = 3000, ramTotalMb = 8000, swappiness = 60, batteryPercent = 80, cpuTempC = 33f)
        )
        val recs = AdaptiveResourceEngine.buildRecommendations(calmEnv, CapabilitySet(probed = true, rootGranted = true), thermalThresholdC = 44)
        assertEquals(1, recs.size)
        assertEquals("nominal", recs.first().id)
    }
}
