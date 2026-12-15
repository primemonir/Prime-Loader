package com.primemonir.loader.core

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.system.Os
import android.view.WindowManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Full-depth Device, Verified Boot, Root Persistence (Permanent vs Temp/Jailbreak),
 * Ramdisk/Root Flash Advisor, Stock Partition Discovery & Hardware Telemetry Engine.
 */
object DeviceInspector {

    suspend fun runFullInspection(context: Context, env: RootEnvironment): DeviceFullReport = withContext(Dispatchers.IO) {
        val start = System.nanoTime()

        // Android Settings APIs (instant, work even without root)
        val devOptsApi = runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1
        }.getOrNull()
        val adbApi = runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
        }.getOrNull()

        // Display metrics
        val displaySummary = runCatching {
            val dm = context.resources.displayMetrics
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            @Suppress("DEPRECATION")
            val hz = wm?.defaultDisplay?.refreshRate?.toInt() ?: 60
            "${dm.widthPixels}×${dm.heightPixels} • ${dm.densityDpi}dpi • ${hz}Hz"
        }.getOrDefault("Unknown")

        // Storage metrics
        val (storageTotalGb, storageFreeGb) = runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            val total = stat.blockCountLong * stat.blockSizeLong / (1024.0 * 1024.0 * 1024.0)
            val free = stat.availableBlocksLong * stat.blockSizeLong / (1024.0 * 1024.0 * 1024.0)
            String.format(Locale.US, "%.1f GB", total) to String.format(Locale.US, "%.1f GB", free)
        }.getOrDefault("Unknown" to "Unknown")

        // Local telemetry & uname
        val tel = RootShellManager.readHardwareTelemetry()
        val uname = runCatching { Os.uname() }.getOrNull()
        val kernelVer = uname?.release?.takeIf { it.isNotBlank() } ?: env.kernelVersion
        val kernelBranch = RootShellManager.parseKernelBranch(kernelVer)
        val arch = RootShellManager.normalizeArch(uname?.machine.orEmpty())
        val kernelCompiler = runCatching {
            val raw = File("/proc/version").readText().trim()
            val idx = raw.indexOf('(')
            if (idx >= 0) raw.substring(idx).take(74) else raw.take(74)
        }.getOrDefault("Unknown")

        if (!env.isRootGranted) {
            val ms = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
            return@withContext DeviceFullReport(
                inspectDurationMs = ms,
                developerOptionsEnabled = devOptsApi,
                adbEnabled = adbApi,
                rootGranted = false,
                rootManager = env.rootManager,
                rootPersistence = RootPersistenceType.NOT_ROOTED,
                rootPersistenceDetail = "Root access not granted — deep partition & boot props restricted.",
                ramTotalMb = tel.ramTotalMb,
                ramUsedMb = tel.ramUsedMb,
                zramTotalMb = tel.swapTotalMb,
                storageTotalGb = storageTotalGb,
                storageFreeGb = storageFreeGb,
                displaySummary = displaySummary,
                batteryPercent = tel.batteryPercent,
                batteryTempC = tel.batteryTempC,
                cpuArchitecture = arch,
                kernelVersion = kernelVer,
                kernelBranch = kernelBranch,
                kernelCompiler = kernelCompiler,
                isGki = RootShellManager.isGkiKernel(kernelVer),
                uptimeLabel = tel.uptimeLabel,
                bootSessionId = env.bootSessionId
            )
        }

        // Single ultra-fast batched root probe (<200ms) collecting EVERY deep system & partition fact
        val script = buildString {
            appendLine("export PATH=${RootShellManager.FULL_ROOT_PATH}:\$PATH")
            // 1. Bootloader, Verified Boot (Green/Yellow/Orange/Red), AVB, Encryption, OEM, Dev Options
            appendLine("echo \"FLASH_LOCKED=\$(getprop ro.boot.flash.locked 2>/dev/null)\"")
            appendLine("echo \"VBOOT_STATE=\$(getprop ro.boot.verifiedbootstate 2>/dev/null)\"")
            appendLine("echo \"VERITY_MODE=\$(getprop ro.boot.veritymode 2>/dev/null)\"")
            appendLine("echo \"AVB_VER=\$(getprop ro.boot.avb_version 2>/dev/null)\"")
            appendLine("echo \"SELINUX=\$(getenforce 2>/dev/null || echo Unknown)\"")
            appendLine("echo \"OEM_UNLOCK=\$(getprop sys.oem_unlock_allowed 2>/dev/null)\"")
            appendLine("echo \"CRYPTO_STATE=\$(getprop ro.crypto.state 2>/dev/null)\"")
            appendLine("echo \"CRYPTO_TYPE=\$(getprop ro.crypto.type 2>/dev/null)\"")
            appendLine("echo \"DEV_OPT=\$(settings get global development_settings_enabled 2>/dev/null)\"")
            appendLine("echo \"ADB_OPT=\$(settings get global adb_enabled 2>/dev/null)\"")
            // 2. Partition topology & A/B slots
            appendLine("SLOT=\$(getprop ro.boot.slot_suffix 2>/dev/null)")
            appendLine("echo \"SLOT=\$SLOT\"")
            appendLine("echo \"AB_UPD=\$(getprop ro.build.ab_update 2>/dev/null)\"")
            appendLine("echo \"DYN_PART=\$(getprop ro.boot.dynamic_partitions 2>/dev/null)\"")
            appendLine("echo \"SAR=\$(getprop ro.build.system_root_image 2>/dev/null)\"")
            appendLine("echo \"VNDK=\$(getprop ro.vndk.version 2>/dev/null)\"")
            appendLine("echo \"TREBLE=\$(getprop ro.treble.enabled 2>/dev/null)\"")
            // 3. Hardware SoC, GPU, Data FS
            appendLine("SOC=\$(getprop ro.soc.model 2>/dev/null); [ -z \"\$SOC\" ] && SOC=\$(getprop ro.board.platform 2>/dev/null); [ -z \"\$SOC\" ] && SOC=\$(getprop ro.hardware 2>/dev/null)")
            appendLine("SOC_MFR=\$(getprop ro.soc.manufacturer 2>/dev/null)")
            appendLine("echo \"SOC=\$SOC_MFR \$SOC\"")
            appendLine("GLES=\$(dumpsys SurfaceFlinger 2>/dev/null | grep -m1 'GLES:' | sed 's/.*GLES:[[:space:]]*//')")
            appendLine("if [ -n \"\$GLES\" ]; then GPU=\"\$GLES\"; else GPU=\$(getprop ro.hardware.egl 2>/dev/null); [ \"\$GPU\" = \"meow\" ] && GPU=\$(getprop ro.board.platform 2>/dev/null); fi")
            appendLine("echo \"GPU=\$GPU\"")
            appendLine("echo \"UPSEC=\$(awk '{print int(\$1)}' /proc/uptime 2>/dev/null || echo 0)\"")
            appendLine("echo \"KCOMP=\$(cat /proc/version 2>/dev/null | sed -n 's/.*(\\([^)]*\\)).*/\\1/p' | head -n1)\"")
            appendLine("CORES_F=''; for c in /sys/devices/system/cpu/cpu[0-9]*/cpufreq/scaling_cur_freq; do [ -r \"\$c\" ] || continue; F=\$(cat \"\$c\" 2>/dev/null); [ -n \"\$F\" ] && CORES_F=\"\$CORES_F \$((F/1000))\"; done; echo \"PER_CORE=\$CORES_F\"")
            appendLine("THRM=''; for z in /sys/class/thermal/thermal_zone*; do [ -r \"\$z/temp\" ] || continue; TN=\$(cat \"\$z/type\" 2>/dev/null); TV=\$(cat \"\$z/temp\" 2>/dev/null); if [ -n \"\$TV\" ] && [ \"\$TV\" -gt 15000 ] && [ \"\$TV\" -lt 115000 ]; then THRM=\"\$THRM \$TN:\$((TV/1000))C\"; fi; done; echo \"THERMALS=\$(echo \$THRM | cut -d' ' -f1-5)\"")
            appendLine("LSP='Not Installed'; if [ -d /data/adb/lspd ] || ls -d /data/adb/modules/*lsposed* >/dev/null 2>&1; then LSP='LSPosed / JingMatrix Active'; fi; echo \"LSPOSED=\$LSP\"")
            appendLine("SUS='Not Detected'; if command -v ksu_susfs >/dev/null 2>&1 || [ -d /data/adb/modules/susfs4ksu ] || grep -qi 'susfs' /proc/version 2>/dev/null; then SUS='SusFS Active'; fi; echo \"SUSFS=\$SUS\"")
            appendLine("OP=\$(getprop gsm.operator.alpha 2>/dev/null); BBV=\$(getprop gsm.version.baseband 2>/dev/null | cut -d, -f1); WIP=\$(ip -4 addr show wlan0 2>/dev/null | grep inet | awk '{print \$2}' | head -n1); DNS1=\$(getprop net.dns1 2>/dev/null); echo \"NET_INFO=\$OP | IP:\$WIP | DNS:\$DNS1 | BB:\$BBV\"")
            appendLine("DATA_FS=\$(mount 2>/dev/null | grep ' /data ' | head -n1 | awk '{for(i=1;i<=NF;i++) if(\$i==\"type\") print \$(i+1)}')")
            appendLine("[ -z \"\$DATA_FS\" ] && DATA_FS=\$(awk '\$2==\"/data\"{print \$3; exit}' /proc/mounts 2>/dev/null)")
            appendLine("echo \"DATA_FS=\$DATA_FS\"")
            // 4. CPU cluster summary
            appendLine("CLUSTERS=\"\"")
            appendLine("for p in /sys/devices/system/cpu/cpufreq/policy*; do [ -d \"\$p\" ] || continue; MAXF=\$(cat \"\$p/cpuinfo_max_freq\" 2>/dev/null); CNT=\$(wc -w < \"\$p/related_cpus\" 2>/dev/null); [ -n \"\$MAXF\" ] && CLUSTERS=\"\$CLUSTERS \${CNT}x\$((MAXF/1000))MHz\"; done")
            appendLine("echo \"CPU_CLUSTERS=\$CLUSTERS\"")
            // 5. Full Battery sysfs telemetry
            appendLine("echo \"BATT_CAP=\$(cat /sys/class/power_supply/battery/capacity 2>/dev/null || echo -1)\"")
            appendLine("echo \"BATT_STAT=\$(cat /sys/class/power_supply/battery/status 2>/dev/null || echo Unknown)\"")
            appendLine("echo \"BATT_HLTH=\$(cat /sys/class/power_supply/battery/health 2>/dev/null || echo Unknown)\"")
            appendLine("echo \"BATT_TEMP=\$(cat /sys/class/power_supply/battery/temp 2>/dev/null || echo 0)\"")
            appendLine("echo \"BATT_VOLT=\$(cat /sys/class/power_supply/battery/voltage_now 2>/dev/null || echo 0)\"")
            appendLine("echo \"BATT_CURR=\$(cat /sys/class/power_supply/battery/current_now 2>/dev/null || echo 0)\"")
            appendLine("echo \"BATT_CYC=\$(cat /sys/class/power_supply/battery/cycle_count 2>/dev/null || echo N/A)\"")
            // 6. Deep Root Profile: Manager, Version, Permanent vs Temporary/LKM/Jailbreak, Zygisk, Daemon, BusyBox
            appendLine("SUV=\$(su -v 2>/dev/null | head -n1)")
            appendLine("KSUV=\$(/data/adb/ksud -V 2>/dev/null | head -n1)")
            appendLine("SUPATH=\$(command -v su 2>/dev/null || echo '')")
            appendLine("echo \"SU_VER=\$SUV\"")
            appendLine("echo \"KSU_VER=\$KSUV\"")
            appendLine("echo \"SU_PATH=\$SUPATH\"")
            appendLine("BB=''; for b in /data/adb/ksu/bin/busybox /data/adb/ap/bin/busybox /data/adb/magisk/busybox \$(command -v busybox 2>/dev/null); do [ -x \"\$b\" ] && BB=\"\$b\" && break; done; echo \"BB_PATH=\$BB\"")
            appendLine("MODCNT=0; if [ -d /data/adb/modules ]; then for m in /data/adb/modules/*; do [ -d \"\$m\" ] && [ ! -f \"\$m/disable\" ] && MODCNT=\$((MODCNT+1)); done; fi; echo \"MOD_CNT=\$MODCNT\"")
            appendLine("ZYG='Not Installed'")
            appendLine("if [ -d /data/adb/modules/zygisksu ] && [ ! -f /data/adb/modules/zygisksu/disable ]; then ZYG='Zygisk Next (Active)';")
            appendLine("elif [ -d /data/adb/modules/rezygisk ] && [ ! -f /data/adb/modules/rezygisk/disable ]; then ZYG='ReZygisk (Active)';")
            appendLine("elif ls -d /data/adb/modules/*zygisk* >/dev/null 2>&1; then ZYG='Zygisk Module Present';")
            appendLine("elif [ -f /data/adb/magisk.db ] && command -v magisk >/dev/null 2>&1; then ZYG='Magisk Built-in Zygisk'; fi")
            appendLine("echo \"ZYGISK=\$ZYG\"")
            appendLine("DAEMON='None'")
            appendLine("if pgrep -f ksud >/dev/null 2>&1 || [ -x /data/adb/ksud ]; then DAEMON='ksud';")
            appendLine("elif pgrep -f apd >/dev/null 2>&1 || [ -x /data/adb/apd ]; then DAEMON='apd (APatch)';")
            appendLine("elif pgrep -f magiskd >/dev/null 2>&1; then DAEMON='magiskd'; fi")
            appendLine("echo \"DAEMON=\$DAEMON\"")
            // Check Jailbreak / Temporary / LKM indicators thoroughly
            appendLine("KSU_MOD_LOADED=0; grep -qi 'kernelsu' /proc/modules 2>/dev/null && KSU_MOD_LOADED=1")
            appendLine("echo \"KSU_LKM_PROC=\$KSU_MOD_LOADED\"")
            appendLine("HAS_INIT_BOOT=0; HAS_BOOT=0; HAS_VENDOR_BOOT=0")
            appendLine("for base in boot init_boot vendor_boot dtbo vbmeta vbmeta_system recovery; do")
            appendLine("  FOUND=''; ISSLOT=0")
            appendLine("  if [ -n \"\$SLOT\" ]; then")
            appendLine("    for dir in /dev/block/by-name /dev/block/bootdevice/by-name; do")
            appendLine("      if [ -e \"\$dir/\${base}\${SLOT}\" ]; then FOUND=\"\$dir/\${base}\${SLOT}\"; ISSLOT=1; break; fi")
            appendLine("    done")
            appendLine("  fi")
            appendLine("  if [ -z \"\$FOUND\" ]; then")
            appendLine("    for dir in /dev/block/by-name /dev/block/bootdevice/by-name; do")
            appendLine("      if [ -e \"\$dir/\${base}\" ]; then FOUND=\"\$dir/\${base}\"; ISSLOT=0; break; fi")
            appendLine("    done")
            appendLine("  fi")
            appendLine("  if [ -n \"\$FOUND\" ]; then")
            appendLine("    BYTES=\$(blockdev --getsize64 \"\$FOUND\" 2>/dev/null || echo 0)")
            appendLine("    MB=\$((BYTES / 1048576))")
            appendLine("    PNAME=\"\${base}\"; [ \"\$ISSLOT\" = \"1\" ] && PNAME=\"\${base}\${SLOT}\"")
            appendLine("    echo \"PART|\$PNAME|\$FOUND|\${MB} MB|\$ISSLOT|\$base\"")
            appendLine("    [ \"\$base\" = \"init_boot\" ] && HAS_INIT_BOOT=1")
            appendLine("    [ \"\$base\" = \"boot\" ] && HAS_BOOT=1")
            appendLine("    [ \"\$base\" = \"vendor_boot\" ] && HAS_VENDOR_BOOT=1")
            appendLine("  fi")
            appendLine("done")
            appendLine("echo \"HAS_INIT_BOOT=\$HAS_INIT_BOOT\"")
            appendLine("echo \"HAS_BOOT=\$HAS_BOOT\"")
            appendLine("echo \"HAS_VENDOR_BOOT=\$HAS_VENDOR_BOOT\"")
        }

        val outLines = UniversalRootAdapter.exec(script, timeoutMs = 10_000L).stdout
        val map = mutableMapOf<String, String>()
        val partitions = mutableListOf<PartitionInfo>()

        outLines.forEach { raw ->
            val line = raw.trim()
            if (line.startsWith("PART|")) {
                val p = line.split("|", limit = 6)
                if (p.size >= 6) {
                    val desc = when (p[5]) {
                        "init_boot" -> "Android 13+ GKI Ramdisk (Primary root patch target)"
                        "boot" -> "Kernel image (+ ramdisk on pre-Android 13 / non-init_boot)"
                        "vendor_boot" -> "Vendor ramdisk & kernel modules"
                        "dtbo" -> "Device Tree Blob Overlay"
                        "vbmeta" -> "Android Verified Boot (AVB) metadata"
                        "vbmeta_system" -> "System partition AVB hash descriptor"
                        "recovery" -> "Stock / Custom Recovery image"
                        else -> "Stock system partition"
                    }
                    partitions.add(
                        PartitionInfo(
                            name = p[1],
                            blockPath = p[2],
                            sizeMb = if (p[3] == "0 MB") "Unknown" else p[3],
                            isSlotSpecific = p[4] == "1",
                            description = desc
                        )
                    )
                }
            } else {
                val idx = line.indexOf('=')
                if (idx > 0) map[line.substring(0, idx).trim()] = line.substring(idx + 1).trim()
            }
        }

        // Parse Bootloader & Verified Boot State
        val flashLockedRaw = map["FLASH_LOCKED"].orEmpty()
        val vbootRaw = map["VBOOT_STATE"].orEmpty().lowercase()
        val vbootState = when {
            vbootRaw.contains("green") -> VerifiedBootState.GREEN
            vbootRaw.contains("yellow") -> VerifiedBootState.YELLOW
            vbootRaw.contains("orange") -> VerifiedBootState.ORANGE
            vbootRaw.contains("red") -> VerifiedBootState.RED
            else -> VerifiedBootState.UNKNOWN
        }
        val bootloaderUnlocked = when {
            flashLockedRaw == "0" || vbootState == VerifiedBootState.ORANGE -> true
            flashLockedRaw == "1" || vbootState == VerifiedBootState.GREEN -> false
            else -> null
        }

        // Parse Developer Options, ADB & OEM Unlock
        val devEnabled = when (map["DEV_OPT"]) { "1" -> true; "0" -> false; else -> devOptsApi }
        val adbEnabled = when (map["ADB_OPT"]) { "1" -> true; "0" -> false; else -> adbApi }
        val oemAllowed = when (map["OEM_UNLOCK"]) { "1" -> true; "0" -> false; else -> null }

        // Parse Permanent vs Temporary / Jailbreak Root Persistence
        val suVer = map["SU_VER"].orEmpty()
        val ksuVer = map["KSU_VER"].orEmpty()
        val suPath = map["SU_PATH"].orEmpty().ifBlank { "Integrated (su)" }
        val daemon = map["DAEMON"].orEmpty().ifBlank { "None" }
        val ksuLkmInProc = map["KSU_LKM_PROC"] == "1"

        val isTempIndicator = suVer.contains("jailbreak", true) ||
            ksuVer.contains("jailbreak", true) ||
            suVer.contains("temp", true) ||
            suPath.startsWith("/dev/") ||
            suPath.startsWith("/data/local/tmp/") ||
            (ksuLkmInProc && daemon == "None")

        val persistence = when {
            isTempIndicator -> RootPersistenceType.TEMPORARY_LKM_JAILBREAK
            daemon != "None" || env.rootPersistence == RootPersistenceType.PERMANENT -> RootPersistenceType.PERMANENT
            else -> env.rootPersistence
        }

        val persistenceDetail = when (persistence) {
            RootPersistenceType.TEMPORARY_LKM_JAILBREAK ->
                "Temporary / Jailbreak / Live-LKM mode detected — root is memory-resident and will NOT survive reboot unless boot/init_boot is permanently patched."
            RootPersistenceType.PERMANENT ->
                "Permanent Root active (${env.rootManager} via $daemon) — survives device reboots cleanly."
            else -> "Root active (uid=0); persistence mode could not be fully confirmed."
        }

        // Smart Ramdisk & Root Flash Advisor
        val slot = map["SLOT"].orEmpty()
        val hasInitBoot = map["HAS_INIT_BOOT"] == "1"
        val hasBoot = map["HAS_BOOT"] == "1"
        val hasVendorBoot = map["HAS_VENDOR_BOOT"] == "1"
        val isGki = RootShellManager.isGkiKernel(kernelVer)

        val (ramdiskPart, flashTarget, advice) = when {
            hasInitBoot && Build.VERSION.SDK_INT >= 33 -> Triple(
                "init_boot$slot",
                "init_boot$slot",
                "Android 13+ GKI layout detected: Ramdisk lives inside init_boot$slot. Patch & flash init_boot$slot for Magisk/KernelSU LKM permanent root (or flash GKI AnyKernel/boot$slot for built-in KernelSU Next)."
            )
            hasBoot -> Triple(
                "boot$slot",
                "boot$slot",
                "Classic Ramdisk-in-Boot layout: Ramdisk lives inside boot$slot. Patch & flash boot$slot for permanent root with Magisk, APatch, or KernelSU."
            )
            hasVendorBoot -> Triple(
                "vendor_boot$slot",
                "vendor_boot$slot",
                "Vendor Ramdisk layout detected: Ramdisk is hosted in vendor_boot$slot. Verify device-specific guide before patching vendor_boot$slot."
            )
            else -> Triple(
                "boot$slot",
                "boot$slot",
                "Standard boot partition layout. Back up stock boot$slot before flashing."
            )
        }

        // Parse Battery details
        val battCap = map["BATT_CAP"]?.toIntOrNull() ?: tel.batteryPercent
        val battTempRaw = map["BATT_TEMP"]?.toFloatOrNull() ?: 0f
        val battTemp = if (battTempRaw > 100f) battTempRaw / 10f else battTempRaw
        val battVoltRaw = map["BATT_VOLT"]?.toIntOrNull() ?: 0
        val battVoltMv = if (battVoltRaw > 100_000) battVoltRaw / 1000 else battVoltRaw
        val battCurrRaw = map["BATT_CURR"]?.toIntOrNull() ?: 0
        val battCurrMa = if (kotlin.math.abs(battCurrRaw) > 10_000) battCurrRaw / 1000 else battCurrRaw

        val cryptoState = map["CRYPTO_STATE"].orEmpty().ifBlank { "Unknown" }
        val cryptoType = map["CRYPTO_TYPE"].orEmpty()
        val encryptionLabel = if (cryptoType.isNotBlank()) "$cryptoState ($cryptoType)" else cryptoState

        val ms = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)

        DeviceFullReport(
            inspectedAt = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date()),
            inspectDurationMs = ms,
            bootloaderUnlocked = bootloaderUnlocked,
            flashLockedRaw = flashLockedRaw.ifBlank { "N/A" },
            verifiedBootState = vbootState,
            verifiedBootRaw = vbootRaw.ifBlank { "unknown" }.uppercase(),
            verityMode = map["VERITY_MODE"].orEmpty().ifBlank { "Unknown" },
            avbVersion = map["AVB_VER"].orEmpty().ifBlank { "N/A" },
            seLinuxMode = map["SELINUX"].orEmpty().ifBlank { env.seLinuxMode },
            developerOptionsEnabled = devEnabled,
            adbEnabled = adbEnabled,
            oemUnlockAllowed = oemAllowed,
            encryptionState = encryptionLabel,
            securityPatch = Build.VERSION.SECURITY_PATCH ?: "Unknown",
            rootGranted = true,
            rootManager = env.rootManager,
            rootVersion = ksuVer.ifBlank { suVer },
            rootPersistence = persistence,
            rootPersistenceDetail = persistenceDetail,
            isJailbreakOrTemp = persistence == RootPersistenceType.TEMPORARY_LKM_JAILBREAK,
            zygiskStatus = map["ZYGISK"].orEmpty().ifBlank { "Not Detected" },
            activeDaemon = daemon,
            suBinaryPath = suPath,
            busyboxPath = map["BB_PATH"].orEmpty().ifBlank { "Not Found" },
            activeRootModulesCount = map["MOD_CNT"]?.toIntOrNull() ?: 0,
            abSlotSuffix = slot,
            isAbDevice = map["AB_UPD"].equals("true", true) || slot.isNotBlank(),
            isDynamicPartitions = map["DYN_PART"].equals("true", true),
            isSystemAsRoot = map["SAR"].equals("true", true) || Build.VERSION.SDK_INT >= 29,
            ramdiskPartition = ramdiskPart,
            recommendedRootFlashPartition = flashTarget,
            rootFlashAdvice = advice,
            backupablePartitions = partitions,
            manufacturer = Build.MANUFACTURER ?: "Unknown",
            brand = Build.BRAND ?: "Unknown",
            model = Build.MODEL ?: "Android Device",
            deviceCodename = Build.DEVICE ?: "Unknown",
            boardName = Build.BOARD ?: "Unknown",
            socName = map["SOC"].orEmpty().trim().ifBlank { Build.HARDWARE ?: "Unknown" },
            cpuArchitecture = arch,
            cpuCores = Runtime.getRuntime().availableProcessors(),
            cpuClusterSummary = map["CPU_CLUSTERS"].orEmpty().trim().ifBlank { "${Runtime.getRuntime().availableProcessors()} cores" },
            gpuRenderer = map["GPU"].orEmpty().ifBlank { "Unknown" },
            ramTotalMb = tel.ramTotalMb,
            ramUsedMb = tel.ramUsedMb,
            zramTotalMb = tel.swapTotalMb,
            storageTotalGb = storageTotalGb,
            storageFreeGb = storageFreeGb,
            dataFsType = map["DATA_FS"].orEmpty().ifBlank { "Unknown" },
            displaySummary = displaySummary,
            batteryPercent = battCap,
            batteryStatus = map["BATT_STAT"].orEmpty().ifBlank { "Unknown" },
            batteryHealth = map["BATT_HLTH"].orEmpty().ifBlank { "Unknown" },
            batteryTempC = battTemp,
            batteryVoltageMv = battVoltMv,
            batteryCurrentMa = battCurrMa,
            batteryCycleCount = map["BATT_CYC"].orEmpty().ifBlank { "N/A" },
            androidVersion = "Android ${Build.VERSION.RELEASE ?: ""}",
            apiLevel = Build.VERSION.SDK_INT,
            buildFingerprint = Build.FINGERPRINT ?: "Unknown",
            kernelVersion = kernelVer,
            kernelBranch = kernelBranch,
            kernelCompiler = map["KCOMP"].orEmpty().ifBlank { kernelCompiler }.take(74),
            isGki = isGki,
            vndkVersion = map["VNDK"].orEmpty().ifBlank { "N/A" },
            trebleEnabled = map["TREBLE"].equals("true", true),
            uptimeLabel = run {
                val upSec = map["UPSEC"]?.toLongOrNull() ?: 0L
                when {
                    upSec <= 0L -> env.telemetry.uptimeLabel
                    upSec < 60 -> "${upSec}s"
                    upSec < 3600 -> "${upSec / 60}m"
                    upSec < 86400 -> "${upSec / 3600}h ${(upSec % 3600) / 60}m"
                    else -> "${upSec / 86400}d ${(upSec % 86400) / 3600}h"
                }
            },
            bootSessionId = env.bootSessionId,
            lsposedStatus = map["LSPOSED"].orEmpty().ifBlank { "Not Installed" },
            susfsStatus = map["SUSFS"].orEmpty().ifBlank { "Not Detected" },
            cpuPerCoreMhz = map["PER_CORE"].orEmpty().trim().let { if (it.isNotBlank()) "$it MHz" else "" },
            thermalSummary = map["THERMALS"].orEmpty().trim(),
            networkBaseband = map["NET_INFO"].orEmpty().trim()
        )
    }

    fun formatFullTextReport(r: DeviceFullReport, redactSensitive: Boolean = true): String {
        val raw = buildString {
        appendLine("========== PRIME LOADER DEVICE AUDIT ==========")
        appendLine("Inspected: ${r.inspectedAt} (${r.inspectDurationMs}ms)")
        appendLine("Device: ${r.manufacturer} ${r.model} (${r.deviceCodename} / ${r.boardName})")
        appendLine("OS: ${r.androidVersion} (API ${r.apiLevel}) | Patch: ${r.securityPatch}")
        appendLine("Kernel: ${r.kernelVersion} | Branch: ${r.kernelBranch} | GKI: ${r.isGki}")
        appendLine("Compiler: ${r.kernelCompiler}")
        appendLine()
        appendLine("[BOOT & VERIFIED SECURITY]")
        appendLine("Bootloader: ${when (r.bootloaderUnlocked) { true -> "UNLOCKED"; false -> "LOCKED"; null -> "Unknown" }} (flash.locked=${r.flashLockedRaw})")
        appendLine("Verified Boot State: ${r.verifiedBootState.name} (${r.verifiedBootRaw})")
        appendLine("dm-verity: ${r.verityMode} | AVB: ${r.avbVersion} | SELinux: ${r.seLinuxMode}")
        appendLine("Developer Options: ${r.developerOptionsEnabled} | USB Debugging: ${r.adbEnabled} | OEM Unlock: ${r.oemUnlockAllowed}")
        appendLine("Encryption: ${r.encryptionState}")
        appendLine()
        appendLine("[ROOT & PERSISTENCE]")
        appendLine("Manager: ${r.rootManager} ${r.rootVersion}".trim())
        appendLine("Persistence: ${r.rootPersistence.name}")
        appendLine("Detail: ${r.rootPersistenceDetail}")
        appendLine("Zygisk: ${r.zygiskStatus} | Daemon: ${r.activeDaemon} | Active Modules: ${r.activeRootModulesCount}")
        appendLine("su: ${r.suBinaryPath} | BusyBox: ${r.busyboxPath}")
        appendLine()
        appendLine("[RAMDISK & FLASH ADVISOR]")
        appendLine("A/B Device: ${r.isAbDevice} (Slot: ${r.abSlotSuffix.ifBlank { "N/A" }}) | Dynamic: ${r.isDynamicPartitions} | SAR: ${r.isSystemAsRoot}")
        appendLine("Ramdisk Partition: ${r.ramdiskPartition}")
        appendLine("Recommended Root Flash Target: ${r.recommendedRootFlashPartition}")
        appendLine("Advice: ${r.rootFlashAdvice}")
        if (r.backupablePartitions.isNotEmpty()) {
            appendLine("Discovered Stock Partitions:")
            r.backupablePartitions.forEach { p -> appendLine("  - ${p.name} (${p.sizeMb}) -> ${p.blockPath}") }
        }
        appendLine()
        appendLine("[HARDWARE & BATTERY]")
        appendLine("SoC: ${r.socName} | CPU: ${r.cpuCores} cores (${r.cpuClusterSummary}) | Arch: ${r.cpuArchitecture}")
        appendLine("GPU: ${r.gpuRenderer} | Display: ${r.displaySummary}")
        appendLine("RAM: ${r.ramUsedMb}/${r.ramTotalMb} MB | ZRAM: ${r.zramTotalMb} MB")
        appendLine("Storage: ${r.storageFreeGb} free / ${r.storageTotalGb} total (FS: ${r.dataFsType})")
        appendLine("Battery: ${r.batteryPercent}% (${r.batteryStatus}, ${r.batteryHealth}) | ${r.batteryTempC}°C | ${r.batteryVoltageMv}mV | ${r.batteryCurrentMa}mA | Cycles: ${r.batteryCycleCount}")
        appendLine("Uptime: ${r.uptimeLabel} | Boot ID: ${r.bootSessionId}")
        appendLine("===============================================")
        }
        return if (redactSensitive) DiagnosticRedactor.redactText(raw) else raw
    }
}
