package com.primemonir.loader.core

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Full Root Powerhouse & 12-Module System Engine Backend:
 *  - CPU Governor & Thermal Guard step-down
 *  - RAM / ZRAM / vm.swappiness / vfs_cache_pressure Optimizer
 *  - I/O Scheduler & Read-Ahead Booster
 *  - Aggressive Doze & Idle Optimizer (dumpsys deviceidle)
 *  - TCP Congestion Control (BBR/Cubic) & DNS/ARP Flush
 *  - Kernel Oops / Panic Log Watcher & SELinux AVC Denial Monitor
 *  - Live Top Process Monitor & OS-Protected Root Process Killer
 *  - Root Latency Benchmark
 *  - Installed /data/adb/modules Manager
 *  - Full Stock Partition dd + SHA-256 Backup (any discovered partition!)
 *  - Root App Freezer, Wi-Fi Keys & System getprop Explorer
 */
object RootPowerTools {

    private val protectedProcessNames = setOf(
        "init", "zygote", "zygote64", "system_server", "surfaceflinger",
        "servicemanager", "hwservicemanager", "vndservicemanager", "vold", "logd", "lmkd", "ueventd"
    )

    // ==================== CPU & THERMAL GUARD ====================

    suspend fun probeCpuState(): CpuState = withContext(Dispatchers.IO) {
        val (_, out) = RootShellManager.runDirectSuCommand(
            "echo GOV=\$(cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor 2>/dev/null || echo Unknown); " +
                "echo AVAIL=\$(cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_available_governors 2>/dev/null || echo ''); " +
                "echo CUR=\$(cat /sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq 2>/dev/null || echo 0); " +
                "echo MAX=\$(cat /sys/devices/system/cpu/cpu0/cpufreq/cpuinfo_max_freq 2>/dev/null || echo 0); " +
                "echo POL=\$(ls -d /sys/devices/system/cpu/cpufreq/policy* 2>/dev/null | wc -l); " +
                "TEMP=0; for z in /sys/class/thermal/thermal_zone*/temp; do t=\$(cat \$z 2>/dev/null); if [ -n \"\$t\" ] && [ \"\$t\" -gt 15000 ] && [ \"\$t\" -lt 115000 ]; then TEMP=\$t; break; fi; done; echo TEMP=\$TEMP"
        )
        val map = mutableMapOf<String, String>()
        out.forEach { line ->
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

    suspend fun applyCpuGovernor(governor: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val safeGov = governor.replace(Regex("[^a-zA-Z0-9_-]"), "")
        if (safeGov.isBlank()) return@withContext false to "Invalid governor"
        val cmd = """
            COUNT=0
            for p in /sys/devices/system/cpu/cpufreq/policy*/scaling_governor /sys/devices/system/cpu/cpu*/cpufreq/scaling_governor; do
                if [ -w "${'$'}p" ] || [ -f "${'$'}p" ]; then
                    chmod 644 "${'$'}p" 2>/dev/null
                    echo "$safeGov" > "${'$'}p" 2>/dev/null && COUNT=${'$'}((COUNT+1))
                fi
            done
            echo "APPLIED=${'$'}COUNT"
        """.trimIndent()
        val (_, out) = RootShellManager.runDirectSuCommand(cmd)
        val applied = out.firstOrNull { it.startsWith("APPLIED=") }?.removePrefix("APPLIED=")?.toIntOrNull() ?: 0
        if (applied > 0) true to "Applied '$safeGov' across $applied CPU node(s)."
        else false to "Governor '$safeGov' rejected or thermal-locked."
    }

    suspend fun applyPerformancePreset(preset: String, available: List<String>): Pair<Boolean, String> {
        val target = when (preset) {
            "performance" -> available.firstOrNull { it == "performance" } ?: available.firstOrNull { it.contains("perf", true) } ?: "performance"
            "battery" -> available.firstOrNull { it == "powersave" } ?: available.firstOrNull { it == "conservative" } ?: "powersave"
            else -> available.firstOrNull { it == "sugov_ext" } ?: available.firstOrNull { it == "schedutil" } ?: available.firstOrNull { it == "walt" } ?: "schedutil"
        }
        return applyCpuGovernor(target)
    }

    suspend fun enforceThermalGuard(thresholdC: Int): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val cpu = probeCpuState()
        val temp = if (cpu.cpuTempC > 0f) cpu.cpuTempC else RootShellManager.readHardwareTelemetry().batteryTempC
        if (temp >= thresholdC) {
            val (ok, msg) = applyPerformancePreset("battery", cpu.availableGovernors)
            ok to "Thermal Guard triggered (${temp.toInt()}°C >= ${thresholdC}°C): $msg"
        } else {
            true to "Thermal Guard healthy (${temp.toInt()}°C < ${thresholdC}°C threshold)."
        }
    }

    // ==================== MEMORY, ZRAM & VFS CACHE OPTIMIZER ====================

    suspend fun dropKernelCaches(): Pair<Int, HardwareTelemetry> = withContext(Dispatchers.IO) {
        val before = RootShellManager.readHardwareTelemetry()
        RootShellManager.runDirectSuCommand("sync && echo 3 > /proc/sys/vm/drop_caches && echo 1 > /proc/sys/vm/compact_memory 2>/dev/null || true")
        val after = RootShellManager.readHardwareTelemetry()
        (before.ramUsedMb - after.ramUsedMb).coerceAtLeast(0) to after
    }

    suspend fun setVmSwappiness(value: Int): Pair<Boolean, Int> = withContext(Dispatchers.IO) {
        val clamped = value.coerceIn(0, 100)
        val (code, out) = RootShellManager.runDirectSuCommand("echo $clamped > /proc/sys/vm/swappiness && cat /proc/sys/vm/swappiness")
        val current = out.lastOrNull()?.trim()?.toIntOrNull() ?: clamped
        (code == 0) to current
    }

    suspend fun tuneMemoryOptimizer(enable: Boolean): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val sw = if (enable) 30 else 60
        val vfs = if (enable) 60 else 100
        val cmd = "echo $sw > /proc/sys/vm/swappiness 2>/dev/null; echo $vfs > /proc/sys/vm/vfs_cache_pressure 2>/dev/null; sync && echo 3 > /proc/sys/vm/drop_caches 2>/dev/null || true"
        val (code, _) = RootShellManager.runDirectSuCommand(cmd)
        (code == 0) to if (enable) "VM Memory Optimizer active (swappiness=$sw, vfs_cache_pressure=$vfs, caches trimmed)."
        else "Restored stock VM memory defaults (swappiness=60, vfs=100)."
    }

    // ==================== I/O SCHEDULER & READ-AHEAD BOOSTER ====================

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
        val (_, out) = RootShellManager.runDirectSuCommand(cmd)
        val map = mutableMapOf<String, String>()
        out.forEach { l -> val i = l.indexOf('='); if (i > 0) map[l.substring(0, i)] = l.substring(i + 1).trim() }
        val rawSched = map["SCHED"].orEmpty()
        val current = Regex("\\[([^\\]]+)]").find(rawSched)?.groupValues?.getOrNull(1) ?: rawSched.ifBlank { "Unknown" }
        val avail = rawSched.replace("[", "").replace("]", "").split(Regex("\\s+")).filter { it.isNotBlank() }
        val ra = map["RA"]?.toIntOrNull() ?: 128
        IoTunerState(map["DEV"].orEmpty().ifBlank { "sda" }, current, avail, ra)
    }

    suspend fun applyIoBoost(enable: Boolean, readAheadKb: Int = 512): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val targetRa = if (enable) readAheadKb.coerceIn(128, 2048) else 128
        val cmd = """
            CNT=0
            for q in /sys/block/sd*/queue /sys/block/mmcblk*/queue /sys/block/nvme*/queue; do
              [ -d "${'$'}q" ] || continue
              echo "$targetRa" > "${'$'}q/read_ahead_kb" 2>/dev/null && CNT=${'$'}((CNT+1))
              echo "0" > "${'$'}q/iostats" 2>/dev/null || true
            done
            echo "IO_CNT=${'$'}CNT"
        """.trimIndent()
        val (_, out) = RootShellManager.runDirectSuCommand(cmd)
        val cnt = out.firstOrNull { it.startsWith("IO_CNT=") }?.removePrefix("IO_CNT=")?.toIntOrNull() ?: 0
        (cnt > 0) to if (cnt > 0) "I/O read_ahead_kb set to ${targetRa} KB across $cnt block queue(s)." else "Block queue read-only on this kernel."
    }

    // ==================== AGGRESSIVE DOZE & IDLE OPTIMIZER ====================

    suspend fun setAggressiveDoze(enable: Boolean): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val cmd = if (enable) "dumpsys deviceidle enable all 2>/dev/null; dumpsys deviceidle force-idle deep 2>&1"
        else "dumpsys deviceidle unforce 2>&1"
        val (code, out) = RootShellManager.runDirectSuCommand(cmd)
        val msg = out.lastOrNull()?.trim().orEmpty()
        (code == 0) to if (enable) "Aggressive Deep Doze engaged${if (msg.isNotBlank()) " ($msg)" else ""}." else "Device Idle returned to normal scheduling."
    }

    // ==================== TCP CONGESTION & DNS LATENCY TUNER ====================

    suspend fun probeNetworkTuner(): NetworkTunerState = withContext(Dispatchers.IO) {
        val (_, out) = RootShellManager.runDirectSuCommand(
            "echo CUR=\$(cat /proc/sys/net/ipv4/tcp_congestion_control 2>/dev/null || echo cubic); " +
                "echo AVAIL=\$(cat /proc/sys/net/ipv4/tcp_available_congestion_control 2>/dev/null || echo cubic); " +
                "echo IP=\$(ip -4 addr show wlan0 2>/dev/null | grep inet | awk '{print \$2}' | head -n1); " +
                "echo DNS=\$(getprop net.dns1 2>/dev/null)"
        )
        val map = mutableMapOf<String, String>()
        out.forEach { l -> val i = l.indexOf('='); if (i > 0) map[l.substring(0, i)] = l.substring(i + 1).trim() }
        NetworkTunerState(
            currentCongestion = map["CUR"].orEmpty().ifBlank { "cubic" },
            availableCongestions = map["AVAIL"].orEmpty().split(Regex("\\s+")).filter { it.isNotBlank() },
            wlanIp = map["IP"].orEmpty(),
            dnsSummary = map["DNS"].orEmpty()
        )
    }

    suspend fun applyTcpCongestion(algo: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val safe = algo.replace(Regex("[^a-zA-Z0-9_-]"), "")
        if (safe.isBlank()) return@withContext false to "Invalid TCP algorithm"
        val (code, out) = RootShellManager.runDirectSuCommand(
            "echo '$safe' > /proc/sys/net/ipv4/tcp_congestion_control 2>&1 && cat /proc/sys/net/ipv4/tcp_congestion_control"
        )
        val active = out.lastOrNull()?.trim().orEmpty()
        (code == 0 && active == safe) to if (active == safe) "TCP congestion set to '$safe'." else "Kernel rejected '$safe' (active: $active)."
    }

    suspend fun flushRootNetworkStack(): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val (_, out) = RootShellManager.runDirectSuCommand(
            "ndc resolver flushdefaultif 2>/dev/null || true; ip -s -s neigh flush all 2>/dev/null || true; echo IP=\$(ip -4 addr show wlan0 2>/dev/null | grep inet | awk '{print \$2}' | head -n1)"
        )
        val ip = out.firstOrNull { it.startsWith("IP=") }?.removePrefix("IP=").orEmpty()
        true to if (ip.isNotBlank()) "DNS & ARP cache flushed (WLAN: $ip)." else "DNS & ARP cache flushed."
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
        val (_, out) = RootShellManager.runDirectSuCommand(cmd)
        val oops = mutableListOf<String>()
        val avc = mutableListOf<String>()
        var mode = ""
        out.forEach { raw ->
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

    // ==================== PROCESS MONITOR & PROTECTED KILLER ====================

    suspend fun fetchTopProcesses(): List<ProcessEntry> = withContext(Dispatchers.IO) {
        val (_, out) = RootShellManager.runDirectSuCommand(
            "ps -A -o PID,USER,%CPU,RSS,NAME --sort=-rss 2>/dev/null | head -n 18"
        )
        out.drop(1).mapNotNull { line ->
            val cols = line.trim().split(Regex("\\s+"), limit = 5)
            if (cols.size < 5) return@mapNotNull null
            val pid = cols[0].toIntOrNull() ?: return@mapNotNull null
            val rssKb = cols[3].toLongOrNull() ?: 0L
            val procName = cols[4]
            val isProt = pid <= 10 || procName.trim().lowercase() in protectedProcessNames
            ProcessEntry(pid = pid, user = cols[1], cpuPct = "${cols[2]}%", memMb = "${rssKb / 1024} MB", name = procName, isProtected = isProt)
        }.take(14)
    }

    suspend fun killProcessByPid(pid: Int, name: String = ""): Boolean = withContext(Dispatchers.IO) {
        if (pid <= 10 || name.trim().lowercase() in protectedProcessNames) return@withContext false
        val (code, _) = RootShellManager.runDirectSuCommand("kill -9 $pid 2>&1")
        code == 0
    }

    // ==================== LATENCY BENCHMARK & ROOT MODULES ====================

    suspend fun runLatencyBenchmark(engine: KernelEngine, env: RootEnvironment): LatencyBenchmarkResult = withContext(Dispatchers.IO) {
        val t0 = System.nanoTime()
        RootShellManager.runDirectSuCommand("id -u")
        val t1 = System.nanoTime()
        RootShellManager.runDirectSuCommand("dmesg 2>/dev/null | grep -F '[paradise]' | tail -n 2")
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
        val (_, out) = RootShellManager.runDirectSuCommand(cmd)
        out.mapNotNull { line ->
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
        RootShellManager.runDirectSuCommand(if (enable) "rm -f '$path'" else "touch '$path'").first == 0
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

        val (code, out) = RootShellManager.runDirectSuCommand(script)
        val errLine = out.firstOrNull { it.startsWith("ERR=") }?.removePrefix("ERR=")
        val sizeMb = out.firstOrNull { it.startsWith("OK_SIZE=") }?.removePrefix("OK_SIZE=").orEmpty()
        val hash = out.firstOrNull { it.startsWith("OK_HASH=") }?.removePrefix("OK_HASH=").orEmpty()

        if (code == 0 && errLine == null && sizeMb.isNotBlank()) {
            PartitionBackupResult(true, safeName, outPath, sizeMb, hash.take(24) + if (hash.length > 24) "…" else "", "Saved $safeName ($sizeMb) to Download.")
        } else {
            PartitionBackupResult(false, safeName, "", "", "", errLine ?: "Failed to read $safeName.")
        }
    }

    suspend fun backupBootPartition(partitionBase: String): PartitionBackupResult =
        backupStockPartition(if (partitionBase == "init_boot") "init_boot" else "boot")

    // ==================== APP FREEZER, WI-FI KEYS & GETPROP ====================

    suspend fun listUserApps(context: Context, query: String = ""): List<ManagedAppEntry> = withContext(Dispatchers.IO) {
        val allOut = RootShellManager.runDirectSuCommand("pm list packages -3 2>/dev/null").second
        val disOut = RootShellManager.runDirectSuCommand("pm list packages -d 2>/dev/null").second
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
        RootShellManager.runDirectSuCommand(if (freeze) "pm disable-user --user 0 '$safePkg'" else "pm enable '$safePkg'").first == 0
    }

    suspend fun forceStopAndTrimApp(packageName: String): Boolean = withContext(Dispatchers.IO) {
        val safePkg = packageName.replace(Regex("[^a-zA-Z0-9._]"), "")
        if (safePkg.isBlank()) return@withContext false
        RootShellManager.runDirectSuCommand("am force-stop '$safePkg'; rm -rf '/data/data/$safePkg/cache/'* '/sdcard/Android/data/$safePkg/cache/'* 2>/dev/null || true").first == 0
    }

    suspend fun readSavedWifiCredentials(): List<WifiCredentialEntry> = withContext(Dispatchers.IO) {
        val paths = listOf(
            "/data/misc/apexdata/com.android.wifi/WifiConfigStore.xml",
            "/data/misc/wifi/WifiConfigStore.xml",
            "/data/misc/wifi/wpa_supplicant.conf"
        )
        val cmd = paths.joinToString(" ; ") { "[ -f '$it' ] && cat '$it' && break" }
        val xml = RootShellManager.runDirectSuCommand(cmd).second.joinToString("\n")
        if (xml.isBlank()) return@withContext emptyList()

        val results = mutableListOf<WifiCredentialEntry>()
        val blockRegex = Regex("<WifiConfiguration>(.*?)</WifiConfiguration>", RegexOption.DOT_MATCHES_ALL)
        val ssidRegex = Regex("<string name=\"SSID\">&quot;(.*?)&quot;</string>")
        val pskRegex = Regex("<string name=\"PreSharedKey\">&quot;(.*?)&quot;</string>")

        blockRegex.findAll(xml).forEach { match ->
            val block = match.groupValues[1]
            val ssid = ssidRegex.find(block)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val psk = pskRegex.find(block)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            if (ssid.isNotBlank() && results.none { it.ssid == ssid }) {
                results.add(WifiCredentialEntry(ssid, psk.ifBlank { "(Open / Saved without PSK)" }, if (psk.isNotBlank()) "WPA2/WPA3" else "Open"))
            }
        }
        results.sortedBy { it.ssid.lowercase() }
    }

    suspend fun searchSystemProps(query: String): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        val q = query.trim().lowercase()
        val (_, out) = RootShellManager.runDirectSuCommand("getprop")
        val propRegex = Regex("^\\[(.*?)]: \\[(.*)]$")
        out.mapNotNull { line ->
            val m = propRegex.find(line.trim()) ?: return@mapNotNull null
            val k = m.groupValues[1]; val v = m.groupValues[2]
            if (q.isBlank() || k.lowercase().contains(q) || v.lowercase().contains(q)) k to v else null
        }.take(35)
    }
}
