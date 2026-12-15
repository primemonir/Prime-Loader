package com.primemonir.loader.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BootloopGuardianAndMigrationTest {

    @Test
    fun bootloopGuardianPreventsFalsePositiveQuarantineOnSingleSlowBoot() {
        assertEquals(BootloopGuardian.RecoveryAction.LOG_UNCERTAIN_SLOW_BOOT, BootloopGuardian.evaluateRecoveryDecision(1, 2, false, true, true))
        assertEquals(BootloopGuardian.RecoveryAction.LOG_UNCERTAIN_SLOW_BOOT, BootloopGuardian.evaluateRecoveryDecision(1, 1, false, true, true))
        assertEquals(BootloopGuardian.RecoveryAction.NONE_HEALTHY, BootloopGuardian.evaluateRecoveryDecision(3, 2, true, true, true))
        assertEquals(BootloopGuardian.RecoveryAction.QUARANTINE_NEW_LKG_DIFF, BootloopGuardian.evaluateRecoveryDecision(2, 2, false, false, true))
        assertEquals(BootloopGuardian.RecoveryAction.QUARANTINE_NON_WHITELISTED, BootloopGuardian.evaluateRecoveryDecision(3, 2, false, false, false))
    }

    @Test
    fun restrictedProcessPolicyProtectsSystemAndRootAndAllowsUserApps() {
        assertTrue(RootPowerTools.isProcessProtected(1, 0, "root", "init"))
        assertTrue(RootPowerTools.isProcessProtected(1200, 1000, "system", "system_server"))
        assertTrue(RootPowerTools.isProcessProtected(50, 10200, "u0_a200", "com.example.app"))
        assertFalse(RootPowerTools.isProcessProtected(9999, 10245, "u0_a245", "com.example.userapp"))
    }

    @Test
    fun configBackupMigratesLegacyV1SchemaSafelyAndRejectsUnknownFutureSchema() {
        val v1Json = """{"schema":1,"themeMode":"NIGHT","accent":"PLATINUM","language":"BN","autoStartWithBoot":true,"chargingGuardEnabled":true,"bootDelaySeconds":25}"""
        val (migrated, note) = ConfigBackupManager.deserializeAndMigrate(v1Json, UserSettings())
        assertNotNull(migrated)
        assertTrue(note.contains("Migrated", ignoreCase = true))
        assertEquals(AppThemeMode.NIGHT, migrated!!.themeMode)
        assertEquals(AppAccent.SLATE, migrated.accent)
        assertEquals(AppLanguage.BN, migrated.language)
        assertFalse(migrated.bootApplyKernelDriver)
        assertFalse(migrated.bootApplyMemoryOptimizer)
        assertFalse(migrated.bootApplyIoBoost)
        assertFalse(migrated.bootApplyThermalGuard)
        assertNull(ConfigBackupManager.deserializeAndMigrate("""{"schema":99,"themeMode":"DAY"}""", UserSettings()).first)
    }
}
