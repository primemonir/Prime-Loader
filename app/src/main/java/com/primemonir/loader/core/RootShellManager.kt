package com.primemonir.loader.core

import android.system.Os
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader

object RootShellManager {

    const val FULL_ROOT_PATH =
        "/data/adb/ksu/bin:/data/adb/ap/bin:/data/adb/magisk:/sbin:/system/bin:/system/xbin:/vendor/bin:/apex/com.android.runtime/bin"

    /**
     * 0ms Native Syscall Snapshot (frame-1 instant telemetry — no root shell wait needed).
     */
    fun instantLocalSnapshot(): RootEnvironment {
        val uname = runCatching { Os.uname() }.getOrNull()
        val kernel = uname?.release?.takeIf { it.isNotBlank() }
            ?: System.getProperty("os.version")
            ?: "Unknown"
        val arch = normalizeArch(uname?.machine.orEmpty())
        val bootId = runCatching {
            File("/proc/sys/kernel/random/boot_id").readText().trim()
        }.getOrDefault("N/A")

        return RootEnvironment(
            checked = false,
            isRootGranted = false,
            rootManager = "Checking Root...",
            rootPersistence = RootPersistenceType.UNKNOWN,
            kernelVersion = kernel,
            kernelBranch = parseKernelBranch(kernel),
            isGki = isGkiKernel(kernel),
            architecture = arch,
            seLinuxMode = "Checking...",
            bootSessionId = bootId,
            telemetry = readHardwareTelemetry()
        )
    }

    /**
     * Ultra-Fast (<100ms) Single-Batch Root Probe.
     * Accurately distinguishes KernelSU Next, KernelSU, APatch, Magisk,
     * and detects Permanent vs Temporary / LKM / Jailbreak root mode.
     */
    suspend fun probeEnvironment(): RootEnvironment = withContext(Dispatchers.IO) {
        val start = System.nanoTime()
        val snap = instantLocalSnapshot()

        val shell = runCatching { Shell.getShell() }.getOrNull()
        val isRoot = shell?.isRoot == true

        if (!isRoot) {
            val directCheck = runDirectSuCommand("id")
            if (directCheck.first != 0 || !directCheck.second.joinToString(" ").contains("uid=0")) {
                val hasSuBinary = listOf(
                    "/system/bin/su", "/system/xbin/su", "/sbin/su", "/vendor/bin/su",
                    "/data/adb/ksu/bin/su", "/data/adb/ap/bin/su", "/data/adb/magisk/magisk"
                ).any { runCatching { File(it).exists() }.getOrDefault(false) }

                val reason = when {
                    shell == null -> RootFailureReason.SHELL_TIMEOUT
                    hasSuBinary -> RootFailureReason.PERMISSION_DENIED
                    else -> RootFailureReason.NO_SU_BINARY
                }
                val ms = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
                return@withContext snap.copy(
                    checked = true,
                    isRootGranted = false,
                    failureReason = reason,
                    rootManager = if (hasSuBinary) "SU Detected (Denied)" else "Not Rooted",
                    rootPersistence = RootPersistenceType.NOT_ROOTED,
                    seLinuxMode = "Restricted",
                    probeDurationMs = ms
                )
            }
        }

        val probeScript = buildString {
            appendLine("export PATH=$FULL_ROOT_PATH:\$PATH")
            appendLine("echo \"UID=\$(id -u 2>/dev/null || echo 1)\"")
            appendLine("echo \"SELINUX=\$(getenforce 2>/dev/null || echo Unknown)\"")
            appendLine("echo \"SLOT=\$(getprop ro.boot.slot_suffix 2>/dev/null)\"")
            appendLine("echo \"BOOTID=\$(cat /proc/sys/kernel/random/boot_id 2>/dev/null || echo unknown)\"")
            appendLine("if [ -x /data/adb/magisk/busybox ] || [ -x /data/adb/ksu/bin/busybox ] || [ -x /data/adb/ap/bin/busybox ] || command -v busybox >/dev/null 2>&1; then echo 'BUSYBOX=1'; else echo 'BUSYBOX=0'; fi")
            appendLine("SUV=\$(su -v 2>/dev/null | head -n1)")
            appendLine("KSUV=\$(/data/adb/ksud -V 2>/dev/null | head -n1)")
            appendLine("SUPATH=\$(command -v su 2>/dev/null || echo '')")
            appendLine("if pm path com.rifsxd.ksunext >/dev/null 2>&1 || echo \"\$SUV \$KSUV\" | grep -qi 'next'; then echo 'RMGR=KernelSU Next';")
            appendLine("elif echo \"\$SUV\" | grep -qiE 'ksu|kernelsu' || [ -d /data/adb/ksu ] || [ -x /data/adb/ksud ] || [ -d /sys/module/kernelsu ]; then echo 'RMGR=KernelSU';")
            appendLine("elif echo \"\$SUV\" | grep -qi 'apatch' || [ -d /data/adb/ap ] || [ -x /data/adb/apd ]; then echo 'RMGR=APatch';")
            appendLine("elif echo \"\$SUV\" | grep -qi 'magisk' || [ -d /data/adb/magisk ] || command -v magisk >/dev/null 2>&1; then MVER=\$(magisk -v 2>/dev/null | cut -d: -f1); echo \"RMGR=Magisk \$MVER\";")
            appendLine("elif [ -n \"\$SUV\" ]; then echo \"RMGR=\$SUV\";")
            appendLine("else echo 'RMGR=Root (uid=0)'; fi")
            // Permanent vs Temporary / Jailbreak / Live-LKM root check
            appendLine("RTYPE=UNKNOWN")
            appendLine("if echo \"\$SUV \$KSUV \$SUPATH\" | grep -qiE 'jailbreak|temp|tmpfs|live'; then RTYPE=TEMP;")
            appendLine("elif echo \"\$SUPATH\" | grep -qE '^/dev/|^/data/local/tmp/'; then RTYPE=TEMP;")
            appendLine("elif [ -f /data/adb/ksu/lkm_mode ] || (grep -qi 'kernelsu' /proc/modules 2>/dev/null && [ ! -f /data/adb/ksu/boot_patched ] && [ ! -x /data/adb/ksud ]); then RTYPE=TEMP;")
            appendLine("elif [ -x /data/adb/ksud ] || [ -d /data/adb/ksu ] || [ -d /data/adb/magisk ] || [ -d /data/adb/ap ] || [ -x /data/adb/apd ]; then RTYPE=PERM; fi")
            appendLine("echo \"RTYPE=\$RTYPE\"")
        }

        val (_, lines) = runDirectSuCommand(probeScript)
        val map = mutableMapOf<String, String>()
        lines.forEach { line ->
            val idx = line.indexOf('=')
            if (idx > 0) map[line.substring(0, idx).trim()] = line.substring(idx + 1).trim()
        }

        val uid = map["UID"] ?: "1"
        val ms = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
        if (uid != "0") {
            return@withContext snap.copy(
                checked = true,
                isRootGranted = false,
                failureReason = RootFailureReason.PERMISSION_DENIED,
                rootManager = "UID Verification Failed",
                rootPersistence = RootPersistenceType.NOT_ROOTED,
                probeDurationMs = ms
            )
        }

        val persistence = when (map["RTYPE"]) {
            "PERM" -> RootPersistenceType.PERMANENT
            "TEMP" -> RootPersistenceType.TEMPORARY_LKM_JAILBREAK
            else -> RootPersistenceType.UNKNOWN
        }

        snap.copy(
            checked = true,
            isRootGranted = true,
            failureReason = RootFailureReason.NONE,
            rootManager = map["RMGR"].orEmpty().ifBlank { "Root (uid=0)" },
            rootPersistence = persistence,
            seLinuxMode = map["SELINUX"].orEmpty().ifBlank { "Unknown" },
            activeSlot = map["SLOT"].orEmpty(),
            bootSessionId = map["BOOTID"].orEmpty().ifBlank { snap.bootSessionId },
            busyboxAvailable = map["BUSYBOX"] == "1",
            probeDurationMs = ms,
            telemetry = readHardwareTelemetry()
        )
    }

    /**
     * Direct independent `su -c` process (identical to MT Manager; never blocked by libsu queue).
     */
    suspend fun runDirectSuCommand(command: String): Pair<Int, List<String>> = withContext(Dispatchers.IO) {
        try {
            val wrapped = "export PATH=$FULL_ROOT_PATH:\$PATH; $command"
            val proc = ProcessBuilder("su", "-c", wrapped)
                .redirectErrorStream(true)
                .start()
            val lines = BufferedReader(InputStreamReader(proc.inputStream)).use { it.readLines() }
            val code = proc.waitFor()
            code to lines
        } catch (e: Exception) {
            -1 to listOf("Direct su error: ${e.message ?: "su binary unavailable"}")
        }
    }

    suspend fun runRootCommand(command: String): Pair<Int, List<String>> = withContext(Dispatchers.IO) {
        runDirectSuCommand(command)
    }

    suspend fun fetchDmesg(filter: String = "", maxLines: Int = 140): List<String> = withContext(Dispatchers.IO) {
        val safeFilter = filter.replace("'", "").replace("\"", "").trim()
        val cmd = if (safeFilter.isBlank()) "dmesg 2>/dev/null | tail -n $maxLines"
        else "dmesg 2>/dev/null | grep -F -i '$safeFilter' | tail -n $maxLines"
        val (_, out) = runDirectSuCommand(cmd)
        if (out.isEmpty()) listOf("(No matching kernel log lines)") else out
    }

    suspend fun toggleSeLinux(targetPermissive: Boolean): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val valArg = if (targetPermissive) "0" else "1"
        val (code, out) = runDirectSuCommand("setenforce $valArg 2>&1; getenforce 2>/dev/null")
        val current = out.lastOrNull()?.trim().orEmpty().ifBlank { "Unknown" }
        (code == 0) to current
    }

    /**
     * Instant Reboot / Soft Reboot / Recovery / Fastboot via direct independent `su -c`.
     */
    suspend fun powerAction(mode: String): Boolean = withContext(Dispatchers.IO) {
        val cmd = when (mode) {
            "soft_reboot" -> "setprop ctl.restart zygote 2>/dev/null || killall zygote zygote64 2>/dev/null || (stop && start)"
            "recovery" -> "svc power reboot recovery 2>/dev/null || reboot recovery"
            "fastboot" -> "svc power reboot bootloader 2>/dev/null || reboot bootloader"
            else -> "svc power reboot 2>/dev/null || reboot"
        }
        val (code, _) = runDirectSuCommand(cmd)
        if (code != 0) Shell.cmd(cmd).exec().isSuccess else true
    }

    fun readHardwareTelemetry(): HardwareTelemetry {
        var totalKb = 0L
        var availKb = 0L
        var swapTotalKb = 0L
        var swapFreeKb = 0L
        runCatching {
            File("/proc/meminfo").forEachLine { line ->
                when {
                    line.startsWith("MemTotal:") -> totalKb = line.filter(Char::isDigit).toLongOrNull() ?: totalKb
                    line.startsWith("MemAvailable:") -> availKb = line.filter(Char::isDigit).toLongOrNull() ?: availKb
                    line.startsWith("SwapTotal:") -> swapTotalKb = line.filter(Char::isDigit).toLongOrNull() ?: swapTotalKb
                    line.startsWith("SwapFree:") -> swapFreeKb = line.filter(Char::isDigit).toLongOrNull() ?: swapFreeKb
                }
            }
        }
        val swappiness = runCatching {
            File("/proc/sys/vm/swappiness").readText().trim().toIntOrNull() ?: 60
        }.getOrDefault(60)
        val vfsPressure = runCatching {
            File("/proc/sys/vm/vfs_cache_pressure").readText().trim().toIntOrNull() ?: 100
        }.getOrDefault(100)

        val battPct = runCatching {
            File("/sys/class/power_supply/battery/capacity").readText().trim().toIntOrNull() ?: -1
        }.getOrDefault(-1)

        val battTemp = runCatching {
            val raw = File("/sys/class/power_supply/battery/temp").readText().trim().toFloatOrNull() ?: 0f
            if (raw > 100f) raw / 10f else raw
        }.getOrDefault(0f)

        val upSec = runCatching {
            File("/proc/uptime").readText().trim().split(" ").firstOrNull()?.toDoubleOrNull()?.toLong() ?: 0L
        }.getOrDefault(0L)
        val upLabel = when {
            upSec < 60 -> "${upSec}s"
            upSec < 3600 -> "${upSec / 60}m"
            else -> "${upSec / 3600}h ${(upSec % 3600) / 60}m"
        }

        return HardwareTelemetry(
            ramUsedMb = ((totalKb - availKb).coerceAtLeast(0L) / 1024L).toInt(),
            ramTotalMb = (totalKb / 1024L).toInt(),
            swapUsedMb = ((swapTotalKb - swapFreeKb).coerceAtLeast(0L) / 1024L).toInt(),
            swapTotalMb = (swapTotalKb / 1024L).toInt(),
            swappiness = swappiness,
            vfsCachePressure = vfsPressure,
            batteryPercent = battPct,
            batteryTempC = battTemp,
            uptimeLabel = upLabel,
            cpuCores = Runtime.getRuntime().availableProcessors()
        )
    }

    internal fun isGkiKernel(kernel: String): Boolean =
        kernel.contains("android1", ignoreCase = true) ||
            kernel.contains("gki", ignoreCase = true) ||
            kernel.startsWith("5.10") || kernel.startsWith("5.15") ||
            kernel.startsWith("6.1") || kernel.startsWith("6.6") ||
            kernel.startsWith("6.12")

    internal fun parseKernelBranch(full: String): String {
        val regex = Regex("^(\\d+\\.\\d+)")
        return regex.find(full)?.groupValues?.getOrNull(1) ?: full.take(12)
    }

    internal fun normalizeArch(raw: String): String = when {
        raw.contains("aarch64", true) || raw.contains("arm64", true) -> "arm64-v8a"
        raw.contains("armv7", true) || raw.contains("arm", true) -> "armeabi-v7a"
        raw.contains("x86_64", true) -> "x86_64"
        raw.isBlank() -> android.os.Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
        else -> raw
    }
}
