package com.primemonir.loader.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Capability-Driven Hide Sync Auditor (v1.0.3).
 *
 * Strictly READ-ONLY environment probe covering KernelSU, KernelSU Next, SusFS, LSPosed,
 * Magisk DenyList, Zygisk, and Prime Loader's own app-layer privacy posture.
 * Never mutates root configs or module files — zero bootloop risk.
 */
enum class HideProbeStatus {
    ACTIVE,
    PARTIAL,
    NOT_DETECTED,
    UNAVAILABLE
}

data class HideAuditItem(
    val component: String,
    val status: HideProbeStatus,
    val detail: String,
    val recommendation: String = ""
)

data class HideSyncAuditReport(
    val audited: Boolean = false,
    val score: Int = 0,
    val gradeLabel: String = "UNAUDITED",
    val summary: String = "Tap Run Hide Audit to inspect read-only stealth readiness.",
    val items: List<HideAuditItem> = emptyList(),
    val durationMs: Long = 0L
)

data class HideProbeSignals(
    val rootGranted: Boolean,
    val rootManager: String,
    val susfsActive: Boolean,
    val susfsDetail: String,
    val lsposedActive: Boolean,
    val lsposedDetail: String,
    val magiskDenyListEnforced: Boolean?,
    val zygiskActive: Boolean,
    val hidingModulesFound: List<String>,
    val flagSecureEnabled: Boolean,
    val recentsCloakEnabled: Boolean,
    val launcherDisguiseEnabled: Boolean,
    val loadAndAutoExitEnabled: Boolean,
    val tmpfsStagingSupported: Boolean
)

object HideSyncAuditor {

    /**
     * Pure deterministic scorer (unit-testable on JVM) that turns read-only signals into
     * a transparent 0..100 Stealth Readiness Score and actionable items.
     */
    fun evaluateSignals(s: HideProbeSignals): HideSyncAuditReport {
        val items = mutableListOf<HideAuditItem>()
        var score = 0

        // 1. Root Architecture (up to 20 pts)
        val mgrLower = s.rootManager.lowercase()
        val isKsuFamily = mgrLower.contains("kernelsu") || mgrLower.contains("ksu") || mgrLower.contains("apatch")
        val isMagiskFamily = mgrLower.contains("magisk") || mgrLower.contains("kitsune")
        when {
            !s.rootGranted -> items.add(
                HideAuditItem(
                    component = "Root Provider",
                    status = HideProbeStatus.UNAVAILABLE,
                    detail = "Root access not granted (read-only audit limited to app posture).",
                    recommendation = "Grant root to audit KernelSU, SusFS, LSPosed, and DenyList."
                )
            )
            isKsuFamily -> {
                score += 20
                items.add(
                    HideAuditItem(
                        component = "Root Provider (${s.rootManager})",
                        status = HideProbeStatus.ACTIVE,
                        detail = "Kernel-space root manager detected (minimal userspace mount footprint)."
                    )
                )
            }
            isMagiskFamily -> {
                score += 14
                items.add(
                    HideAuditItem(
                        component = "Root Provider (${s.rootManager})",
                        status = HideProbeStatus.PARTIAL,
                        detail = "Userspace Magisk root detected; relies on DenyList / Shamiko.",
                        recommendation = "Ensure Enforce DenyList or Shamiko is active for sensitive apps."
                    )
                )
            }
            else -> {
                score += 10
                items.add(
                    HideAuditItem(
                        component = "Root Provider (${s.rootManager})",
                        status = HideProbeStatus.PARTIAL,
                        detail = "Generic uid=0 environment detected."
                    )
                )
            }
        }

        // 2. SusFS Kernel Hiding (up to 20 pts)
        if (!s.rootGranted) {
            items.add(HideAuditItem("SusFS (susfs4ksu)", HideProbeStatus.UNAVAILABLE, "Requires root for read-only probe."))
        } else if (s.susfsActive) {
            score += 20
            items.add(HideAuditItem("SusFS (susfs4ksu)", HideProbeStatus.ACTIVE, s.susfsDetail.ifBlank { "SusFS kernel/module detected." }))
        } else {
            items.add(
                HideAuditItem(
                    component = "SusFS (susfs4ksu)",
                    status = HideProbeStatus.NOT_DETECTED,
                    detail = "No SusFS binary, module, or kernel marker detected.",
                    recommendation = if (isKsuFamily) "Optional: SusFS strengthens mount/path hiding on KernelSU kernels." else "Primarily used on KernelSU/KernelSU Next."
                )
            )
        }

        // 3. Magisk DenyList / Zygisk Hiding Stack (up to 20 pts)
        if (!s.rootGranted) {
            items.add(HideAuditItem("DenyList / Hiding Modules", HideProbeStatus.UNAVAILABLE, "Requires root for read-only probe."))
        } else {
            val hasHideMod = s.hidingModulesFound.isNotEmpty()
            when {
                s.magiskDenyListEnforced == true || hasHideMod -> {
                    score += 20
                    val mods = if (hasHideMod) "Modules: ${s.hidingModulesFound.joinToString(", ")}" else "Magisk DenyList enforced"
                    items.add(HideAuditItem("DenyList / Hiding Modules", HideProbeStatus.ACTIVE, mods))
                }
                isKsuFamily -> {
                    score += 15
                    items.add(
                        HideAuditItem(
                            component = "KernelSU Umount / Hiding",
                            status = HideProbeStatus.ACTIVE,
                            detail = "KernelSU default umount active${if (s.zygiskActive) " • Zygisk detected" else ""}."
                        )
                    )
                }
                s.magiskDenyListEnforced == false -> {
                    score += 5
                    items.add(
                        HideAuditItem(
                            component = "Magisk DenyList",
                            status = HideProbeStatus.PARTIAL,
                            detail = "DenyList is disabled and no Shamiko/Zygisk Assistant detected.",
                            recommendation = "Enable Enforce DenyList in Magisk settings or use Shamiko."
                        )
                    )
                }
                else -> {
                    items.add(
                        HideAuditItem(
                            component = "DenyList / Hiding Modules",
                            status = HideProbeStatus.NOT_DETECTED,
                            detail = "No DenyList or hiding module detected.",
                            recommendation = "Verify root hiding configuration in your root manager."
                        )
                    )
                }
            }
        }

        // 4. LSPosed / Framework Footprint (up to 10 pts)
        if (!s.rootGranted) {
            items.add(HideAuditItem("LSPosed / Xposed", HideProbeStatus.UNAVAILABLE, "Requires root for read-only probe."))
        } else if (s.lsposedActive) {
            score += 6
            items.add(
                HideAuditItem(
                    component = "LSPosed Framework",
                    status = HideProbeStatus.PARTIAL,
                    detail = s.lsposedDetail.ifBlank { "LSPosed detected — keep module scopes strictly targeted." },
                    recommendation = "Avoid hooking unnecessary apps; scope LSPosed modules tightly."
                )
            )
        } else {
            score += 10
            items.add(HideAuditItem("LSPosed Framework", HideProbeStatus.ACTIVE, "Not installed (smaller hook surface)."))
        }

        // 5. RAM-Backed tmpfs Staging (up to 10 pts)
        if (s.tmpfsStagingSupported) {
            score += 10
            items.add(HideAuditItem("RAM-Backed tmpfs Staging", HideProbeStatus.ACTIVE, "/dev tmpfs available for zero-disk-trace staging."))
        } else {
            score += 3
            items.add(
                HideAuditItem(
                    component = "RAM-Backed tmpfs Staging",
                    status = HideProbeStatus.PARTIAL,
                    detail = "Falls back to /data/local/tmp with zero-fill shredder."
                )
            )
        }

        // 6. Prime Loader App Privacy Posture (up to 20 pts: 5 each)
        var appPts = 0
        val activeFlags = mutableListOf<String>()
        val missingFlags = mutableListOf<String>()
        if (s.flagSecureEnabled) { appPts += 5; activeFlags.add("FLAG_SECURE") } else missingFlags.add("Screenshot Block")
        if (s.recentsCloakEnabled) { appPts += 5; activeFlags.add("Recents Cloak") } else missingFlags.add("Recents Cloak")
        if (s.launcherDisguiseEnabled) { appPts += 5; activeFlags.add("Disguise") } else missingFlags.add("Launcher Disguise")
        if (s.loadAndAutoExitEnabled) { appPts += 5; activeFlags.add("Auto-Exit") } else missingFlags.add("Load & Auto-Exit")
        score += appPts

        items.add(
            HideAuditItem(
                component = "App Privacy & Hygiene",
                status = when {
                    appPts >= 15 -> HideProbeStatus.ACTIVE
                    appPts >= 5 -> HideProbeStatus.PARTIAL
                    else -> HideProbeStatus.NOT_DETECTED
                },
                detail = if (activeFlags.isEmpty()) "Standard visibility (all stealth toggles OFF)."
                else "Enabled: ${activeFlags.joinToString(", ")}",
                recommendation = if (missingFlags.isEmpty()) "" else "Optional toggles available: ${missingFlags.joinToString(", ")}."
            )
        )

        val clamped = score.coerceIn(0, 100)
        val grade = when {
            !s.rootGranted -> "ROOTLESS (${clamped}/100)"
            clamped >= 80 -> "HARDENED"
            clamped >= 55 -> "MODERATE"
            else -> "BASIC"
        }

        val summary = when {
            !s.rootGranted -> "Read-only app posture checked. Grant root to audit KernelSU, SusFS, LSPosed & DenyList."
            clamped >= 80 -> "Strong stealth readiness ($clamped/100) across root layer, tmpfs staging & app privacy."
            clamped >= 55 -> "Solid baseline ($clamped/100). Review partial items below for tighter hygiene."
            else -> "Basic readiness ($clamped/100). No risky changes were made — review recommendations below."
        }

        return HideSyncAuditReport(
            audited = true,
            score = clamped,
            gradeLabel = grade,
            summary = summary,
            items = items
        )
    }

    /**
     * Runs a fast, strictly read-only root probe and returns a [HideSyncAuditReport].
     */
    suspend fun runReadOnlyAudit(env: RootEnvironment, settings: UserSettings): HideSyncAuditReport = withContext(Dispatchers.IO) {
        val start = System.nanoTime()
        if (!env.isRootGranted) {
            val report = evaluateSignals(
                HideProbeSignals(
                    rootGranted = false,
                    rootManager = env.rootManager,
                    susfsActive = false,
                    susfsDetail = "",
                    lsposedActive = false,
                    lsposedDetail = "",
                    magiskDenyListEnforced = null,
                    zygiskActive = false,
                    hidingModulesFound = emptyList(),
                    flagSecureEnabled = settings.hideRecentsAndScreenshots,
                    recentsCloakEnabled = settings.cloakRecentsEnabled,
                    launcherDisguiseEnabled = settings.stealthDisguiseEnabled,
                    loadAndAutoExitEnabled = settings.loadAndAutoExit,
                    tmpfsStagingSupported = false
                )
            )
            return@withContext report.copy(durationMs = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L))
        }

        val probeScript = buildString {
            appendLine("export PATH=${RootShellManager.FULL_ROOT_PATH}:\$PATH")
            // 1. SusFS read-only check
            appendLine("SUS=0; SUS_D=''")
            appendLine("if command -v ksu_susfs >/dev/null 2>&1; then SUS=1; SUS_D='ksu_susfs CLI present'; fi")
            appendLine("if [ -d /data/adb/modules/susfs4ksu ] && [ ! -f /data/adb/modules/susfs4ksu/disable ]; then SUS=1; SUS_D=\"\${SUS_D:+\$SUS_D • }susfs4ksu module enabled\"; fi")
            appendLine("if grep -qi 'susfs' /proc/version 2>/dev/null; then SUS=1; SUS_D=\"\${SUS_D:+\$SUS_D • }kernel marker\"; fi")
            appendLine("echo \"SUS=\$SUS|\$SUS_D\"")
            // 2. LSPosed read-only check
            appendLine("LSP=0; LSP_D=''")
            appendLine("if [ -d /data/adb/lspd ] || ls -d /data/adb/modules/*lsposed* >/dev/null 2>&1; then LSP=1; LSP_D='LSPosed / JingMatrix module present'; fi")
            appendLine("echo \"LSP=\$LSP|\$LSP_D\"")
            // 3. Magisk DenyList read-only check
            appendLine("DL='NA'")
            appendLine("if command -v magisk >/dev/null 2>&1; then if magisk --denylist status >/dev/null 2>&1; then DL='1'; else DL='0'; fi; fi")
            appendLine("echo \"DENYLIST=\$DL\"")
            // 4. Zygisk & known hiding modules (read-only directory listing)
            appendLine("ZYG=0")
            appendLine("if [ -d /data/adb/modules/zygisksu ] || [ -d /data/adb/modules/rezygisk ] || [ -d /data/adb/modules/zygisk_lsposed ]; then ZYG=1; fi")
            appendLine("echo \"ZYGISK=\$ZYG\"")
            appendLine("HMODS=''")
            appendLine("for m in shamiko zygisk_shamiko trickystore tricky_store zygisk-assistant zygisk_assistant susfs4ksu playintegrityfix; do")
            appendLine("  if [ -d \"/data/adb/modules/\$m\" ] && [ ! -f \"/data/adb/modules/\$m/disable\" ]; then HMODS=\"\$HMODS \$m\"; fi")
            appendLine("done")
            appendLine("echo \"HMODS=\$HMODS\"")
            // 5. /dev tmpfs check (read-only mount check)
            appendLine("TMPFS=0; if grep -q ' /dev tmpfs ' /proc/mounts 2>/dev/null && [ -w /dev ]; then TMPFS=1; fi")
            appendLine("echo \"TMPFS=\$TMPFS\"")
        }

        val out = UniversalRootAdapter.exec(probeScript, timeoutMs = 5_000L).stdout
        var susfs = false
        var susfsDetail = ""
        var lsposed = false
        var lsposedDetail = ""
        var denyList: Boolean? = null
        var zygisk = false
        var hmods = emptyList<String>()
        var tmpfsOk = false

        out.forEach { raw ->
            val line = raw.trim()
            when {
                line.startsWith("SUS=") -> {
                    val p = line.removePrefix("SUS=")
                    susfs = p.startsWith("1|")
                    susfsDetail = p.substringAfter("|", "").trim()
                }
                line.startsWith("LSP=") -> {
                    val p = line.removePrefix("LSP=")
                    lsposed = p.startsWith("1|")
                    lsposedDetail = p.substringAfter("|", "").trim()
                }
                line.startsWith("DENYLIST=") -> {
                    val v = line.removePrefix("DENYLIST=").trim()
                    denyList = when (v) {
                        "1" -> true
                        "0" -> false
                        else -> null
                    }
                }
                line.startsWith("ZYGISK=") -> zygisk = line.endsWith("1")
                line.startsWith("HMODS=") -> {
                    hmods = line.removePrefix("HMODS=").trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                }
                line.startsWith("TMPFS=") -> tmpfsOk = line.endsWith("1")
            }
        }

        val report = evaluateSignals(
            HideProbeSignals(
                rootGranted = true,
                rootManager = env.rootManager,
                susfsActive = susfs,
                susfsDetail = susfsDetail,
                lsposedActive = lsposed,
                lsposedDetail = lsposedDetail,
                magiskDenyListEnforced = denyList,
                zygiskActive = zygisk,
                hidingModulesFound = hmods,
                flagSecureEnabled = settings.hideRecentsAndScreenshots,
                recentsCloakEnabled = settings.cloakRecentsEnabled,
                launcherDisguiseEnabled = settings.stealthDisguiseEnabled,
                loadAndAutoExitEnabled = settings.loadAndAutoExit,
                tmpfsStagingSupported = tmpfsOk
            )
        )
        report.copy(durationMs = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L))
    }
}
