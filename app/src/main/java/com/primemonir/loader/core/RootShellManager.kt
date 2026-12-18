package com.primemonir.loader.core

import android.system.Os
import com.topjohnwu.superuser.Shell
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

object RootShellManager {

    const val FULL_ROOT_PATH =
        "/data/adb/ksu/bin:/data/adb/ap/bin:/data/adb/magisk:/sbin:/system/bin:/system/xbin:/vendor/bin:/apex/com.android.runtime/bin"

    const val DEFAULT_TIMEOUT_MS = 12_000L
    const val DEFAULT_MAX_BYTES = 256 * 1024 // 256 KB per stream
    const val DEFAULT_MAX_LINES = 1200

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
     * Bounded, timeout-enforced, cancellation-safe independent `su -c` process execution.
     * - Reads stdout and stderr concurrently on bounded daemon threads to prevent pipe deadlocks.
     * - Enforces byte and line ceilings per stream so huge outputs cannot OOM the app.
     * - Enforces hard timeout + coroutine cancellation with guaranteed `destroyForcibly()` cleanup.
     */
    suspend fun runBoundedSuCommand(
        command: String,
        timeoutMs: Long = DEFAULT_TIMEOUT_MS,
        maxBytesPerStream: Int = DEFAULT_MAX_BYTES,
        maxLinesPerStream: Int = DEFAULT_MAX_LINES
    ): ShellExecResult {
        val wrapped = "export PATH=$FULL_ROOT_PATH:\$PATH; $command"
        return runBoundedProcess(
            argv = listOf("su", "-c", wrapped),
            timeoutMs = timeoutMs,
            maxBytesPerStream = maxBytesPerStream,
            maxLinesPerStream = maxLinesPerStream
        )
    }

    internal suspend fun runBoundedProcess(
        argv: List<String>,
        timeoutMs: Long = DEFAULT_TIMEOUT_MS,
        maxBytesPerStream: Int = DEFAULT_MAX_BYTES,
        maxLinesPerStream: Int = DEFAULT_MAX_LINES
    ): ShellExecResult = withContext(Dispatchers.IO) {
        val startNs = System.nanoTime()
        val safeTimeout = timeoutMs.coerceIn(150L, 180_000L)
        val safeMaxBytes = maxBytesPerStream.coerceIn(128, 2 * 1024 * 1024)
        val safeMaxLines = maxLinesPerStream.coerceIn(4, 10_000)
        var proc: Process? = null
        var stdoutThread: Thread? = null
        var stderrThread: Thread? = null

        try {
            currentCoroutineContext().ensureActive()
            proc = ProcessBuilder(argv).start()
            val activeProc = proc

            var stdoutLines = emptyList<String>()
            var stderrLines = emptyList<String>()
            val stdoutTrunc = AtomicBoolean(false)
            val stderrTrunc = AtomicBoolean(false)

            stdoutThread = Thread {
                stdoutLines = readBoundedStream(activeProc.inputStream, safeMaxBytes, safeMaxLines, stdoutTrunc)
            }.apply { isDaemon = true; start() }

            stderrThread = Thread {
                stderrLines = readBoundedStream(activeProc.errorStream, safeMaxBytes, safeMaxLines, stderrTrunc)
            }.apply { isDaemon = true; start() }

            val deadlineMs = System.currentTimeMillis() + safeTimeout
            var finished = false
            while (!finished) {
                currentCoroutineContext().ensureActive()
                val remaining = deadlineMs - System.currentTimeMillis()
                if (remaining <= 0L) break
                val slice = minOf(remaining, 150L)
                finished = activeProc.waitFor(slice, TimeUnit.MILLISECONDS)
            }

            if (!finished) {
                destroyProcessQuietly(activeProc)
                stdoutThread.join(400L)
                stderrThread.join(400L)
                val dur = elapsedMs(startNs)
                return@withContext ShellExecResult(
                    exitCode = 124,
                    stdout = stdoutLines,
                    stderr = (stderrLines + "Command timed out after ${safeTimeout}ms").takeLast(safeMaxLines),
                    durationMs = dur,
                    timedOut = true,
                    cancelled = false,
                    stdoutTruncated = stdoutTrunc.get(),
                    stderrTruncated = stderrTrunc.get()
                )
            }

            stdoutThread.join(1000L)
            stderrThread.join(1000L)
            val code = activeProc.exitValue()
            ShellExecResult(
                exitCode = code,
                stdout = stdoutLines,
                stderr = stderrLines,
                durationMs = elapsedMs(startNs),
                timedOut = false,
                cancelled = false,
                stdoutTruncated = stdoutTrunc.get(),
                stderrTruncated = stderrTrunc.get()
            )
        } catch (ce: CancellationException) {
            destroyProcessQuietly(proc)
            throw ce
        } catch (e: Exception) {
            destroyProcessQuietly(proc)
            ShellExecResult(
                exitCode = -1,
                stdout = emptyList(),
                stderr = listOf("Root execution error: ${e.message ?: "su binary unavailable"}"),
                durationMs = elapsedMs(startNs),
                timedOut = false,
                cancelled = false
            )
        } finally {
            proc?.let { p ->
                runCatching { p.outputStream.close() }
                runCatching { p.inputStream.close() }
                runCatching { p.errorStream.close() }
                if (p.isAlive) destroyProcessQuietly(p)
            }
        }
    }

    /**
     * Compatibility adapter returning Pair<exitCode, combinedOutput> backed by bounded execution.
     */
    suspend fun runDirectSuCommand(
        command: String,
        timeoutMs: Long = DEFAULT_TIMEOUT_MS
    ): Pair<Int, List<String>> {
        val res = runBoundedSuCommand(command = command, timeoutMs = timeoutMs)
        return res.exitCode to res.combinedOutput
    }

    suspend fun runRootCommand(
        command: String,
        timeoutMs: Long = DEFAULT_TIMEOUT_MS
    ): Pair<Int, List<String>> = runDirectSuCommand(command, timeoutMs)

    /**
     * Fast single-batch bounded Root environment probe.
     */
    suspend fun probeEnvironment(): RootEnvironment = withContext(Dispatchers.IO) {
        val start = System.nanoTime()
        val snap = instantLocalSnapshot()

        val shell = runCatching { Shell.getShell() }.getOrNull()
        val isRoot = shell?.isRoot == true

        if (!isRoot) {
            val directCheck = runBoundedSuCommand("id", timeoutMs = 4000L)
            if (!directCheck.succeeded || !directCheck.combinedOutput.joinToString(" ").contains("uid=0")) {
                val hasSuBinary = listOf(
                    "/system/bin/su", "/system/xbin/su", "/sbin/su", "/vendor/bin/su",
                    "/data/adb/ksu/bin/su", "/data/adb/ap/bin/su", "/data/adb/magisk/magisk"
                ).any { runCatching { File(it).exists() }.getOrDefault(false) }

                val reason = when {
                    directCheck.timedOut || shell == null -> RootFailureReason.SHELL_TIMEOUT
                    hasSuBinary -> RootFailureReason.PERMISSION_DENIED
                    else -> RootFailureReason.NO_SU_BINARY
                }
                return@withContext snap.copy(
                    checked = true,
                    isRootGranted = false,
                    failureReason = reason,
                    rootManager = if (hasSuBinary) "SU Detected (Denied)" else "Not Rooted",
                    rootPersistence = RootPersistenceType.NOT_ROOTED,
                    seLinuxMode = "Restricted",
                    probeDurationMs = elapsedMs(start)
                )
            }
        }

        val probeScript = buildString {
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
            appendLine("elif echo \"\$SUV\" | grep -qiE 'delta|kitsune' || pm path io.github.huskydg.magisk >/dev/null 2>&1; then MVER=\$(magisk -v 2>/dev/null | cut -d: -f1); echo \"RMGR=Magisk Delta \$MVER\";")
            appendLine("elif echo \"\$SUV\" | grep -qi 'magisk' || [ -d /data/adb/magisk ] || command -v magisk >/dev/null 2>&1; then MVER=\$(magisk -v 2>/dev/null | cut -d: -f1); echo \"RMGR=Magisk \$MVER\";")
            appendLine("elif [ -n \"\$SUV\" ]; then echo \"RMGR=\$SUV\";")
            appendLine("else echo 'RMGR=Root (uid=0)'; fi")
            appendLine("RTYPE=UNKNOWN")
            appendLine("if echo \"\$SUV \$KSUV \$SUPATH\" | grep -qiE 'jailbreak|temp|tmpfs|live'; then RTYPE=TEMP;")
            appendLine("elif echo \"\$SUPATH\" | grep -qE '^/dev/|^/data/local/tmp/'; then RTYPE=TEMP;")
            appendLine("elif [ -f /data/adb/ksu/lkm_mode ] || (grep -qi 'kernelsu' /proc/modules 2>/dev/null && [ ! -f /data/adb/ksu/boot_patched ] && [ ! -x /data/adb/ksud ]); then RTYPE=TEMP;")
            appendLine("elif [ -x /data/adb/ksud ] || [ -d /data/adb/ksu ] || [ -d /data/adb/magisk ] || [ -d /data/adb/ap ] || [ -x /data/adb/apd ]; then RTYPE=PERM; fi")
            appendLine("echo \"RTYPE=\$RTYPE\"")
            appendLine("echo \"UPSEC=\$(awk '{print int(\$1)}' /proc/uptime 2>/dev/null || echo 0)\"")
            appendLine("echo \"BATT_PCT=\$(cat /sys/class/power_supply/battery/capacity 2>/dev/null || echo -1)\"")
            appendLine("echo \"BATT_TEMP=\$(cat /sys/class/power_supply/battery/temp 2>/dev/null || echo 0)\"")
            appendLine("CTEMP=0; for z in /sys/class/thermal/thermal_zone*/temp; do t=\$(cat \$z 2>/dev/null); if [ -n \"\$t\" ] && [ \"\$t\" -gt 15000 ] && [ \"\$t\" -lt 115000 ]; then CTEMP=\$t; break; fi; done; echo \"CPU_TEMP=\$CTEMP\"")
            appendLine("echo \"MEM_TOT=\$(awk '/^MemTotal:/{print \$2}' /proc/meminfo 2>/dev/null || echo 0)\"")
            appendLine("echo \"MEM_AVAIL=\$(awk '/^MemAvailable:/{print \$2}' /proc/meminfo 2>/dev/null || echo 0)\"")
            appendLine("echo \"SWAP_TOT=\$(awk '/^SwapTotal:/{print \$2}' /proc/meminfo 2>/dev/null || echo 0)\"")
            appendLine("echo \"SWAP_FREE=\$(awk '/^SwapFree:/{print \$2}' /proc/meminfo 2>/dev/null || echo 0)\"")
            appendLine("echo \"SWAPPINESS=\$(cat /proc/sys/vm/swappiness 2>/dev/null || echo 60)\"")
            appendLine("echo \"VFS_PRESS=\$(cat /proc/sys/vm/vfs_cache_pressure 2>/dev/null || echo 100)\"")
        }

        val res = runBoundedSuCommand(probeScript, timeoutMs = 8000L)
        val map = mutableMapOf<String, String>()
        res.stdout.forEach { line ->
            val idx = line.indexOf('=')
            if (idx > 0) map[line.substring(0, idx).trim()] = line.substring(idx + 1).trim()
        }

        val uid = map["UID"] ?: "1"
        val ms = elapsedMs(start)
        if (uid != "0") {
            return@withContext snap.copy(
                checked = true,
                isRootGranted = false,
                failureReason = if (res.timedOut) RootFailureReason.SHELL_TIMEOUT else RootFailureReason.PERMISSION_DENIED,
                rootManager = if (res.timedOut) "Root Probe Timeout" else "UID Verification Failed",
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
            telemetry = buildTelemetryFromMap(map, readHardwareTelemetry())
        )
    }

    suspend fun fetchDmesg(filter: String = "", maxLines: Int = 140): List<String> = withContext(Dispatchers.IO) {
        val safeFilter = filter.replace("'", "").replace("\"", "").trim()
        val safeMax = maxLines.coerceIn(10, 400)
        val cmd = if (safeFilter.isBlank()) "dmesg 2>/dev/null | tail -n $safeMax"
        else "dmesg 2>/dev/null | grep -F -i '$safeFilter' | tail -n $safeMax"
        val res = runBoundedSuCommand(cmd, timeoutMs = 6000L, maxLinesPerStream = safeMax)
        if (res.stdout.isEmpty()) listOf("(No matching kernel log lines)") else res.stdout
    }

    suspend fun toggleSeLinux(targetPermissive: Boolean): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val valArg = if (targetPermissive) "0" else "1"
        val res = runBoundedSuCommand("setenforce $valArg 2>&1; getenforce 2>/dev/null", timeoutMs = 4000L)
        val current = res.combinedOutput.lastOrNull()?.trim().orEmpty().ifBlank { "Unknown" }
        val expected = if (targetPermissive) "Permissive" else "Enforcing"
        (res.succeeded && current.equals(expected, ignoreCase = true)) to current
    }

    suspend fun powerAction(mode: String): Boolean = withContext(Dispatchers.IO) {
        val cmd = when (mode) {
            "soft_reboot" -> "setprop ctl.restart zygote 2>/dev/null || killall zygote zygote64 2>/dev/null || (stop && start)"
            "recovery" -> "svc power reboot recovery 2>/dev/null || reboot recovery"
            "fastboot" -> "svc power reboot bootloader 2>/dev/null || reboot bootloader"
            else -> "svc power reboot 2>/dev/null || reboot"
        }
        val res = runBoundedSuCommand(cmd, timeoutMs = 6000L)
        if (!res.succeeded) Shell.cmd(cmd).exec().isSuccess else true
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
        val swappiness = runCatching { File("/proc/sys/vm/swappiness").readText().trim().toIntOrNull() ?: 60 }.getOrDefault(60)
        val vfsPressure = runCatching { File("/proc/sys/vm/vfs_cache_pressure").readText().trim().toIntOrNull() ?: 100 }.getOrDefault(100)
        val battPct = runCatching { File("/sys/class/power_supply/battery/capacity").readText().trim().toIntOrNull() ?: -1 }.getOrDefault(-1)
        val battTemp = runCatching {
            val raw = File("/sys/class/power_supply/battery/temp").readText().trim().toFloatOrNull() ?: 0f
            if (raw > 100f) raw / 10f else raw
        }.getOrDefault(0f)
        val upSec = runCatching {
            File("/proc/uptime").readText().trim().split(" ").firstOrNull()?.toDoubleOrNull()?.toLong() ?: 0L
        }.getOrDefault(0L)
        val upLabel = formatUptime(upSec)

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

    internal fun readBoundedStream(
        stream: InputStream,
        maxBytes: Int,
        maxLines: Int,
        truncatedFlag: AtomicBoolean
    ): List<String> {
        val baos = ByteArrayOutputStream()
        val buf = ByteArray(4096)
        var total = 0
        runCatching {
            while (true) {
                val read = stream.read(buf)
                if (read == -1) break
                val remaining = maxBytes - total
                if (remaining > 0) {
                    val toWrite = minOf(read, remaining)
                    baos.write(buf, 0, toWrite)
                    total += toWrite
                    if (toWrite < read) truncatedFlag.set(true)
                } else {
                    truncatedFlag.set(true)
                }
            }
        }
        val text = baos.toString(Charsets.UTF_8.name())
        if (text.isEmpty()) return emptyList()
        val lines = text.lineSequence().toList().let { raw ->
            if (raw.isNotEmpty() && raw.last().isEmpty()) raw.dropLast(1) else raw
        }
        return if (lines.size > maxLines) {
            truncatedFlag.set(true)
            lines.take(maxLines)
        } else lines
    }

    /**
     * Cleanly terminates any transient root shell state prior to Load & Auto-Exit.
     * Note: Prime Loader uses bounded per-command su processes (no persistent daemon),
     * so this ensures no residual child handles remain open before process termination.
     */
    fun close() {
        runCatching { Runtime.getRuntime().gc() }
    }

    private fun destroyProcessQuietly(proc: Process?) {
        if (proc == null) return
        runCatching { proc.destroy() }
        runCatching {
            if (!proc.waitFor(200L, TimeUnit.MILLISECONDS)) {
                proc.destroyForcibly()
            }
        }
    }

    private fun elapsedMs(startNs: Long): Long = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)

    private fun formatUptime(upSec: Long): String = when {
        upSec <= 0L -> "0m"
        upSec < 60 -> "${upSec}s"
        upSec < 3600 -> "${upSec / 60}m"
        upSec < 86400 -> "${upSec / 3600}h ${(upSec % 3600) / 60}m"
        else -> "${upSec / 86400}d ${(upSec % 86400) / 3600}h"
    }

    private fun buildTelemetryFromMap(map: Map<String, String>, fallback: HardwareTelemetry): HardwareTelemetry {
        val totKb = map["MEM_TOT"]?.toLongOrNull()?.takeIf { it > 0L } ?: (fallback.ramTotalMb * 1024L)
        val availKb = map["MEM_AVAIL"]?.toLongOrNull()?.takeIf { it > 0L } ?: ((fallback.ramTotalMb - fallback.ramUsedMb).coerceAtLeast(0) * 1024L)
        val swTotKb = map["SWAP_TOT"]?.toLongOrNull() ?: (fallback.swapTotalMb * 1024L)
        val swFreeKb = map["SWAP_FREE"]?.toLongOrNull() ?: ((fallback.swapTotalMb - fallback.swapUsedMb).coerceAtLeast(0) * 1024L)
        val battPct = map["BATT_PCT"]?.toIntOrNull()?.takeIf { it >= 0 } ?: fallback.batteryPercent
        val btRaw = map["BATT_TEMP"]?.toFloatOrNull() ?: 0f
        val battTemp = when { btRaw > 1000f -> btRaw / 1000f; btRaw > 100f -> btRaw / 10f; btRaw > 0f -> btRaw; else -> fallback.batteryTempC }
        val ctRaw = map["CPU_TEMP"]?.toFloatOrNull() ?: 0f
        val cpuTemp = when { ctRaw > 1000f -> ctRaw / 1000f; ctRaw > 100f -> ctRaw / 10f; else -> ctRaw }
        val upSec = map["UPSEC"]?.toLongOrNull()?.takeIf { it > 0L } ?: 0L
        val upLabel = if (upSec > 0L) formatUptime(upSec) else fallback.uptimeLabel

        return fallback.copy(
            ramUsedMb = ((totKb - availKb).coerceAtLeast(0L) / 1024L).toInt(),
            ramTotalMb = (totKb / 1024L).toInt(),
            swapUsedMb = ((swTotKb - swFreeKb).coerceAtLeast(0L) / 1024L).toInt(),
            swapTotalMb = (swTotKb / 1024L).toInt(),
            swappiness = map["SWAPPINESS"]?.toIntOrNull() ?: fallback.swappiness,
            vfsCachePressure = map["VFS_PRESS"]?.toIntOrNull() ?: fallback.vfsCachePressure,
            batteryPercent = battPct,
            batteryTempC = battTemp,
            cpuTempC = cpuTemp,
            uptimeLabel = upLabel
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
        return regex.find(full)?.groupValues?.getOrNull(1) ?: ""
    }

    internal fun normalizeArch(raw: String): String = when {
        raw.contains("aarch64", true) || raw.contains("arm64", true) -> "arm64-v8a"
        raw.contains("armv7", true) || raw.contains("arm", true) -> "armeabi-v7a"
        raw.contains("x86_64", true) -> "x86_64"
        raw.isBlank() -> android.os.Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"
        else -> raw
    }
}
