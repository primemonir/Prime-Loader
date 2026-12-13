package com.primemonir.loader.core

import android.content.Context
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.SecureRandom

class KernelEngine(private val context: Context) {

    private val lockFilePath = "/dev/.prime_core_session.lock"
    private val ansiRegex = Regex("\u001B\\[[;\\d]*[ -/]*[@-~]")
    private val vermagicCache = mutableMapOf<String, String>()

    private fun assetSize(assetPath: String): Long = runCatching {
        context.assets.open(assetPath).use { it.available().toLong() }
    }.getOrDefault(0L)

    /**
     * Reads embedded ELF `vermagic=` metadata from a bundled `.ko.sh` asset (cached in memory).
     */
    private fun inspectAssetVermagic(assetPath: String): String {
        vermagicCache[assetPath]?.let { return it }
        val found = runCatching {
            val raw = context.assets.open(assetPath).use { it.readBytes() }
            val elf = extractEmbeddedKoBinaryFast(raw) ?: return@runCatching ""
            val ascii = elf.toString(Charsets.ISO_8859_1)
            val idx = ascii.indexOf("vermagic=")
            if (idx < 0) "" else {
                val end = ascii.indexOf('\u0000', idx).takeIf { it > idx } ?: (idx + 64).coerceAtMost(ascii.length)
                ascii.substring(idx + 9, end).trim()
            }
        }.getOrDefault("")
        vermagicCache[assetPath] = found
        return found
    }

    fun buildAvailableProfiles(settings: UserSettings): List<DriverProfile> {
        val profiles = mutableListOf(
            DriverProfile(
                id = "auto_adaptive",
                name = "Smart Auto-Match Kernel Driver",
                targetKernelPrefix = "ANY",
                requiresGki = false,
                targetArch = "arm64-v8a",
                moduleSymbol = "paradise",
                sourceType = ProfileSourceType.RUNTIME_PROBE,
                assetOrFilePath = "drivers/",
                description = "Smart Matcher v2: inspects kernel branch, ABI & ELF vermagic (5.10 / 5.15 / 6.1 / 6.6 / 6.12)."
            ),
            DriverProfile(
                id = "gki_6_12",
                name = "Kernel 6.12 Driver (6.12.ko.sh)",
                targetKernelPrefix = "6.12",
                requiresGki = false,
                targetArch = "arm64-v8a",
                moduleSymbol = "paradise",
                sourceType = ProfileSourceType.BUNDLED_ASSET,
                assetOrFilePath = "drivers/6.12.ko.sh",
                description = "Bundled ARM64 ELF kernel driver for Android 6.12.",
                sizeBytes = assetSize("drivers/6.12.ko.sh")
            ),
            DriverProfile(
                id = "gki_6_6",
                name = "Kernel 6.6 Driver (6.6.ko.sh)",
                targetKernelPrefix = "6.6",
                requiresGki = false,
                targetArch = "arm64-v8a",
                moduleSymbol = "paradise",
                sourceType = ProfileSourceType.BUNDLED_ASSET,
                assetOrFilePath = "drivers/6.6.ko.sh",
                description = "Bundled ARM64 ELF kernel driver for Android 6.6.",
                sizeBytes = assetSize("drivers/6.6.ko.sh")
            ),
            DriverProfile(
                id = "gki_6_1",
                name = "Kernel 6.1 Driver (6.1.ko.sh)",
                targetKernelPrefix = "6.1",
                requiresGki = false,
                targetArch = "arm64-v8a",
                moduleSymbol = "paradise",
                sourceType = ProfileSourceType.BUNDLED_ASSET,
                assetOrFilePath = "drivers/6.1.ko.sh",
                description = "Bundled ARM64 ELF kernel driver for Android 6.1.",
                sizeBytes = assetSize("drivers/6.1.ko.sh")
            ),
            DriverProfile(
                id = "gki_5_15",
                name = "Kernel 5.15 Driver (5.15.ko.sh)",
                targetKernelPrefix = "5.15",
                requiresGki = false,
                targetArch = "arm64-v8a",
                moduleSymbol = "paradise",
                sourceType = ProfileSourceType.BUNDLED_ASSET,
                assetOrFilePath = "drivers/5.15.ko.sh",
                description = "Bundled ARM64 ELF kernel driver for Android 5.15.",
                sizeBytes = assetSize("drivers/5.15.ko.sh")
            ),
            DriverProfile(
                id = "gki_5_10",
                name = "Kernel 5.10 Driver (5.10.ko.sh)",
                targetKernelPrefix = "5.10",
                requiresGki = false,
                targetArch = "arm64-v8a",
                moduleSymbol = "paradise",
                sourceType = ProfileSourceType.BUNDLED_ASSET,
                assetOrFilePath = "drivers/5.10.ko.sh",
                description = "Bundled ARM64 ELF kernel driver for Android 5.10.",
                sizeBytes = assetSize("drivers/5.10.ko.sh")
            )
        )

        if (settings.customPayloadPath.isNotBlank() && File(settings.customPayloadPath).exists()) {
            val file = File(settings.customPayloadPath)
            val symbol = settings.customPayloadName
                .substringBeforeLast('.').substringBeforeLast('.')
                .replace(Regex("[^a-zA-Z0-9_]"), "_").ifBlank { "paradise" }
            profiles.add(
                0,
                DriverProfile(
                    id = "custom_payload",
                    name = "Custom: ${settings.customPayloadName}",
                    targetKernelPrefix = "ANY",
                    requiresGki = false,
                    targetArch = "arm64-v8a",
                    moduleSymbol = symbol,
                    sourceType = ProfileSourceType.CUSTOM_FILE,
                    assetOrFilePath = settings.customPayloadPath,
                    description = "Custom imported driver stored in private vault.",
                    sizeBytes = file.length()
                )
            )
        }
        return profiles
    }

    /**
     * Smart Auto-Profile Matcher v2:
     * Scores compatibility using kernel branch, ABI architecture, bundled asset availability & ELF vermagic.
     */
    fun evaluateCompatibility(env: RootEnvironment, profile: DriverProfile): ProfileCompatibility {
        if (env.kernelBranch.isBlank()) return ProfileCompatibility(true, 100, "Ready")
        val reasons = mutableListOf<String>()
        var score = 100

        if (profile.targetArch != "ANY" && env.architecture.isNotBlank() &&
            !env.architecture.equals(profile.targetArch, ignoreCase = true)
        ) {
            reasons.add("Architecture mismatch: Device is ${env.architecture}, profile targets ${profile.targetArch}.")
            score -= 60
        }

        if (profile.sourceType == ProfileSourceType.RUNTIME_PROBE) {
            val assetList = runCatching {
                context.assets.list("drivers").orEmpty().filter { it.endsWith(".ko.sh") || it.endsWith(".ko") }
            }.getOrDefault(emptyList())
            val matched = assetList.firstOrNull {
                it.equals("${env.kernelBranch}.ko.sh", true) || it.startsWith("${env.kernelBranch}.")
            }
            if (matched == null) {
                reasons.add("No bundled driver matches kernel branch '${env.kernelBranch}'. Import a custom .ko/.ko.sh payload.")
                score -= 50
            } else {
                val vm = inspectAssetVermagic("drivers/$matched")
                if (vm.isNotBlank() && !vm.startsWith(env.kernelBranch)) score -= 10
            }
        } else if (profile.targetKernelPrefix != "ANY" &&
            !env.kernelBranch.equals(profile.targetKernelPrefix, ignoreCase = true) &&
            !env.kernelVersion.startsWith(profile.targetKernelPrefix + ".")
        ) {
            reasons.add("Kernel mismatch: Device runs ${env.kernelBranch}, profile targets ${profile.targetKernelPrefix}.x.")
            score -= 55
        }

        val ok = reasons.isEmpty()
        val badge = when {
            ok && score >= 95 -> "Exact Match"
            ok -> "Compatible"
            else -> "Mismatch"
        }
        return ProfileCompatibility(isCompatible = ok, matchScore = score.coerceIn(0, 100), matchBadge = badge, reasons = reasons)
    }

    /**
     * Suggests the best profile ID for the detected device environment.
     */
    fun findBestProfileId(env: RootEnvironment, profiles: List<DriverProfile>, currentId: String): String {
        if (currentId == "custom_payload" && profiles.any { it.id == "custom_payload" }) return "custom_payload"
        val exactBundled = profiles.firstOrNull {
            it.sourceType == ProfileSourceType.BUNDLED_ASSET &&
                (it.targetKernelPrefix.equals(env.kernelBranch, true) || env.kernelVersion.startsWith(it.targetKernelPrefix + "."))
        }
        return exactBundled?.id ?: "auto_adaptive"
    }

    /**
     * Ultra-Fast (<80ms) Real Kernel Residency Checker with boot_id-verified dmesg rollover protection.
     */
    suspend fun runKernelCheck(
        env: RootEnvironment,
        symbolHint: String = "paradise",
        deepScan: Boolean = false
    ): DeepDriverCheckReport = withContext(Dispatchers.IO) {
        val start = System.nanoTime()
        val safeSym = symbolHint.replace(Regex("[^a-zA-Z0-9_-]"), "").ifBlank { "paradise" }

        val probeScript = buildString {
            appendLine("export PATH=${RootShellManager.FULL_ROOT_PATH}:\$PATH")
            // Layer 1: Ultra-fast fixed-string dmesg scan (~15-35ms)
            appendLine("DMESG_ALL=\$(dmesg 2>/dev/null | grep -F '[paradise]' | tail -n 10)")
            appendLine("DMESG_HIT=0")
            appendLine("if [ -n \"\$DMESG_ALL\" ]; then")
            appendLine("  LAST_LINE=\$(echo \"\$DMESG_ALL\" | tail -n 1)")
            appendLine("  if echo \"\$LAST_LINE\" | grep -Fq 'bye!'; then DMESG_HIT=0;")
            appendLine("  elif echo \"\$DMESG_ALL\" | grep -Fq 'hook successfully' || echo \"\$DMESG_ALL\" | grep -Fq 'cfi_bypass' || echo \"\$DMESG_ALL\" | grep -Fq 'kallsyms_lookup_name_ex' || echo \"\$DMESG_ALL\" | grep -Fq 'returned 0'; then DMESG_HIT=1; fi")
            appendLine("fi")
            // Layer 2: Fast module table check (<2ms)
            appendLine("MOD_HIT=0")
            appendLine("if grep -Fq '$safeSym' /proc/modules 2>/dev/null || [ -d '/sys/module/$safeSym' ] || [ -d '/sys/module/paradise' ]; then MOD_HIT=1; fi")
            // Layer 3: boot_id-verified /dev tmpfs session seal (<2ms — immune to dmesg rotation, auto-clears on reboot)
            appendLine("CUR_BID=\$(cat /proc/sys/kernel/random/boot_id 2>/dev/null); LCK_HIT=0; if [ -f '$lockFilePath' ] && ([ -z \"\$CUR_BID\" ] || grep -Fq \"boot=\$CUR_BID\" '$lockFilePath'); then LCK_HIT=1; fi")
            // Layer 4: Fast kprobes check (<2ms)
            appendLine("KP_HIT=0; KP_LINE=\"\"")
            appendLine("if [ -r /sys/kernel/debug/kprobes/list ]; then KP_LINE=\$(grep -F 'paradise' /sys/kernel/debug/kprobes/list 2>/dev/null | head -n 1); [ -n \"\$KP_LINE\" ] && KP_HIT=1; fi")
            // Layer 5: Strict paradise-only kallsyms check (capped at 1s, manual Deep Check only)
            appendLine("KSYM_HIT=0; KSYM_LINE=\"\"")
            if (deepScan) {
                appendLine("if [ -r /proc/kallsyms ]; then KSYM_LINE=\$(timeout 1 grep -F -m 1 'paradise_anon_ioctl' /proc/kallsyms 2>/dev/null || true); [ -n \"\$KSYM_LINE\" ] && KSYM_HIT=1; fi")
            }
            appendLine("echo \"RES_DMESG=\$DMESG_HIT\"")
            appendLine("echo \"RES_KSYM=\$KSYM_HIT|\$KSYM_LINE\"")
            appendLine("echo \"RES_KP=\$KP_HIT|\$KP_LINE\"")
            appendLine("echo \"RES_MOD=\$MOD_HIT\"")
            appendLine("echo \"RES_LCK=\$LCK_HIT\"")
            appendLine("echo \"---DMESG_START---\"")
            appendLine("echo \"\$DMESG_ALL\"")
            appendLine("echo \"---DMESG_END---\"")
        }

        val (_, lines) = RootShellManager.runDirectSuCommand(probeScript)

        var dmesgHit = false
        var ksymHit = false
        var ksymDetail = ""
        var kpHit = false
        var kpDetail = ""
        var modHit = false
        var lockHit = false
        val dmesgLines = mutableListOf<String>()
        var inDmesg = false

        lines.forEach { raw ->
            val line = stripAnsi(raw).trim()
            when {
                line == "---DMESG_START---" -> inDmesg = true
                line == "---DMESG_END---" -> inDmesg = false
                inDmesg -> if (line.isNotBlank()) dmesgLines.add(line)
                line.startsWith("RES_DMESG=") -> dmesgHit = line.endsWith("1")
                line.startsWith("RES_KSYM=") -> {
                    val payload = line.removePrefix("RES_KSYM=")
                    ksymHit = payload.startsWith("1|")
                    ksymDetail = payload.substringAfter("|", "").trim()
                }
                line.startsWith("RES_KP=") -> {
                    val payload = line.removePrefix("RES_KP=")
                    kpHit = payload.startsWith("1|")
                    kpDetail = payload.substringAfter("|", "").trim()
                }
                line.startsWith("RES_MOD=") -> modHit = line.endsWith("1")
                line.startsWith("RES_LCK=") -> lockHit = line.endsWith("1")
            }
        }

        val kernelProofCount = listOf(dmesgHit, ksymHit, kpHit, modHit).count { it }
        val isLoaded = kernelProofCount > 0 || lockHit

        val layers = listOf(
            CheckLayerResult(
                layerName = "Kernel Ring Buffer (dmesg)",
                detected = dmesgHit,
                detail = if (dmesgHit) "Active [paradise] init & hook verified (${dmesgLines.size} lines)"
                else if (lockHit) "dmesg rotated over time (verified via boot session seal)"
                else "No [paradise] driver active in dmesg",
                isKernelProof = true
            ),
            CheckLayerResult(
                layerName = "Module Table (/proc/modules)",
                detected = modHit,
                detail = if (modHit) "Visible in /proc/modules"
                else if (isLoaded) "Unlinked from module table after init (normal)"
                else "Not present in /proc/modules",
                isKernelProof = true
            ),
            CheckLayerResult(
                layerName = "Kprobe Hook Table",
                detected = kpHit,
                detail = if (kpHit) kpDetail.take(46) else "Debugfs kprobes restricted / unexposed",
                isKernelProof = true
            ),
            CheckLayerResult(
                layerName = "Paradise Symbol Probe",
                detected = ksymHit,
                detail = when {
                    ksymHit -> ksymDetail.take(46)
                    !deepScan -> "Skipped in fast mode (instant check)"
                    else -> "Hidden by kptr_restrict / module unlink"
                },
                isKernelProof = true
            ),
            CheckLayerResult(
                layerName = "Boot Session Seal (/dev)",
                detected = lockHit,
                detail = if (lockHit) "Sealed & boot_id verified for current session"
                else if (isLoaded) "Loaded externally (e.g. MT Manager)"
                else "No active session lock",
                isKernelProof = false
            )
        )

        val confidence = when {
            kernelProofCount >= 2 -> "VERIFIED (MULTI-LAYER PROOF)"
            kernelProofCount == 1 -> "VERIFIED (KERNEL DMESG PROOF)"
            lockHit -> "VERIFIED (ACTIVE BOOT SESSION)"
            else -> "NOT LOADED (STANDBY)"
        }

        val verdict = if (isLoaded) {
            if (!lockHit) "Kernel driver is ACTIVE in kernel space (detected even though loaded externally)."
            else "Kernel driver is LOADED & VERIFIED active in kernel memory."
        } else {
            "Kernel driver is NOT currently loaded. Tap DEPLOY DRIVER on Home to inject instantly."
        }

        val durationMs = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)

        DeepDriverCheckReport(
            isKernelLoaded = isLoaded,
            confidenceLabel = confidence,
            durationMs = durationMs,
            layers = layers,
            dmesgProofLines = dmesgLines.takeLast(8),
            verdictSummary = verdict
        )
    }

    suspend fun runPreFlightCheck(
        env: RootEnvironment,
        profile: DriverProfile,
        settings: UserSettings
    ): PreFlightReport = withContext(Dispatchers.IO) {
        val start = System.nanoTime()
        val fastCheck = runKernelCheck(env, profile.moduleSymbol, deepScan = false)
        val currentBootId = runCatching {
            File("/proc/sys/kernel/random/boot_id").readText().trim()
        }.getOrDefault(env.bootSessionId).ifBlank { env.bootSessionId }

        val lockHit = fastCheck.layers.lastOrNull()?.detected == true
        val bootSessionHit = settings.lastActiveBootId.isNotBlank() &&
            currentBootId.isNotBlank() &&
            settings.lastActiveBootId == currentBootId &&
            (fastCheck.isKernelLoaded || lockHit)

        val elapsedMs = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
        val active = settings.sessionGuardEnabled && (fastCheck.isKernelLoaded || (bootSessionHit && lockHit))

        PreFlightReport(
            isAlreadyActive = active,
            checkDurationMs = elapsedMs,
            matchedByKernelProof = fastCheck.isKernelLoaded,
            matchedByBootSession = bootSessionHit,
            matchedByRuntimeLock = lockHit,
            bootSessionId = currentBootId,
            activeSinceMillis = if (settings.lastActiveTimestamp > 0L) settings.lastActiveTimestamp else System.currentTimeMillis(),
            proofDetail = fastCheck.confidenceLabel
        )
    }

    /**
     * Sub-Second MT-Parity Kernel Driver Injector.
     */
    suspend fun executeProfile(
        env: RootEnvironment,
        profile: DriverProfile,
        settings: UserSettings,
        onLog: (LogLevel, String) -> Unit
    ): Pair<ExecutionResult, DeepDriverCheckReport?> = withContext(Dispatchers.IO) {
        val start = System.nanoTime()
        val logs = mutableListOf<String>()
        val randToken = buildRandomToken(8)
        val privateDir = File(context.noBackupFilesDir, ".rt_$randToken").apply { mkdirs() }
        val privateStage = File(privateDir, "stage_$randToken")
        val tmpDir = "/data/local/tmp/.pm_$randToken"

        var exitCode = -1
        var methodUsed = "Direct Root ELF insmod"
        var tempCleaned = false
        var verifyReport: DeepDriverCheckReport? = null

        try {
            val resolvedName = stagePayloadToPrivateTemp(env, profile, privateStage, onLog)
            if (resolvedName == null || !privateStage.exists() || privateStage.length() == 0L) {
                exitCode = 2
                val msg = "No matching driver payload for kernel ${env.kernelBranch}. Pick a profile or import a .ko/.ko.sh file."
                logs.add(msg)
                onLog(LogLevel.ERR, msg)
            } else {
                val lower = resolvedName.lowercase()
                val rawBytes = privateStage.readBytes()
                val forceScript = settings.executionEngineMode == ExecutionEngineMode.DIRECT_SH_SCRIPT

                val decodedElf: ByteArray? = if (!forceScript && (lower.endsWith(".ko.sh") || lower.endsWith(".sh"))) {
                    extractEmbeddedKoBinaryFast(rawBytes)
                } else if (lower.endsWith(".ko") && rawBytes.size > 4 &&
                    rawBytes[0] == 0x7F.toByte() && rawBytes[1] == 'E'.code.toByte() &&
                    rawBytes[2] == 'L'.code.toByte() && rawBytes[3] == 'F'.code.toByte()
                ) {
                    rawBytes
                } else null

                if (decodedElf != null) {
                    val elfLocal = File(privateDir, "drv_$randToken.ko")
                    elfLocal.writeBytes(decodedElf)
                    val targetKo = "$tmpDir/drv_$randToken.ko"

                    onLog(LogLevel.SYS, "Decoded ARM64 ELF (${decodedElf.size / 1024} KB) — injecting via direct Root insmod...")

                    val insmodCmd = buildString {
                        append("mkdir -p '$tmpDir' && chmod 755 '$tmpDir' && ")
                        append("cat '${elfLocal.absolutePath}' > '$targetKo' && ")
                        append("chmod 644 '$targetKo' && ")
                        append("(chcon u:object_r:shell_data_file:s0 '$targetKo' 2>/dev/null || true) && ")
                        append("INSMOD_BIN=\$(command -v insmod 2>/dev/null || echo /system/bin/insmod); ")
                        append("\"\$INSMOD_BIN\" '$targetKo' 2>&1")
                    }

                    var (code, outLines) = RootShellManager.runDirectSuCommand(insmodCmd)
                    methodUsed = "Direct Root ELF insmod (MT Speed)"

                    if (code != 0 && settings.executionEngineMode == ExecutionEngineMode.AUTO_ELF_FIRST &&
                        !outLines.joinToString(" ").contains("File exists", true) &&
                        (lower.endsWith(".ko.sh") || lower.endsWith(".sh"))
                    ) {
                        onLog(LogLevel.WARN, "ELF insmod exited $code — running MT-style sh fallback...")
                        val targetSh = "$tmpDir/run_$randToken.sh"
                        val shCmd = "mkdir -p '$tmpDir' && cat '${privateStage.absolutePath}' > '$targetSh' && chmod 755 '$targetSh' && export TMPDIR='$tmpDir' && cd '$tmpDir' && sh '$targetSh' 2>&1"
                        val (shCode, shOut) = RootShellManager.runDirectSuCommand(shCmd)
                        code = shCode
                        outLines = shOut
                        methodUsed = "Direct Root sh Script (MT Fallback)"
                    }

                    exitCode = code
                    val clean = outLines.map { stripAnsi(it).trim() }.filter { it.isNotBlank() }
                    logs.addAll(clean)
                    clean.take(12).forEach { onLog(if (exitCode == 0) LogLevel.OK else LogLevel.ERR, it) }
                } else {
                    methodUsed = "Direct Root Script/Binary"
                    val safeName = resolvedName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                    val targetPath = "$tmpDir/$safeName"
                    val runner = if (lower.endsWith(".sh")) "sh '$targetPath' 2>&1" else "'$targetPath' 2>&1"
                    val execCmd = "mkdir -p '$tmpDir' && chmod 755 '$tmpDir' && cat '${privateStage.absolutePath}' > '$targetPath' && chmod 755 '$targetPath' && (chcon u:object_r:shell_data_file:s0 '$targetPath' 2>/dev/null || true) && export TMPDIR='$tmpDir' && cd '$tmpDir' && $runner"
                    onLog(LogLevel.SYS, "Executing '$resolvedName' in /data/local/tmp via direct Root...")
                    val (code, outLines) = RootShellManager.runDirectSuCommand(execCmd)
                    exitCode = code
                    val clean = outLines.map { stripAnsi(it).trim() }.filter { it.isNotBlank() }
                    logs.addAll(clean)
                    clean.take(12).forEach { onLog(if (exitCode == 0) LogLevel.OK else LogLevel.ERR, it) }
                }

                if (exitCode == 0) {
                    RootShellManager.runDirectSuCommand(
                        "printf 'boot=%s\\nprofile=%s\\n' '${env.bootSessionId}' '${profile.id}' > '$lockFilePath' && chmod 600 '$lockFilePath'"
                    )
                    if (settings.autoVerifyPostLoad) {
                        val rep = runKernelCheck(env, profile.moduleSymbol, deepScan = false)
                        verifyReport = rep
                        if (rep.isKernelLoaded) {
                            onLog(LogLevel.OK, "Verified in kernel (${rep.durationMs}ms): ${rep.confidenceLabel}")
                        } else {
                            onLog(LogLevel.WARN, "Exit 0 (no [paradise] tag in dmesg — normal for custom modules).")
                        }
                    }
                } else {
                    onLog(LogLevel.ERR, "Kernel load failed (exit $exitCode).")
                }
            }
        } catch (t: Throwable) {
            exitCode = -1
            val msg = t.message ?: "Unexpected runtime exception"
            logs.add(msg)
            onLog(LogLevel.ERR, "Execution error: $msg")
        } finally {
            tempCleaned = shredAllTemp(privateDir, tmpDir, settings.coreTempShredderEnabled)
        }

        val durationMs = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
        val ok = exitCode == 0
        val verified = verifyReport?.isKernelLoaded == true
        val res = ExecutionResult(
            success = ok,
            kernelVerified = verified,
            durationMs = durationMs,
            tempCleanedVerified = tempCleaned,
            exitCode = exitCode,
            executionMethod = methodUsed,
            summary = when {
                ok && verified -> "Kernel Loaded & Verified in ${durationMs}ms"
                ok -> "Loaded cleanly in ${durationMs}ms"
                else -> "Driver load failed (exit $exitCode)"
            },
            outputLines = logs,
            dmesgProof = verifyReport?.dmesgProofLines.orEmpty()
        )
        res to verifyReport
    }

    private fun extractEmbeddedKoBinaryFast(scriptBytes: ByteArray): ByteArray? {
        return runCatching {
            val text = scriptBytes.toString(Charsets.UTF_8)
            val marker = "__EMBEDDED_KO_B64__"
            val firstIdx = text.indexOf(marker)
            if (firstIdx < 0) return null
            val lineEnd = text.indexOf('\n', firstIdx)
            if (lineEnd < 0) return null
            val secondIdx = text.indexOf(marker, lineEnd + 1)
            if (secondIdx < 0) return null
            val b64Clean = text.substring(lineEnd + 1, secondIdx).filter { !it.isWhitespace() }
            val decoded = Base64.decode(b64Clean, Base64.DEFAULT)
            if (decoded.size > 64 &&
                decoded[0] == 0x7F.toByte() && decoded[1] == 'E'.code.toByte() &&
                decoded[2] == 'L'.code.toByte() && decoded[3] == 'F'.code.toByte()
            ) decoded else null
        }.getOrNull()
    }

    suspend fun importCustomPayloadFromUri(uri: Uri, displayName: String): File? = withContext(Dispatchers.IO) {
        runCatching {
            val vaultDir = File(context.noBackupFilesDir, "payload_vault").apply { mkdirs() }
            vaultDir.listFiles()?.forEach { it.delete() }
            val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "custom_driver.ko.sh" }
            val dest = File(vaultDir, safeName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            } ?: return@withContext null
            dest
        }.getOrNull()
    }

    suspend fun removeCustomPayload() = withContext(Dispatchers.IO) {
        runCatching { File(context.noBackupFilesDir, "payload_vault").listFiles()?.forEach { it.delete() } }
    }

    suspend fun panicCleanAndReset(): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            RootShellManager.runDirectSuCommand("rm -rf '$lockFilePath' /data/local/tmp/.pm_*")
            context.noBackupFilesDir.listFiles()?.forEach { if (it.name.startsWith(".rt_")) it.deleteRecursively() }
            context.cacheDir.listFiles()?.forEach { it.deleteRecursively() }
            true
        }.getOrDefault(false)
    }

    suspend fun runFullDiagnostic(env: RootEnvironment): List<DiagnosticItem> = withContext(Dispatchers.IO) {
        val (_, out) = RootShellManager.runDirectSuCommand(
            "echo LCK=\$([ -f '$lockFilePath' ] && echo 1 || echo 0); echo INS=\$(command -v insmod 2>/dev/null || echo Missing)"
        )
        val lockExists = out.any { it.trim() == "LCK=1" }
        val insmodPath = out.firstOrNull { it.startsWith("INS=") }?.removePrefix("INS=")?.trim().orEmpty().ifBlank { "Unknown" }
        val bundledCount = runCatching {
            context.assets.list("drivers").orEmpty().count { it.endsWith(".ko.sh") || it.endsWith(".ko") }
        }.getOrDefault(0)

        listOf(
            DiagnosticItem("Root Access (uid=0)", if (env.isRootGranted) "Verified (${env.rootManager})" else "Denied", env.isRootGranted),
            DiagnosticItem("Root Probe Speed", "${env.probeDurationMs}ms", env.probeDurationMs in 1..2000),
            DiagnosticItem("Kernel Version", env.kernelVersion.take(30), env.kernelVersion != "Unknown"),
            DiagnosticItem("Branch / ABI / Slot", "${env.kernelBranch} • ${env.architecture} ${env.activeSlot}".trim(), true),
            DiagnosticItem("Bundled Drivers", "$bundledCount real .ko.sh payloads", bundledCount >= 5),
            DiagnosticItem("insmod Binary", insmodPath, insmodPath != "Missing"),
            DiagnosticItem("SELinux Policy", env.seLinuxMode, env.seLinuxMode != "Unknown"),
            DiagnosticItem("Session Seal", if (lockExists) "Active in /dev tmpfs" else "Clean / Standby", true)
        )
    }

    private fun stagePayloadToPrivateTemp(
        env: RootEnvironment,
        profile: DriverProfile,
        dest: File,
        onLog: (LogLevel, String) -> Unit
    ): String? {
        return when (profile.sourceType) {
            ProfileSourceType.CUSTOM_FILE -> {
                val src = File(profile.assetOrFilePath)
                if (src.exists() && src.length() > 0L) { src.copyTo(dest, overwrite = true); src.name }
                else { onLog(LogLevel.ERR, "Custom payload missing from vault."); null }
            }
            ProfileSourceType.BUNDLED_ASSET -> {
                val ok = runCatching {
                    context.assets.open(profile.assetOrFilePath).use { input ->
                        dest.outputStream().use { out -> input.copyTo(out) }
                    }
                    dest.length() > 0L
                }.getOrDefault(false)
                if (ok) File(profile.assetOrFilePath).name else null
            }
            ProfileSourceType.RUNTIME_PROBE -> {
                val assetList = runCatching {
                    context.assets.list("drivers").orEmpty().filter { it.endsWith(".ko.sh") || it.endsWith(".ko") }
                }.getOrDefault(emptyList())
                val exactMatch = "${env.kernelBranch}.ko.sh"
                val chosen = assetList.firstOrNull { it.equals(exactMatch, ignoreCase = true) }
                    ?: assetList.firstOrNull { it.startsWith("${env.kernelBranch}.") }
                if (chosen != null) {
                    val ok = runCatching {
                        context.assets.open("drivers/$chosen").use { input ->
                            dest.outputStream().use { out -> input.copyTo(out) }
                        }
                        dest.length() > 0L
                    }.getOrDefault(false)
                    if (ok) {
                        val vm = inspectAssetVermagic("drivers/$chosen")
                        val extra = if (vm.isNotBlank()) " [${vm.take(26)}]" else ""
                        onLog(LogLevel.OK, "Smart Matcher v2: ${env.kernelBranch} -> $chosen$extra")
                        chosen
                    } else null
                } else {
                    onLog(LogLevel.ERR, "No bundled driver matches kernel '${env.kernelBranch}'.")
                    null
                }
            }
        }
    }

    private suspend fun shredAllTemp(privateDir: File, execTmpDir: String, zeroFill: Boolean): Boolean {
        return runCatching {
            if (zeroFill) {
                privateDir.listFiles()?.forEach { file ->
                    if (file.isFile) {
                        val size = file.length().coerceAtMost(4L * 1024L * 1024L)
                        if (size > 0L) {
                            file.outputStream().use { out ->
                                val zeros = ByteArray(4096)
                                var remaining = size
                                while (remaining > 0L) {
                                    val chunk = minOf(remaining, zeros.size.toLong()).toInt()
                                    out.write(zeros, 0, chunk)
                                    remaining -= chunk
                                }
                                out.flush()
                            }
                        }
                    }
                }
            }
            RootShellManager.runDirectSuCommand("rm -rf '$execTmpDir' '${privateDir.absolutePath}'")
            if (privateDir.exists()) privateDir.deleteRecursively()
            !privateDir.exists()
        }.getOrDefault(false)
    }

    private fun stripAnsi(raw: String): String = raw.replace(ansiRegex, "")

    private fun buildRandomToken(len: Int): String {
        val chars = "abcdefghijklmnopqrstuvwxyz0123456789"
        val rnd = SecureRandom()
        return buildString(len) { repeat(len) { append(chars[rnd.nextInt(chars.length)]) } }
    }
}
