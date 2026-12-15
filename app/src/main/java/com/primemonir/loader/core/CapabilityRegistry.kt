package com.primemonir.loader.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Conservative Non-Destructive Capability Registry:
 *  - Uses explicit evidence states: SUPPORTED, PARTIALLY_SUPPORTED, UNSUPPORTED,
 *    PERMISSION_DENIED, UNKNOWN, and NOT_TESTED.
 *  - Never reports operational write support merely because a file or directory exists.
 *  - Marks unsafe vendor PMIC charging sysfs writes as UNSUPPORTED.
 *  - Never runs destructive write probes.
 */
object CapabilityRegistry {

    private val unsafeAutomatedWriteIds = setOf("CHG", "SELINUX")

    fun parseProbeOutput(
        lines: List<String>,
        rootGranted: Boolean,
        rootManagerId: String
    ): CapabilitySet {
        if (!rootGranted) {
            val denied = CapabilityProbeResult(
                name = "Root Restricted",
                exists = CapabilityCheckState.UNKNOWN,
                readable = CapabilityCheckState.PERMISSION_DENIED,
                writable = CapabilityCheckState.PERMISSION_DENIED,
                operationSupport = CapabilityCheckState.PERMISSION_DENIED,
                safeForAutomatedWrite = false,
                detectionMethod = "root_gate",
                evidence = "Root uid=0 not granted"
            )
            return CapabilitySet(
                probed = true, rootGranted = false, rootManagerId = "none",
                dmesg = denied.copy(name = "Kernel dmesg"),
                cpuFreq = denied.copy(name = "CPUFreq Governor"),
                vmSysctl = denied.copy(name = "VM Sysctl"),
                ioQueue = denied.copy(name = "Block I/O Queue"),
                tcpCongestion = denied.copy(name = "TCP Congestion"),
                chargingBypass = denied.copy(name = "Charging Control (Removed)", operationSupport = CapabilityCheckState.UNSUPPORTED),
                moduleCli = denied.copy(name = "Root Module CLI"),
                seLinux = denied.copy(name = "SELinux Policy"),
                wmDensity = denied.copy(name = "WindowManager DPI"),
                bootGuardDirs = denied.copy(name = "BootGuard /data/adb")
            )
        }

        val parsed = mutableMapOf<String, CapabilityProbeResult>()
        lines.forEach { raw ->
            val line = raw.trim()
            if (!line.startsWith("CAP|")) return@forEach
            val p = line.split("|", limit = 9)
            if (p.size < 9) return@forEach
            val id = p[1].trim()
            val path = p[2].trim()
            val exists = parseAccessState(p[3].trim())
            val rawRead = parseAccessState(p[4].trim())
            val rawWriteInd = parseAccessState(p[5].trim())
            val rawOp = parseExplicitState(p[6].trim())
            val method = p[7].trim().ifBlank { "non-destructive shell probe" }
            val evidence = p[8].trim().ifBlank { "No evidence reported" }

            val safeRead = if (exists != CapabilityCheckState.SUPPORTED) CapabilityCheckState.UNSUPPORTED else rawRead
            val safeWriteInd = if (exists != CapabilityCheckState.SUPPORTED) CapabilityCheckState.UNSUPPORTED else rawWriteInd
            val isExplicitlyUnsafe = id in unsafeAutomatedWriteIds
            val safeWriteAllowed = !isExplicitlyUnsafe &&
                exists == CapabilityCheckState.SUPPORTED &&
                (safeWriteInd == CapabilityCheckState.SUPPORTED || safeWriteInd == CapabilityCheckState.PARTIALLY_SUPPORTED)

            val safeOp = when {
                id == "CHG" -> CapabilityCheckState.UNSUPPORTED
                exists == CapabilityCheckState.UNSUPPORTED -> CapabilityCheckState.UNSUPPORTED
                exists == CapabilityCheckState.PERMISSION_DENIED -> CapabilityCheckState.PERMISSION_DENIED
                exists == CapabilityCheckState.UNKNOWN -> CapabilityCheckState.UNKNOWN
                else -> rawOp
            }

            val finalEvidence = if (id == "CHG") {
                "Charging sysfs writes removed for hardware safety (OEM PMIC polarity varies; read-only battery telemetry only)"
            } else evidence

            parsed[id] = CapabilityProbeResult(
                name = displayNameFor(id),
                interfacePath = path,
                exists = exists,
                readable = safeRead,
                writable = if (id == "CHG") CapabilityCheckState.UNSUPPORTED else safeWriteInd,
                operationSupport = safeOp,
                safeForAutomatedWrite = safeWriteAllowed,
                detectionMethod = method,
                evidence = finalEvidence
            )
        }

        fun getOrUnknown(id: String) = parsed[id] ?: CapabilityProbeResult(
            name = displayNameFor(id),
            exists = CapabilityCheckState.UNKNOWN,
            readable = CapabilityCheckState.UNKNOWN,
            writable = CapabilityCheckState.UNKNOWN,
            operationSupport = if (id == "CHG") CapabilityCheckState.UNSUPPORTED else CapabilityCheckState.UNKNOWN,
            safeForAutomatedWrite = false,
            detectionMethod = "missing probe line",
            evidence = if (id == "CHG") "Charging sysfs control removed for safety" else "Probe produced no evidence for $id"
        )

        return CapabilitySet(
            probed = true,
            rootGranted = true,
            rootManagerId = rootManagerId,
            dmesg = getOrUnknown("DMESG"),
            cpuFreq = getOrUnknown("CPUFREQ"),
            vmSysctl = getOrUnknown("VMSYS"),
            ioQueue = getOrUnknown("IOQ"),
            tcpCongestion = getOrUnknown("TCP"),
            chargingBypass = getOrUnknown("CHG"),
            moduleCli = getOrUnknown("MODCLI"),
            seLinux = getOrUnknown("SELINUX"),
            wmDensity = getOrUnknown("WM"),
            bootGuardDirs = getOrUnknown("BGDIR")
        )
    }

    private fun parseAccessState(raw: String): CapabilityCheckState = when (raw.uppercase()) {
        "1", "SUPPORTED" -> CapabilityCheckState.SUPPORTED
        "PARTIAL", "PARTIALLY_SUPPORTED" -> CapabilityCheckState.PARTIALLY_SUPPORTED
        "0", "UNSUPPORTED" -> CapabilityCheckState.UNSUPPORTED
        "DENIED", "PERMISSION_DENIED" -> CapabilityCheckState.PERMISSION_DENIED
        else -> CapabilityCheckState.UNKNOWN
    }

    private fun parseExplicitState(raw: String): CapabilityCheckState = when (raw.uppercase()) {
        "SUPPORTED", "VERIFIED" -> CapabilityCheckState.SUPPORTED
        "PARTIALLY_SUPPORTED" -> CapabilityCheckState.PARTIALLY_SUPPORTED
        "UNSUPPORTED", "UNAVAILABLE" -> CapabilityCheckState.UNSUPPORTED
        "PERMISSION_DENIED" -> CapabilityCheckState.PERMISSION_DENIED
        "UNKNOWN" -> CapabilityCheckState.UNKNOWN
        else -> CapabilityCheckState.NOT_TESTED
    }

    private fun displayNameFor(id: String): String = when (id) {
        "DMESG" -> "Kernel dmesg"
        "CPUFREQ" -> "CPUFreq Governor"
        "VMSYS" -> "VM Sysctl"
        "IOQ" -> "Block I/O Queue"
        "TCP" -> "TCP Congestion"
        "CHG" -> "Charging Control (Removed)"
        "MODCLI" -> "Root Module CLI"
        "SELINUX" -> "SELinux Policy"
        "WM" -> "WindowManager DPI"
        "BGDIR" -> "BootGuard /data/adb"
        else -> id
    }

    suspend fun probeCapabilities(env: RootEnvironment): CapabilitySet = withContext(Dispatchers.IO) {
        if (!env.isRootGranted) {
            return@withContext parseProbeOutput(emptyList(), rootGranted = false, rootManagerId = "none")
        }

        val backend = UniversalRootAdapter.classifyBackend(env).name.lowercase()
        val script = buildString {
            appendLine("probe_file() {")
            appendLine("  ID=\"\$1\"; P=\"\$2\"")
            appendLine("  if [ -z \"\$P\" ] || [ ! -e \"\$P\" ]; then echo \"CAP|\$ID|\$P|UNSUPPORTED|UNSUPPORTED|UNSUPPORTED|UNSUPPORTED|stat_test|path missing\"; return; fi")
            appendLine("  R=PERMISSION_DENIED; [ -r \"\$P\" ] && R=SUPPORTED")
            appendLine("  MODE=\$(stat -c '%a' \"\$P\" 2>/dev/null || ls -ld \"\$P\" 2>/dev/null | awk '{print \$1}')")
            appendLine("  W=PERMISSION_DENIED")
            appendLine("  if echo \"\$MODE\" | grep -qE '^[2367]|^.[w]'; then [ -w \"\$P\" ] && W=PARTIALLY_SUPPORTED; fi")
            appendLine("  echo \"CAP|\$ID|\$P|SUPPORTED|\$R|\$W|NOT_TESTED|stat_mode_non_destructive|mode=\$MODE\"")
            appendLine("}")

            appendLine("DM_BIN=\$(command -v dmesg 2>/dev/null || echo ''); DM_CNT=\$(dmesg 2>/dev/null | head -n1 | wc -l)")
            appendLine("if [ -n \"\$DM_BIN\" ] && [ \"\$DM_CNT\" -gt 0 ]; then echo \"CAP|DMESG|\$DM_BIN|SUPPORTED|SUPPORTED|UNSUPPORTED|SUPPORTED|dmesg_head_read|readable via root\"; else echo \"CAP|DMESG|\$DM_BIN|\$([ -n \"\$DM_BIN\" ] && echo SUPPORTED || echo UNSUPPORTED)|PERMISSION_DENIED|UNSUPPORTED|PERMISSION_DENIED|dmesg_head_read|dmesg restricted\"; fi")
            appendLine("probe_file CPUFREQ /sys/devices/system/cpu/cpu0/cpufreq/scaling_governor")
            appendLine("probe_file VMSYS /proc/sys/vm/swappiness")
            appendLine("IO_P=''; for q in /sys/block/sda/queue/read_ahead_kb /sys/block/mmcblk0/queue/read_ahead_kb /sys/block/nvme0n1/queue/read_ahead_kb; do [ -e \"\$q\" ] && IO_P=\"\$q\" && break; done")
            appendLine("probe_file IOQ \"\$IO_P\"")
            appendLine("probe_file TCP /proc/sys/net/ipv4/tcp_congestion_control")
            appendLine("echo \"CAP|CHG|/sys/class/power_supply/battery|SUPPORTED|SUPPORTED|UNSUPPORTED|UNSUPPORTED|safety_policy_removed|sysfs charging write removed for safety\"")
            appendLine("MCLI=''; if [ -x /data/adb/ksud ]; then MCLI='/data/adb/ksud'; elif [ -x /data/adb/apd ]; then MCLI='/data/adb/apd'; elif command -v magisk >/dev/null 2>&1; then MCLI=\$(command -v magisk); fi")
            appendLine("if [ -n \"\$MCLI\" ]; then echo \"CAP|MODCLI|\$MCLI|SUPPORTED|SUPPORTED|UNSUPPORTED|NOT_TESTED|executable_check|found executable \$MCLI\"; else echo \"CAP|MODCLI||UNSUPPORTED|UNSUPPORTED|UNSUPPORTED|UNSUPPORTED|executable_check|no ksud/apd/magisk CLI\"; fi")
            appendLine("probe_file SELINUX /sys/fs/selinux/enforce")
            appendLine("WM_BIN=\$(command -v wm 2>/dev/null || echo ''); WM_OUT=\$(wm density 2>/dev/null | head -n1)")
            appendLine("if [ -n \"\$WM_BIN\" ] && [ -n \"\$WM_OUT\" ]; then echo \"CAP|WM|\$WM_BIN|SUPPORTED|SUPPORTED|UNSUPPORTED|NOT_TESTED|wm_density_read|\$WM_OUT\"; else echo \"CAP|WM|\$WM_BIN|\$([ -n \"\$WM_BIN\" ] && echo SUPPORTED || echo UNSUPPORTED)|PERMISSION_DENIED|UNSUPPORTED|UNSUPPORTED|wm_density_read|wm unavailable\"; fi")
            appendLine("if [ -d /data/adb ]; then M_RW=\$(awk '\$2==\"/data\"{print \$4; exit}' /proc/mounts 2>/dev/null); W_ADB=PERMISSION_DENIED; [ -w /data/adb ] && echo \"\$M_RW\" | grep -qw 'rw' && W_ADB=PARTIALLY_SUPPORTED; echo \"CAP|BGDIR|/data/adb|SUPPORTED|SUPPORTED|\$W_ADB|NOT_TESTED|dir_mount_check|mount=\${M_RW:-unknown}\"; else echo \"CAP|BGDIR|/data/adb|UNSUPPORTED|UNSUPPORTED|UNSUPPORTED|UNSUPPORTED|dir_mount_check|/data/adb missing\"; fi")
        }

        val res = UniversalRootAdapter.exec(script, timeoutMs = 6000L)
        parseProbeOutput(res.stdout, rootGranted = true, rootManagerId = backend)
    }
}
