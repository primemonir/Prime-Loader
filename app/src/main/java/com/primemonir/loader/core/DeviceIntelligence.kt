package com.primemonir.loader.core

/**
 * Device Intelligence Layer: synthesizes DeviceFullReport + CapabilitySet into
 * actionable security posture, root confidence, and safe-change recommendations.
 */
object DeviceIntelligence {

    fun analyze(report: DeviceFullReport, caps: CapabilitySet): DeviceIntelligenceSummary {
        val notes = mutableListOf<String>()

        when (report.verifiedBootState) {
            VerifiedBootState.ORANGE -> notes.add("Bootloader unlocked (Orange State) — standard for rooted devices.")
            VerifiedBootState.GREEN -> notes.add("Verified Boot Green State — bootloader locked.")
            VerifiedBootState.RED -> notes.add("WARNING: Verified Boot Red State — verify stock partition integrity.")
            VerifiedBootState.YELLOW -> notes.add("Custom AVB key enrolled (Yellow State).")
            VerifiedBootState.UNKNOWN -> notes.add("Verified Boot property unavailable on this vendor build.")
        }

        val rootConf = when {
            !report.rootGranted -> "NO_ROOT"
            report.rootPersistence == RootPersistenceType.TEMPORARY_LKM_JAILBREAK -> {
                notes.add("Temporary / LKM / Jailbreak root detected: changes relying on persistent root may not survive reboot.")
                "TEMPORARY"
            }
            report.rootPersistence == RootPersistenceType.PERMANENT -> "PERMANENT_VERIFIED"
            else -> "UNCONFIRMED"
        }

        if (report.seLinuxMode.equals("Permissive", ignoreCase = true)) {
            notes.add("SELinux is currently Permissive — restore Enforcing when diagnostics are complete.")
        }
        if (caps.probed && !caps.hasBootGuardDirs) {
            notes.add("/data/adb directory unavailable; Bootloop Guardian hooks cannot be installed.")
        }

        val posture = when {
            !report.rootGranted -> "RESTRICTED"
            report.verifiedBootState == VerifiedBootState.RED -> "ATTENTION_REQUIRED"
            report.isJailbreakOrTemp -> "TEMP_ROOT_CAUTION"
            else -> "OPERATIONAL"
        }

        val advice = when {
            !report.rootGranted -> "Grant uid=0 root permission to enable verified inspection and safe controls."
            report.backupablePartitions.isNotEmpty() -> "Back up stock ${report.recommendedRootFlashPartition} before any kernel or module changes."
            else -> "Run Device Audit scan to verify partition layout and capabilities."
        }

        return DeviceIntelligenceSummary(
            postureLabel = posture,
            rootConfidence = rootConf,
            bootSecurityNotes = notes,
            recommendedAction = advice
        )
    }
}
