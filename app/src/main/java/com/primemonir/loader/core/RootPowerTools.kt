package com.primemonir.loader.core

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Audited Root Power Tools:
 *  - Saved Wi-Fi credential extraction REMOVED.
 *  - Process termination restricted to non-system user-owned app processes (UID >= 10000, PID > 100).
 *  - Third-party module installation enforces ModuleTrustManager inspection & validation before flashing.
 *  - System modifications snapshot original values via SafeChangeManager for verified restoration.
 */
object RootPowerTools {

    const val MIN_USER_APP_UID = 10_000
    const val MIN_KILLABLE_PID = 100

    private val protectedProcessNames = setOf(
        "init", "zygote", "zygote64", "system_server", "surfaceflinger",
        "servicemanager", "hwservicemanager", "vndservicemanager", "vold", "logd", "lmkd", "ueventd",
        "ksud", "magiskd", "apd", "adbd", "netd", "installd", "keystore2"
    )

    /**
     * Pure process termination safety policy (unit-testable).
     * Blocks all kernel threads, low PIDs, system/root/privileged UIDs (< 10000), and core daemons.
     */
    fun isProcessProtected(pid: Int, uid: Int, user: String, name: String): Boolean {
        if (pid <= MIN_KILLABLE_PID) return true
        if (uid < MIN_USER_APP_UID) return true
        val cleanUser = user.trim().lowercase()
        if (cleanUser in setOf("root", "system", "radio", "media", "graphics", "bluetooth", "shell", "nfc", "keystore", "wifi", "logd")) {
            return true
        }
        val cleanName = name.trim().lowercase()
        if (cleanName in protectedProcessNames || cleanName.startsWith("[")) return true
        return false
    }

    // ==================== CPU & THERMAL GUARD (SAFE ROLLBACK) ====================

    suspend fun probeCpuState(): CpuState = withContext(Dispatchers.IO) {
        val res = UniversalRootAdapter.exec(
            "echo GOV=\$(cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor 2>/dev/null || echo Unknown); " +
                "echo AVAIL=\$(cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_available_governors 2>/dev/null || echo ''); " +
                "echo CUR=\$(cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq 2>/dev/null || echo 0); " +
                "echo MAX=\$(cat /sys/devices/system/cpu/cpu0/cpufreq/cpuinfo_max_freq 2>/dev/null || echo 0); " +
                "echo POL=\$(ls -d /sys/devices/system/cpu/cpufreq/policy* 2>/dev/null | wc -l); " +
                "TEMP=0; for z in /sys/class/thermal/thermal_zone*/temp; do t=\$(cat \$z 2>/dev/null); if [ -n \"\$t\" ] && [ \"\$t\" -gt 15000 ] && [ \"\$t\" -lt 115000 ]; then TEMP=\$t; break; fi; done; echo TEMP=\$TEMP",
            timeoutMs = 5000L
        )
        val map = mutableMapOf<String, String>()
        res.stdout.forEach { line ->
            val idx = line.indexOf('=')
            if (idx > 0) map[line.substring(0, idx).trim()] = line.substring(idx + 1).trim()
        }
        val gov = map["GOV"].orEmpty().ifBlank { "Unknown" }
        val avail = map["AVAIL"].orEmpty().split(Regex("\\s+")).filter { it.isNotBlank() }
        val curKhz = map["CUR"]?.toIntOrNull() ?: 0
        val maxKhz = map["MAX"]?.toIntOrNull() ?: 0
        val pol = (map["POL"]?.toIntOrNull() ?: 1).coerceAtLeast(1)
        val rawTemp = map["TEMP"]?.toFloatOrNull() ?: 0f
        val tempC = when { rawTemp > 1000f -> rawTemp / 1000f; rawTemp > 100f -> rawTemp / 10f; else -> rawTemp }

        CpuState(gov, avail, curKhz / 1000, maxKhz / 1000, pol, tempC)
    }

    private fun buildGovernorWriteCmd(gov: String): String = """
        COUNT=0
        for p in /sys/devices/system/cpu/cpufreq/policy*/scaling_governor /sys/devices/system/cpu/cpu*/cpufreq/scaling_governor; do
            if [ -w "${'$'}p" ] || [ -f "${'$'}p" ]; then
                echo "$gov" > "${'$'}p" 2>/dev/null && COUNT=${'$'}((COUNT+1))
            fi
        done
        [ ${'$'}COUNT -gt 0 ] && echo "APPLIED=${'$'}COUNT" || exit 1
    """.trimIndent()

    suspend fun applyCpuGovernor(governor: String, safeChange: SafeChangeManager? = null): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val safeGov = governor.replace(Regex("[^a-zA-Z0-9_-]"), "")
        if (safeGov.isBlank()) return@withContext false to "Invalid governor"

        if (safeChange != null) {
            val (ok, rec) = safeChange.applyWithRollback(
                key = "cpu_governor",
                target = "CPU Scaling Governor",
                readCurrentCommand = "cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor 2>/dev/null",
                applyCommand = buildGovernorWriteCmd(safeGov),
                restoreCommandBuilder = { prev -> buildGovernorWriteCmd(prev.replace(Regex("[^a-zA-Z0-9_-]"), "")) },
                verifyCommand = "cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor 2>/dev/null",
                expectedValue = safeGov
            )
            return@withContext ok to if (ok) "Applied '$safeGov' (original '${rec.previousValue}' saved for rollback)."
            else "Governor '$safeGov' rejected or thermal-locked."
        }

        val res = UniversalRootAdapter.exec(buildGovernorWriteCmd(safeGov), timeoutMs = 6000L)
        if (res.succeeded) true to "Applied '$safeGov'."
        else false to "Governor '$safeGov' rejected or thermal-locked."
    }

    suspend fun applyPerformancePreset(preset: String, available: List<String>, safeChange: SafeChangeManager? = null): Pair<Boolean, String> {
        val target = when (preset) {
            "performance" -> available.firstOrNull { it == "performance" } ?: available.firstOrNull { it.contains("perf", true) } ?: "performance"
            "battery" -> available.firstOrNull { it == "powersave" } ?: available.firstOrNull { it == "conservative" } ?: "powersave"
            else -> available.firstOrNull { it == "sugov_ext" } ?: available.firstOrNull { it == "schedutil" } ?: available.firstOrNull { it == "walt" } ?: "schedutil"
        }
        return applyCpuGovernor(target, safeChange)
    }

    suspend fun enforceThermalGuard(thresholdC: Int, safeChange: SafeChangeManager? = null): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val cpu = probeCpuState()
        val temp = if (cpu.cpuTempC > 0f) cpu.cpuTempC else RootShellManager.readHardwareTelemetry().batteryTempC
        if (temp >= thresholdC) {
            val (ok, msg) = applyPerformancePreset("battery", cpu.availableGovernors, safeChange)
            ok to "Thermal Guard triggered (${temp.toInt()}°C >= ${thresholdC}°C): $msg"
        } else {
            true to "Thermal Guard healthy (${temp.toInt()}°C < ${thresholdC}°C threshold)."
        }
    }

    // ==================== MEMORY, ZRAM & VFS CACHE (SAFE ROLLBACK) ====================

    suspend fun dropKernelCaches(): Pair<Int, HardwareTelemetry> = withContext(Dispatchers.IO) {
        val before = RootShellManager.readHardwareTelemetry()
        UniversalRootAdapter.exec("sync && echo 3 > /proc/sys/vm/drop_caches && echo 1 > /proc/sys/vm/compact_memory 2>/dev/null || true", timeoutMs = 8000L)
        val after = RootShellManager.readHardwareTelemetry()
        (before.ramUsedMb - after.ramUsedMb).coerceAtLeast(0) to after
    }

    suspend fun setVmSwappiness(value: Int, safeChange: SafeChangeManager? = null): Pair<Boolean, Int> = withContext(Dispatchers.IO) {
        val clamped = value.coerceIn(0, 100)
        if (safeChange != null) {
            val (ok, _) = safeChange.applyWithRollback(
                key = "vm_swappiness",
                target = "vm.swappiness",
                readCurrentCommand = "cat /proc/sys/vm/swappiness 2>/dev/null",
                applyCommand = "echo $clamped > /proc/sys/vm/swappiness",
                restoreCommandBuilder = { prev -> "echo ${prev.filter(Char::isDigit).ifBlank { "60" }} > /proc/sys/vm/swappiness" },
                verifyCommand = "cat /proc/sys/vm/swappiness 2>/dev/null",
                expectedValue = clamped.toString()
            )
            val cur = UniversalRootAdapter.exec("cat /proc/sys/vm/swappiness 2>/dev/null", timeoutMs = 3000L)
                .stdout.firstOrNull()?.trim()?.toIntOrNull() ?: clamped
            return@withContext ok to cur
        }
        val res = UniversalRootAdapter.exec("echo $clamped > /proc/sys/vm/swappiness && cat /proc/sys/vm/swappiness", timeoutMs = 4000L)
        val current = res.stdout.lastOrNull()?.trim()?.toIntOrNull() ?: clamped
        res.succeeded to current
    }

    suspend fun tuneMemoryOptimizer(enable: Boolean, safeChange: SafeChangeManager? = null): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        if (!enable && safeChange != null) {
            val (ok, msg) = safeChange.rollbackByKey("vm_memory_opt")
            if (ok) return@withContext true to msg
        }
        val sw = if (enable) 30 else 60
        val vfs = if (enable) 60 else 100
        if (enable && safeChange != null) {
            val (ok, rec) = safeChange.applyWithRollback(
                key = "vm_memory_opt",
                target = "VM Swappiness & Cache Pressure",
                readCurrentCommand = "SW=\$(cat /proc/sys/vm/swappiness 2>/dev/null); VFS=\$(cat /proc/sys/vm/vfs_cache_pressure 2>/dev/null); [ -n \"\$SW\" ] && [ -n \"\$VFS\" ] && echo \"\$SW:\$VFS\" || exit 1",
                applyCommand = "echo $sw > /proc/sys/vm/swappiness && echo $vfs > /proc/sys/vm/vfs_cache_pressure && sync && echo 3 > /proc/sys/vm/drop_caches 2>/dev/null || true",
                restoreCommandBuilder = { prev ->
                    val parts = prev.split(":")
                    val pSw = parts.getOrNull(0)?.filter(Char::isDigit)?.ifBlank { "60" } ?: "60"
                    val pVfs = parts.getOrNull(1)?.filter(Char::isDigit)?.ifBlank { "100" } ?: "100"
                    "echo $pSw > /proc/sys/vm/swappiness && echo $pVfs > /proc/sys/vm/vfs_cache_pressure"
                },
                verifyCommand = "echo \"\$(cat /proc/sys/vm/swappiness 2>/dev/null):\$(cat /proc/sys/vm/vfs_cache_pressure 2>/dev/null)\"",
                expectedValue = "$sw:$vfs"
            )
            return@withContext ok to if (ok) "VM Optimizer active (prior ${rec.previousValue} saved for rollback)." else "Kernel rejected VM sysctl write."
        }
        val res = UniversalRootAdapter.exec("echo $sw > /proc/sys/vm/swappiness 2>/dev/null; echo $vfs > /proc/sys/vm/vfs_cache_pressure 2>/dev/null", timeoutMs = 5000L)
        res.succeeded to if (enable) "VM Memory Optimizer active (sw=$sw, vfs=$vfs)." else "Restored VM defaults (sw=60, vfs=100)."
    }

    // ==================== I/O SCHEDULER & READ-AHEAD (SAFE ROLLBACK) ====================

    suspend fun probeIoState(): IoTunerState = withContext(Dispatchers.IO) {
        val cmd = """
            DEV=""
            for d in sda mmcblk0 nvme0n1; do
              if [ -d "/sys/block/${'$'}d/queue" ]; then DEV="${'$'}d"; break; fi
            done
            [ -z "${'$'}DEV" ] && DEV="sda"
            echo "DEV=${'$'}DEV"
            echo "SCHED=${'$'}(cat /sys/block/${'$'}DEV/queue/scheduler 2>/dev/null)"
            echo "RA=${'$'}(cat /sys/block/${'$'}DEV/queue/read_ahead_kb 2>/dev/null || echo 128)"
        """.trimIndent()
        val res = UniversalRootAdapter.exec(cmd, timeoutMs = 5000L)
        val map = mutableMapOf<String, String>()
        res.stdout.forEach { l -> val i = l.indexOf('='); if (i > 0) map[l.substring(0, i)] = l.substring(i + 1).trim() }
        val rawSched = map["SCHED"].orEmpty()
        val current = Regex("\\[([^\\]]+)]").find(rawSched)?.groupValues?.getOrNull(1) ?: rawSched.ifBlank { "Unknown" }
        val avail = rawSched.replace("[", "").replace("]", "").split(Regex("\\s+")).filter { it.isNotBlank() }
        val ra = map["RA"]?.toIntOrNull() ?: 128
        IoTunerState(map["DEV"].orEmpty().ifBlank { "sda" }, current, avail, ra)
    }

    private fun buildReadAheadCmd(kb: Int): String = """
        CNT=0
        for q in /sys/block/sd*/queue /sys/block/mmcblk*/queue /sys/block/nvme*/queue; do
          [ -d "${'$'}q" ] || continue
          echo "$kb" > "${'$'}q/read_ahead_kb" 2>/dev/null && CNT=${'$'}((CNT+1))
        done
        [ ${'$'}CNT -gt 0 ] && echo "IO_CNT=${'$'}CNT" || exit 1
    """.trimIndent()

    suspend fun applyIoBoost(enable: Boolean, readAheadKb: Int = 512, safeChange: SafeChangeManager? = null): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        if (!enable && safeChange != null) {
            val (ok, msg) = safeChange.rollbackByKey("io_read_ahead")
            if (ok) return@withContext true to msg
        }
        val targetRa = if (enable) readAheadKb.coerceIn(128, 2048) else 128
        if (enable && safeChange != null) {
            val io = probeIoState()
            val (ok, rec) = safeChange.applyWithRollback(
                key = "io_read_ahead",
                target = "Block Queue read_ahead_kb",
                readCurrentCommand = "cat /sys/block/${io.blockDevice}/queue/read_ahead_kb 2>/dev/null",
                applyCommand = buildReadAheadCmd(targetRa),
                restoreCommandBuilder = { prev -> buildReadAheadCmd(prev.filter(Char::isDigit).toIntOrNull() ?: 128) },
                verifyCommand = "cat /sys/block/${io.blockDevice}/queue/read_ahead_kb 2>/dev/null",
                expectedValue = targetRa.toString()
            )
            return@withContext ok to if (ok) "I/O read_ahead set to ${targetRa} KB (prior ${rec.previousValue} KB saved for rollback)." else "Block queue read-only on this kernel."
        }
        val res = UniversalRootAdapter.exec(buildReadAheadCmd(targetRa), timeoutMs = 5000L)
        res.succeeded to if (res.succeeded) "I/O read_ahead set to ${targetRa} KB." else "Block queue read-only on this kernel."
    }

    // ==================== AGGRESSIVE DOZE (SAFE ROLLBACK) ====================

    suspend fun setAggressiveDoze(enable: Boolean, safeChange: SafeChangeManager? = null): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        if (!enable && safeChange != null) {
            val (ok, msg) = safeChange.rollbackByKey("aggressive_doze")
            if (ok) return@withContext true to msg
        }
        if (enable && safeChange != null) {
            val (ok, rec) = safeChange.applyWithRollback(
                key = "aggressive_doze",
                target = "Device Idle (Deep Doze)",
                readCurrentCommand = "dumpsys deviceidle get deep 2>/dev/null | head -n1",
                applyCommand = "dumpsys deviceidle enable all 2>/dev/null; dumpsys deviceidle force-idle deep 2>&1",
                restoreCommandBuilder = { "dumpsys deviceidle unforce 2>&1" },
                verifyCommand = "dumpsys deviceidle get deep 2>/dev/null | head -n1",
                expectedValue = "IDLE",
                valueMatcher = { actual, expected -> actual.contains(expected, ignoreCase = true) }
            )
            return@withContext ok to if (ok) "Aggressive Deep Doze verified (prior '${rec.previousValue}' saved)." else rec.detail
        }
        val cmd = if (enable) "dumpsys deviceidle enable all 2>/dev/null; dumpsys deviceidle force-idle deep 2>&1" else "dumpsys deviceidle unforce 2>&1"
        val res = UniversalRootAdapter.exec(cmd, timeoutMs = 6000L)
        res.succeeded to if (enable) "Aggressive Deep Doze engaged." else "Device Idle returned to normal."
    }

    // ==================== TCP CONGESTION & DNS FLUSH (NO WI-FI CREDENTIALS!) ====================

    suspend fun probeNetworkTuner(): NetworkTunerState = withContext(Dispatchers.IO) {
        val res = UniversalRootAdapter.exec(
            "echo CUR=\$(cat /proc/sys/net/ipv4/tcp_congestion_control 2>/dev/null || echo cubic); " +
                "echo AVAIL=\$(cat /proc/sys/net/ipv4/tcp_available_congestion_control 2>/dev/null || echo cubic); " +
                "echo IP=\$(ip -4 addr show wlan0 2>/dev/null | grep inet | awk '{print \$2}' | head -n1); " +
                "echo DNS=\$(getprop net.dns1 2>/dev/null)",
            timeoutMs = 5000L
        )
        val map = mutableMapOf<String, String>()
        res.stdout.forEach { l -> val i = l.indexOf('='); if (i > 0) map[l.substring(0, i)] = l.substring(i + 1).trim() }
        NetworkTunerState(
            currentCongestion = map["CUR"].orEmpty().ifBlank { "cubic" },
            availableCongestions = map["AVAIL"].orEmpty().split(Regex("\\s+")).filter { it.isNotBlank() },
            wlanIp = map["IP"].orEmpty(),
            dnsSummary = map["DNS"].orEmpty()
        )
    }

    suspend fun applyTcpCongestion(algo: String, safeChange: SafeChangeManager? = null): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val safe = algo.replace(Regex("[^a-zA-Z0-9_-]"), "")
        if (safe.isBlank()) return@withContext false to "Invalid TCP algorithm"
        if (safeChange != null) {
            val (ok, rec) = safeChange.applyWithRollback(
                key = "tcp_congestion",
                target = "TCP Congestion Control",
                readCurrentCommand = "cat /proc/sys/net/ipv4/tcp_congestion_control 2>/dev/null",
                applyCommand = "echo '$safe' > /proc/sys/net/ipv4/tcp_congestion_control",
                restoreCommandBuilder = { prev -> "echo '${prev.replace(Regex("[^a-zA-Z0-9_-]"), "")}' > /proc/sys/net/ipv4/tcp_congestion_control" },
                verifyCommand = "cat /proc/sys/net/ipv4/tcp_congestion_control 2>/dev/null",
                expectedValue = safe
            )
            return@withContext ok to if (ok) "TCP congestion set to '$safe' (prior '${rec.previousValue}' saved for rollback)." else "Kernel rejected '$safe'."
        }
        val res = UniversalRootAdapter.exec("echo '$safe' > /proc/sys/net/ipv4/tcp_congestion_control 2>&1 && cat /proc/sys/net/ipv4/tcp_congestion_control", timeoutMs = 4000L)
        val active = res.stdout.lastOrNull()?.trim().orEmpty()
        (res.succeeded && active == safe) to if (active == safe) "TCP congestion set to '$safe'." else "Kernel rejected '$safe' (active: $active)."
    }

    suspend fun flushRootNetworkStack(): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val res = UniversalRootAdapter.exec(
            "ndc resolver flushdefaultif 2>/dev/null || true; ip -s -s neigh flush all 2>/dev/null || true; echo IP=\$(ip -4 addr show wlan0 2>/dev/null | grep inet | awk '{print \$2}' | head -n1)",
            timeoutMs = 5000L
        )
        val ip = res.stdout.firstOrNull { it.startsWith("IP=") }?.removePrefix("IP=").orEmpty()
        res.succeeded to if (ip.isNotBlank()) "DNS & ARP cache flushed (WLAN: $ip)." else "DNS & ARP cache flushed."
    }

    // ==================== KERNEL OOPS / PANIC & SELINUX AVC MONITOR ====================

    suspend fun scanKernelHealth(): KernelHealthScan = withContext(Dispatchers.IO) {
        val cmd = buildString {
            appendLine("echo '---OOPS_START---'")
            appendLine("dmesg 2>/dev/null | grep -iE 'kernel panic|oops:|call trace:|bug: unable|soft lockup' | tail -n 10")
            appendLine("echo '---OOPS_END---'")
            appendLine("echo '---AVC_START---'")
            appendLine("dmesg 2>/dev/null | grep -F 'avc: denied' | tail -n 12")
            appendLine("echo '---AVC_END---'")
        }
        val res = UniversalRootAdapter.exec(cmd, timeoutMs = 6000L)
        val oops = mutableListOf<String>()
        val avc = mutableListOf<String>()
        var mode = ""
        res.stdout.forEach { raw ->
            val l = raw.trim()
            when (l) {
                "---OOPS_START---" -> mode = "OOPS"
                "---AVC_START---" -> mode = "AVC"
                "---OOPS_END---", "---AVC_END---" -> mode = ""
                else -> if (l.isNotBlank()) {
                    if (mode == "OOPS") oops.add(l) else if (mode == "AVC") avc.add(l)
                }
            }
        }
        KernelHealthScan(oopsCount = oops.size, avcDenialCount = avc.size, oopsLines = oops, avcLines = avc)
    }

    // ==================== PROCESS MONITOR & RESTRICTED USER-APP PROCESS TERMINATOR ====================

    suspend fun fetchTopProcesses(): List<ProcessEntry> = withContext(Dispatchers.IO) {
        val res = UniversalRootAdapter.exec(
            "ps -A -o PID,UID,USER,%CPU,RSS,NAME --sort=-rss 2>/dev/null | head -n 22",
            timeoutMs = 5000L
        )
        res.stdout.drop(1).mapNotNull { line ->
            val cols = line.trim().split(Regex("\\s+"), limit = 6)
            if (cols.size < 6) return@mapNotNull null
            val pid = cols[0].toIntOrNull() ?: return@mapNotNull null
            val uid = cols[1].toIntOrNull() ?: 0
            val user = cols[2]
            val rssKb = cols[4].toLongOrNull() ?: 0L
            val procName = cols[5]
            val isProt = isProcessProtected(pid, uid, user, procName)
            ProcessEntry(pid = pid, uid = uid, user = user, cpuPct = "${cols[3]}%", memMb = "${rssKb / 1024} MB", name = procName, isProtected = isProt)
        }.take(16)
    }

    /**
     * Restricted Process Termination:
     * Only terminates user-owned app processes (UID >= 10000, PID > 100, non-system).
     * Re-verifies live UID from /proc/<pid>/status before sending graceful SIGTERM.
     */
    suspend fun terminateUserAppProcess(pid: Int, uid: Int, user: String, name: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        if (isProcessProtected(pid, uid, user, name)) {
            return@withContext false to "Blocked: '$name' (PID $pid, UID $uid) is protected by system process policy."
        }
        val cmd = """
            LIVE_UID=${'$'}(awk '/^Uid:/{print ${'$'}2; exit}' "/proc/$pid/status" 2>/dev/null)
            if [ -z "${'$'}LIVE_UID" ] || [ "${'$'}LIVE_UID" -lt $MIN_USER_APP_UID ]; then
              echo "BLOCKED_SYSTEM_UID=${'$'}{LIVE_UID:-none}"
              exit 1
            fi
            kill -15 $pid 2>&1
        """.trimIndent()
        val res = UniversalRootAdapter.exec(cmd, timeoutMs = 4000L)
        if (res.succeeded) true to "Sent graceful SIGTERM to user app '$name' (PID $pid, UID $uid)."
        else false to "Termination refused or exited: ${res.combinedOutput.joinToString(" ")}"
    }

    // ==================== LATENCY BENCHMARK & ROOT MODULES ====================

    suspend fun runLatencyBenchmark(engine: KernelEngine, env: RootEnvironment): LatencyBenchmarkResult = withContext(Dispatchers.IO) {
        val t0 = System.nanoTime()
        UniversalRootAdapter.exec("id -u", timeoutMs = 4000L)
        val t1 = System.nanoTime()
        UniversalRootAdapter.exec("dmesg 2>/dev/null | grep -F '[paradise]' | tail -n 2", timeoutMs = 4000L)
        val t2 = System.nanoTime()
        engine.runKernelCheck(env, "paradise", deepScan = false)
        val t3 = System.nanoTime()

        val suMs = ((t1 - t0) / 1_000_000L).coerceAtLeast(1L)
        val dmMs = ((t2 - t1) / 1_000_000L).coerceAtLeast(1L)
        val pfMs = ((t3 - t2) / 1_000_000L).coerceAtLeast(1L)
        LatencyBenchmarkResult(suMs, dmMs, pfMs, suMs + dmMs + pfMs)
    }

    suspend fun loadInstalledRootModules(): List<RootModuleEntry> = withContext(Dispatchers.IO) {
        val cmd = """
            if [ ! -d /data/adb/modules ]; then exit 0; fi
            for d in /data/adb/modules/*; do
                [ -d "${'$'}d" ] || continue
                ID=${'$'}(basename "${'$'}d")
                [ -f "${'$'}d/module.prop" ] || continue
                NAME=${'$'}(grep '^name=' "${'$'}d/module.prop" | head -n1 | cut -d= -f2-)
                VER=${'$'}(grep '^version=' "${'$'}d/module.prop" | head -n1 | cut -d= -f2-)
                AUTH=${'$'}(grep '^author=' "${'$'}d/module.prop" | head -n1 | cut -d= -f2-)
                DESC=${'$'}(grep '^description=' "${'$'}d/module.prop" | head -n1 | cut -d= -f2-)
                DIS=0; [ -f "${'$'}d/disable" ] && DIS=1
                echo "MOD|${'$'}ID|${'$'}NAME|${'$'}VER|${'$'}AUTH|${'$'}DIS|${'$'}DESC"
            done
        """.trimIndent()
        val res = UniversalRootAdapter.exec(cmd, timeoutMs = 6000L)
        res.stdout.mapNotNull { line ->
            if (!line.startsWith("MOD|")) return@mapNotNull null
            val parts = line.split("|", limit = 7)
            if (parts.size < 7) return@mapNotNull null
            RootModuleEntry(
                id = parts[1].trim(),
                name = parts[2].trim().ifBlank { parts[1].trim() },
                version = parts[3].trim().ifBlank { "1.0" },
                author = parts[4].trim().ifBlank { "Unknown" },
                enabled = parts[5].trim() != "1",
                description = parts[6].trim()
            )
        }.sortedBy { it.name.lowercase() }
    }

    suspend fun setRootModuleEnabled(moduleId: String, enable: Boolean): Boolean = withContext(Dispatchers.IO) {
        val safeId = moduleId.replace(Regex("[^a-zA-Z0-9._-]"), "")
        if (safeId.isBlank()) return@withContext false
        val path = "/data/adb/modules/$safeId/disable"
        UniversalRootAdapter.exec(if (enable) "rm -f '$path'" else "touch '$path'", timeoutMs = 4000L).succeeded
    }

    // ==================== TRUST-VALIDATED MODULE ZIP STAGING & INSTALLATION ====================

    suspend fun stageAndInspectModuleZip(
        context: Context,
        uri: Uri,
        displayName: String,
        allowReviewOnlyWorkflow: Boolean = false
    ): Pair<File?, ModuleTrustReport> = withContext(Dispatchers.IO) {
        val ext = if (displayName.endsWith(".plmod", ignoreCase = true)) ".plmod" else ".zip"
        val staged = File(context.cacheDir, "prime_mod_staged$ext")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                staged.outputStream().use { out -> input.copyTo(out) }
            } ?: return@withContext null to ModuleTrustManager.inspectModulePackage(File("/nonexistent"), displayName, allowReviewOnlyWorkflow)
            val report = ModuleTrustManager.inspectModulePackage(staged, displayName, allowReviewOnlyWorkflow)
            if (!report.isAllowedToInstall) {
                staged.delete()
                null to report
            } else {
                staged to report
            }
        } catch (e: Exception) {
            staged.delete()
            null to ModuleTrustManager.inspectModulePackage(File("/nonexistent"), displayName, allowReviewOnlyWorkflow)
        }
    }

    suspend fun installValidatedModuleZip(
        stagedFile: File,
        expectedSha256: String,
        displayName: String,
        allowReviewOnlyWorkflow: Boolean = false
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        if (!stagedFile.exists()) return@withContext false to "Staged module package no longer exists."
        val recheck = ModuleTrustManager.inspectModulePackage(stagedFile, displayName, allowReviewOnlyWorkflow)
        if (!recheck.isAllowedToInstall || !recheck.sha256.equals(expectedSha256, ignoreCase = true)) {
            stagedFile.delete()
            return@withContext false to "Module trust re-verification failed — installation aborted."
        }

        val tmpZip = "/data/local/tmp/prime_mod_install.zip"
        val extractedInner: File? = if (recheck.packageFormat == "PLMOD") {
            File(stagedFile.parentFile, "prime_plmod_inner.zip").also { dest ->
                if (!ModuleTrustManager.extractPlmodPayload(stagedFile, dest, recheck.innerPayloadSha256)) {
                    stagedFile.delete()
                    dest.delete()
                    return@withContext false to "Failed to extract verified payload.zip from .plmod container."
                }
            }
        } else null

        val sourceToFlash = extractedInner ?: stagedFile
        try {
            val resolved = UniversalRootAdapter.resolveModuleInstallerCommand(tmpZip)
                ?: return@withContext false to "No supported root module CLI (ksud / apd / magisk) found."
            val (_, installCall) = resolved
            val cmd = "cat '${sourceToFlash.absolutePath}' > '$tmpZip' && chmod 644 '$tmpZip' && ($installCall 2>&1); RC=\$?; rm -f '$tmpZip'; exit \$RC"
            val res = UniversalRootAdapter.exec(cmd, timeoutMs = 45_000L)
            val tail = res.combinedOutput.takeLast(4).joinToString(" | ").ifBlank { "Exit ${res.exitCode}" }
            if (res.succeeded) true to "Installed module '${recheck.moduleName}' (${recheck.moduleId}, ${recheck.trustLevel.name}) — reboot to activate: $tail"
            else false to "Module install failed: $tail"
        } finally {
            stagedFile.delete()
            extractedInner?.delete()
        }
    }

    // ==================== FULL STOCK PARTITION READ-ONLY BACKUP ====================

    suspend fun backupStockPartition(partitionName: String, exactBlockPath: String = ""): PartitionBackupResult = withContext(Dispatchers.IO) {
        val safeName = partitionName.replace(Regex("[^a-zA-Z0-9_-]"), "")
        if (safeName.isBlank()) return@withContext PartitionBackupResult(false, partitionName, "", "", "", "Invalid partition name.")
        val safePath = exactBlockPath.replace(Regex("[^a-zA-Z0-9_./-]"), "")
        val outPath = "/sdcard/Download/PrimeBackup_${safeName}.img"

        val script = """
            SRC="$safePath"
            if [ -z "${'$'}SRC" ] || [ ! -e "${'$'}SRC" ]; then
                SLOT=${'$'}(getprop ro.boot.slot_suffix 2>/dev/null)
                for p in "/dev/block/by-name/${safeName}${'$'}SLOT" "/dev/block/bootdevice/by-name/${safeName}${'$'}SLOT" "/dev/block/by-name/$safeName" "/dev/block/bootdevice/by-name/$safeName"; do
                    if [ -e "${'$'}p" ]; then SRC="${'$'}p"; break; fi
                done
            fi
            if [ -z "${'$'}SRC" ] || [ ! -e "${'$'}SRC" ]; then echo "ERR=Partition $safeName not found."; exit 2; fi
            mkdir -p /sdcard/Download
            dd if="${'$'}SRC" of="$outPath" bs=4096 2>/dev/null
            RC=${'$'}?
            if [ ${'$'}RC -ne 0 ] || [ ! -s "$outPath" ]; then echo "ERR=dd read failed (exit ${'$'}RC)."; exit 3; fi
            SIZE_MB=${'$'}(du -h "$outPath" | cut -f1)
            HASH=${'$'}(sha256sum "$outPath" 2>/dev/null | awk '{print ${'$'}1}')
            echo "OK_SIZE=${'$'}SIZE_MB"
            echo "OK_HASH=${'$'}HASH"
        """.trimIndent()

        val res = UniversalRootAdapter.exec(script, timeoutMs = 45_000L)
        val errLine = res.stdout.firstOrNull { it.startsWith("ERR=") }?.removePrefix("ERR=")
        val sizeMb = res.stdout.firstOrNull { it.startsWith("OK_SIZE=") }?.removePrefix("OK_SIZE=").orEmpty()
        val hash = res.stdout.firstOrNull { it.startsWith("OK_HASH=") }?.removePrefix("OK_HASH=").orEmpty()

        if (res.succeeded && errLine == null && sizeMb.isNotBlank()) {
            PartitionBackupResult(true, safeName, outPath, sizeMb, hash.take(24) + if (hash.length > 24) "…" else "", "Saved $safeName ($sizeMb) to Download.")
        } else {
            PartitionBackupResult(false, safeName, "", "", "", errLine ?: "Failed to read $safeName.")
        }
    }

    suspend fun backupBootPartition(partitionBase: String): PartitionBackupResult =
        backupStockPartition(if (partitionBase == "init_boot") "init_boot" else "boot")

    // ==================== APP FREEZER, GETPROP, ZRAM, CHARGING GUARD, LOGCAT, DPI & STORAGE ====================

    suspend fun listUserApps(context: Context, query: String = ""): List<ManagedAppEntry> = withContext(Dispatchers.IO) {
        val allOut = UniversalRootAdapter.exec("pm list packages -3 2>/dev/null", timeoutMs = 8000L).stdout
        val disOut = UniversalRootAdapter.exec("pm list packages -d 2>/dev/null", timeoutMs = 8000L).stdout
        val disabledSet = disOut.map { it.removePrefix("package:").trim() }.toSet()
        val pm = context.packageManager

        allOut.map { it.removePrefix("package:").trim() }
            .filter { it.isNotBlank() && it != context.packageName }
            .map { pkg ->
                val label = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }
                    .getOrDefault(pkg.substringAfterLast('.'))
                ManagedAppEntry(pkg, label, pkg in disabledSet)
            }
            .filter { query.isBlank() || it.label.contains(query, true) || it.packageName.contains(query, true) }
            .sortedWith(compareByDescending<ManagedAppEntry> { it.disabled }.thenBy { it.label.lowercase() })
            .take(40)
    }

    suspend fun toggleFreezeApp(packageName: String, freeze: Boolean): Boolean = withContext(Dispatchers.IO) {
        val safePkg = packageName.replace(Regex("[^a-zA-Z0-9._]"), "")
        if (safePkg.isBlank()) return@withContext false
        UniversalRootAdapter.exec(if (freeze) "pm disable-user --user 0 '$safePkg'" else "pm enable '$safePkg'", timeoutMs = 8000L).succeeded
    }

    suspend fun forceStopAndTrimApp(packageName: String): Boolean = withContext(Dispatchers.IO) {
        val safePkg = packageName.replace(Regex("[^a-zA-Z0-9._]"), "")
        if (safePkg.isBlank()) return@withContext false
        UniversalRootAdapter.exec("am force-stop '$safePkg'; rm -rf '/data/data/$safePkg/cache/'* '/sdcard/Android/data/$safePkg/cache/'* 2>/dev/null || true", timeoutMs = 6000L).succeeded
    }

    suspend fun searchSystemProps(query: String): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        val q = query.trim().lowercase()
        val res = UniversalRootAdapter.exec("getprop", timeoutMs = 6000L)
        val propRegex = Regex("^\\[(.*?)]: \\[(.*)]$")
        res.stdout.mapNotNull { line ->
            val m = propRegex.find(line.trim()) ?: return@mapNotNull null
            val k = m.groupValues[1]; val v = m.groupValues[2]
            if (q.isBlank() || k.lowercase().contains(q) || v.lowercase().contains(q)) k to v else null
        }.take(35)
    }

    suspend fun probeZramState(): ZramTunerState = withContext(Dispatchers.IO) {
        val res = UniversalRootAdapter.exec(
            "echo SZ=\$(cat /sys/block/zram0/disksize 2>/dev/null || echo 0); echo ALG=\$(cat /sys/block/zram0/comp_algorithm 2>/dev/null || echo 'lz4')",
            timeoutMs = 4000L
        )
        val map = mutableMapOf<String, String>()
        res.stdout.forEach { l -> val i = l.indexOf('='); if (i > 0) map[l.substring(0, i)] = l.substring(i + 1).trim() }
        val bytes = map["SZ"]?.toLongOrNull() ?: 0L
        val rawAlg = map["ALG"].orEmpty()
        val cur = Regex("\\[([^\\]]+)]").find(rawAlg)?.groupValues?.getOrNull(1) ?: rawAlg.split(" ").firstOrNull().orEmpty().ifBlank { "lz4" }
        val avail = rawAlg.replace("[", "").replace("]", "").split(Regex("\\s+")).filter { it.isNotBlank() }
        ZramTunerState((bytes / (1024L * 1024L)).toInt(), cur, avail)
    }

    suspend fun runDex2OatOptimizer(): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val res = UniversalRootAdapter.exec("cmd package bg-dexopt-job 2>&1", timeoutMs = 90_000L)
        val msg = res.combinedOutput.lastOrNull()?.trim().orEmpty()
        res.succeeded to if (res.succeeded) "ART Dex2Oat optimization finished${if (msg.isNotBlank()) " ($msg)" else ""}." else "Dex2Oat exited ${res.exitCode}."
    }

    suspend fun fetchLogcat(level: String = "E", filter: String = "", maxLines: Int = 90): List<String> = withContext(Dispatchers.IO) {
        val safeLvl = when (level.uppercase()) { "W", "I", "D", "E" -> level.uppercase(); else -> "E" }
        val safeF = filter.replace("'", "").replace("\"", "").trim()
        val safeMax = maxLines.coerceIn(10, 200)
        val cmd = if (safeF.isBlank()) "logcat -d -t $safeMax *:$safeLvl 2>/dev/null"
        else "logcat -d *:$safeLvl 2>/dev/null | grep -F -i '$safeF' | tail -n $safeMax"
        val res = UniversalRootAdapter.exec(cmd, timeoutMs = 6000L)
        if (res.stdout.isEmpty()) listOf("(No matching logcat entries)") else res.stdout
    }

    suspend fun probeDisplayDensity(): String = withContext(Dispatchers.IO) {
        val res = UniversalRootAdapter.exec("wm density 2>/dev/null; wm size 2>/dev/null", timeoutMs = 4000L)
        res.stdout.joinToString(" • ").ifBlank { "Default" }
    }

    suspend fun setDisplayDensity(dpi: Int?, safeChange: SafeChangeManager? = null): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        if (dpi == null && safeChange != null) {
            safeChange.rollbackByKey("display_dpi")
        }
        val cmd = if (dpi == null) "wm density reset 2>&1" else "wm density ${dpi.coerceIn(240, 640)} 2>&1"
        if (dpi != null && safeChange != null) {
            val safeDpi = dpi.coerceIn(240, 640)
            val (ok, rec) = safeChange.applyWithRollback(
                key = "display_dpi",
                target = "Display DPI (wm density)",
                readCurrentCommand = "wm density 2>/dev/null | grep -i 'Physical density' | head -n1 | tr -cd '0-9'",
                applyCommand = "wm density $safeDpi 2>&1",
                restoreCommandBuilder = { "wm density reset 2>&1" },
                verifyCommand = "wm density 2>/dev/null | tail -n1 | tr -cd '0-9'",
                expectedValue = safeDpi.toString()
            )
            val fresh = probeDisplayDensity()
            return@withContext ok to if (ok) "DPI verified at $safeDpi ($fresh) — original '${rec.previousValue}' saved." else rec.detail
        }
        val res = UniversalRootAdapter.exec(cmd, timeoutMs = 5000L)
        val fresh = probeDisplayDensity()
        res.succeeded to if (dpi == null) "DPI reset to stock ($fresh)" else "DPI set to $dpi ($fresh)"
    }

    suspend fun analyzeStoragePartitions(): List<StorageMountInfo> = withContext(Dispatchers.IO) {
        val res = UniversalRootAdapter.exec("df -h /data /system /vendor /cache /sdcard 2>/dev/null", timeoutMs = 5000L)
        val seen = mutableSetOf<String>()
        res.stdout.drop(1).mapNotNull { line ->
            val cols = line.trim().split(Regex("\\s+"))
            if (cols.size < 6) return@mapNotNull null
            val mp = cols.last()
            if (mp in seen) return@mapNotNull null
            seen.add(mp)
            StorageMountInfo(mp, cols[1], cols[2], cols[3], cols[4])
        }
    }

    suspend fun exportLogsToFile(context: Context, logs: List<LogEntry>): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val outPath = "/sdcard/Download/PrimeLoader_Runtime.log"
        val tmp = File(context.cacheDir, "prime_export.log")
        runCatching {
            tmp.writeText(DiagnosticRedactor.redactText(logs.joinToString("\n") { "[${it.timestamp}] [${it.level.name}] ${it.message}" }), Charsets.UTF_8)
            val res = UniversalRootAdapter.exec("mkdir -p /sdcard/Download && cat '${tmp.absolutePath}' > '$outPath' && chmod 644 '$outPath'", timeoutMs = 6000L)
            tmp.delete()
            if (res.succeeded) true to "Exported ${logs.size} lines to $outPath" else false to "Log export failed."
        }.getOrElse {
            tmp.delete()
            false to "Log export error: ${it.localizedMessage ?: "Unknown"}"
        }
    }
}
