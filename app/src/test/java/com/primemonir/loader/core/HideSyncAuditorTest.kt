package com.primemonir.loader.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HideSyncAuditorTest {

    @Test
    fun hardenedKernelSuWithSusfsAndAppPrivacyScoresHigh() {
        val report = HideSyncAuditor.evaluateSignals(
            HideProbeSignals(
                rootGranted = true,
                rootManager = "KernelSU Next",
                susfsActive = true,
                susfsDetail = "ksu_susfs CLI present",
                lsposedActive = false,
                lsposedDetail = "",
                magiskDenyListEnforced = null,
                zygiskActive = false,
                hidingModulesFound = listOf("susfs4ksu"),
                flagSecureEnabled = true,
                recentsCloakEnabled = true,
                launcherDisguiseEnabled = true,
                loadAndAutoExitEnabled = true,
                tmpfsStagingSupported = true
            )
        )
        assertTrue(report.audited)
        assertTrue("Expected hardened score >= 90, got ${report.score}", report.score >= 90)
        assertEquals("HARDENED", report.gradeLabel)
    }

    @Test
    fun magiskWithDisabledDenyListSurfacesActionableRecommendation() {
        val report = HideSyncAuditor.evaluateSignals(
            HideProbeSignals(
                rootGranted = true,
                rootManager = "Magisk",
                susfsActive = false,
                susfsDetail = "",
                lsposedActive = false,
                lsposedDetail = "",
                magiskDenyListEnforced = false,
                zygiskActive = true,
                hidingModulesFound = emptyList(),
                flagSecureEnabled = false,
                recentsCloakEnabled = false,
                launcherDisguiseEnabled = false,
                loadAndAutoExitEnabled = false,
                tmpfsStagingSupported = true
            )
        )
        val denyItem = report.items.first { it.component.contains("DenyList", ignoreCase = true) }
        assertEquals(HideProbeStatus.PARTIAL, denyItem.status)
        assertTrue(denyItem.recommendation.contains("DenyList", ignoreCase = true))
    }

    @Test
    fun rootlessModeReportsRootlessGradeSafely() {
        val report = HideSyncAuditor.evaluateSignals(
            HideProbeSignals(
                rootGranted = false,
                rootManager = "None",
                susfsActive = false,
                susfsDetail = "",
                lsposedActive = false,
                lsposedDetail = "",
                magiskDenyListEnforced = null,
                zygiskActive = false,
                hidingModulesFound = emptyList(),
                flagSecureEnabled = true,
                recentsCloakEnabled = true,
                launcherDisguiseEnabled = false,
                loadAndAutoExitEnabled = false,
                tmpfsStagingSupported = false
            )
        )
        assertTrue(report.gradeLabel.startsWith("ROOTLESS"))
        assertTrue(report.items.any { it.status == HideProbeStatus.UNAVAILABLE })
    }

    @Test
    fun lsposedPresenceSurfacesScopeHygieneRecommendation() {
        val report = HideSyncAuditor.evaluateSignals(
            HideProbeSignals(
                rootGranted = true,
                rootManager = "KernelSU",
                susfsActive = false,
                susfsDetail = "",
                lsposedActive = true,
                lsposedDetail = "LSPosed / JingMatrix module present",
                magiskDenyListEnforced = null,
                zygiskActive = true,
                hidingModulesFound = emptyList(),
                flagSecureEnabled = false,
                recentsCloakEnabled = false,
                launcherDisguiseEnabled = false,
                loadAndAutoExitEnabled = false,
                tmpfsStagingSupported = true
            )
        )
        val lspItem = report.items.first { it.component.contains("LSPosed") }
        assertEquals(HideProbeStatus.PARTIAL, lspItem.status)
        assertTrue(lspItem.recommendation.contains("scope", ignoreCase = true))
    }
}
