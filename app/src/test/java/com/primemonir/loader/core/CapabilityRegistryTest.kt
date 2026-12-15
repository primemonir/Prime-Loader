package com.primemonir.loader.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CapabilityRegistryTest {

    @Test
    fun rootlessProbeReportsPermissionDeniedAndUnsupportedSafely() {
        val caps = CapabilityRegistry.parseProbeOutput(emptyList(), rootGranted = false, rootManagerId = "none")
        assertEquals(CapabilityCheckState.PERMISSION_DENIED, caps.cpuFreq.operationSupport)
        assertEquals(CapabilityCheckState.UNSUPPORTED, caps.chargingBypass.operationSupport)
        assertFalse(caps.canWriteCpuFreq)
        assertFalse(caps.canWriteVmSysctl)
        assertFalse(caps.canControlChargingBypass)
    }

    @Test
    fun readOnlyExistingInterfaceDoesNotProduceWriteFalsePositive() {
        val lines = listOf(
            "CAP|CPUFREQ|/sys/devices/system/cpu/cpu0/cpufreq/scaling_governor|SUPPORTED|SUPPORTED|PERMISSION_DENIED|NOT_TESTED|stat_mode_non_destructive|mode=444",
            "CAP|VMSYS|/proc/sys/vm/swappiness|SUPPORTED|SUPPORTED|PARTIALLY_SUPPORTED|NOT_TESTED|stat_mode_non_destructive|mode=644",
            "CAP|DMESG|/system/bin/dmesg|SUPPORTED|SUPPORTED|UNSUPPORTED|SUPPORTED|dmesg_head_read|readable via root"
        )
        val caps = CapabilityRegistry.parseProbeOutput(lines, rootGranted = true, rootManagerId = "kernelsu_next")
        assertEquals(CapabilityCheckState.SUPPORTED, caps.cpuFreq.exists)
        assertEquals(CapabilityCheckState.PERMISSION_DENIED, caps.cpuFreq.writable)
        assertEquals(CapabilityCheckState.NOT_TESTED, caps.cpuFreq.operationSupport)
        assertFalse(caps.canWriteCpuFreq)

        assertTrue(caps.canWriteVmSysctl)
        assertEquals(CapabilityCheckState.NOT_TESTED, caps.vmSysctl.operationSupport)
        assertTrue(caps.canReadDmesg)
    }

    @Test
    fun unsafeChargingSysfsNodeIsAlwaysUnsupportedEvenIfWritable() {
        val lines = listOf("CAP|CHG|/sys/class/power_supply/battery/input_suspend|SUPPORTED|SUPPORTED|SUPPORTED|NOT_TESTED|stat_mode_non_destructive|mode=664")
        val caps = CapabilityRegistry.parseProbeOutput(lines, rootGranted = true, rootManagerId = "magisk")
        assertFalse(caps.chargingBypass.safeForAutomatedWrite)
        assertFalse(caps.canControlChargingBypass)
        assertEquals(CapabilityCheckState.UNSUPPORTED, caps.chargingBypass.operationSupport)
    }

    @Test
    fun nonexistentInterfaceBlocksReadWriteAndOperation() {
        val lines = listOf("CAP|IOQ|/sys/block/sda/queue/read_ahead_kb|UNSUPPORTED|SUPPORTED|SUPPORTED|SUPPORTED|stat_test|path missing")
        val caps = CapabilityRegistry.parseProbeOutput(lines, rootGranted = true, rootManagerId = "magisk")
        assertEquals(CapabilityCheckState.UNSUPPORTED, caps.ioQueue.exists)
        assertEquals(CapabilityCheckState.UNSUPPORTED, caps.ioQueue.writable)
        assertFalse(caps.canWriteIoQueue)
    }
}
