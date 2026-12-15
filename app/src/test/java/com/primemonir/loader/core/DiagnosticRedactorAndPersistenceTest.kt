package com.primemonir.loader.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class DiagnosticRedactorAndPersistenceTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun redactsIpsMacsAndSecretsWhilePreservingLoopback() {
        val raw = "IP:192.168.1.45/24 MAC=AA:BB:CC:DD:EE:FF local=127.0.0.1 token=secret123 imei:123456789012345"
        val redacted = DiagnosticRedactor.redactText(raw)
        assertFalse(redacted.contains("192.168.1.45"))
        assertFalse(redacted.contains("AA:BB:CC:DD:EE:FF"))
        assertFalse(redacted.contains("secret123"))
        assertFalse(redacted.contains("123456789012345"))
        assertTrue(redacted.contains("[REDACTED_IP]"))
        assertTrue(redacted.contains("[REDACTED_MAC]"))
        assertTrue(redacted.contains("127.0.0.1"))
        assertTrue(DiagnosticRedactor.redactSessionId("abcdef1234567890").endsWith("[REDACTED]"))
    }

    @Test
    fun systemStateHistoryQuarantinesCorruptJsonAndRecoversForSubsequentWrites() {
        val store = File(tempFolder.root, "prime_state_history.json")
        store.writeText("{corrupt_json_not_an_array", Charsets.UTF_8)
        val history = SystemStateHistory(store)

        assertTrue(history.loadAll().isEmpty())
        assertTrue(tempFolder.root.listFiles().orEmpty().any { it.name.contains(".corrupt.") })

        history.record(
            ChangeRecord(
                key = "vm_swappiness", target = "vm.swappiness",
                previousValue = "60", appliedValue = "30",
                restoreCommand = "echo 60 > /proc/sys/vm/swappiness",
                verifyCommand = "cat /proc/sys/vm/swappiness",
                status = ChangeStatus.APPLIED_VERIFIED, verified = true
            )
        )
        assertEquals(1, history.loadAll().size)
        assertEquals("60", history.latestActiveByKey("vm_swappiness")?.previousValue)
    }

    @Test
    fun safeDefaultsDisableSilentUpdatesAndAutomaticBootActions() {
        val defaults = UserSettings()
        assertFalse(defaults.autoUpdateWithRoot)
        assertFalse(defaults.autoStartWithBoot)
        assertFalse(defaults.bootApplyKernelDriver)
        assertFalse(defaults.bootApplyMemoryOptimizer)
        assertFalse(defaults.bootApplyIoBoost)
        assertFalse(defaults.bootApplyThermalGuard)
        assertFalse(defaults.allowUnverifiedModuleReviewOnly)
        assertTrue(defaults.bootloopWatchdogEnabled)
    }
}
