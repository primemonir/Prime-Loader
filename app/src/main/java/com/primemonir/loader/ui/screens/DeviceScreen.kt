package com.primemonir.loader.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primemonir.loader.core.CapabilityCheckState
import com.primemonir.loader.core.CapabilitySet
import com.primemonir.loader.core.DeviceFullReport
import com.primemonir.loader.core.DeviceIntelligenceSummary
import com.primemonir.loader.core.DeviceInspector
import com.primemonir.loader.core.PartitionBackupResult
import com.primemonir.loader.core.PartitionInfo
import com.primemonir.loader.core.RootPersistenceType
import com.primemonir.loader.core.UserSettings
import com.primemonir.loader.core.VerifiedBootState
import com.primemonir.loader.ui.components.ConfirmRiskActionModal
import com.primemonir.loader.ui.components.PrimeCard
import com.primemonir.loader.ui.components.PrimeCircleIconButton
import com.primemonir.loader.ui.components.PrimeHaptic
import com.primemonir.loader.ui.components.StatusPillBadge
import com.primemonir.loader.ui.components.primeClickable
import com.primemonir.loader.ui.theme.LocalPrimePalette
import java.util.Locale

@Composable
fun DeviceScreen(
    report: DeviceFullReport,
    intelligence: DeviceIntelligenceSummary,
    capabilities: CapabilitySet,
    inspecting: Boolean,
    backingUpPartition: Boolean,
    lastPartitionBackup: PartitionBackupResult?,
    settings: UserSettings,
    title: String,
    subtitle: String,
    listState: LazyListState,
    onRefreshDevice: () -> Unit,
    onBackupPartition: (PartitionInfo) -> Unit
) {
    val palette = LocalPrimePalette.current
    val context = LocalContext.current
    val gap = if (settings.compactDensity) 10.dp else 13.dp
    var pendingBackupPart by remember { mutableStateOf<PartitionInfo?>(null) }

    val (vbootColor, vbootSoft, vbootTitle, vbootExplain) = when (report.verifiedBootState) {
        VerifiedBootState.GREEN -> Quad(
            palette.success, palette.successSoft, "GREEN STATE (LOCKED & VERIFIED)",
            "Stock OEM verified boot chain intact with locked bootloader."
        )
        VerifiedBootState.YELLOW -> Quad(
            Color(0xFFEAB308), Color(0x1FEAB308), "YELLOW STATE (CUSTOM KEY)",
            "Boot image signed with a user-enrolled custom AVB key."
        )
        VerifiedBootState.ORANGE -> Quad(
            palette.warning, palette.warningSoft, "ORANGE STATE (UNLOCKED BOOTLOADER)",
            "Bootloader is unlocked — custom boot/init_boot, kernels & root active."
        )
        VerifiedBootState.RED -> Quad(
            palette.danger, palette.dangerSoft, "RED STATE (UNVERIFIED / CORRUPT)",
            "Verified boot verification failed or dm-verity flagged mismatch."
        )
        VerifiedBootState.UNKNOWN -> Quad(
            palette.textMuted, palette.surfaceElevated, "STATE: ${report.verifiedBootRaw}",
            "Verified boot property not exposed by vendor bootloader."
        )
    }

    val (persistColor, persistSoft, persistLabel) = when (report.rootPersistence) {
        RootPersistenceType.PERMANENT -> Triple(palette.success, palette.successSoft, "PERMANENT ROOT")
        RootPersistenceType.TEMPORARY_LKM_JAILBREAK -> Triple(palette.warning, palette.warningSoft, "TEMPORARY / JAILBREAK ROOT")
        RootPersistenceType.NOT_ROOTED -> Triple(palette.danger, palette.dangerSoft, "NOT ROOTED")
        RootPersistenceType.UNKNOWN -> Triple(palette.textMuted, palette.surfaceElevated, "ROOT ACTIVE (VERIFYING)")
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        // 1. Header Row + Re-Scan + 1-Tap Export Report
        item(key = "device_header") {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(title, color = palette.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                        if (report.inspectDurationMs > 0L) {
                            StatusPillBadge("${report.inspectDurationMs}ms", palette.accent, palette.accentSoft)
                        }
                    }
                    Text(subtitle, color = palette.textSecondary, fontSize = 11.5.sp)
                }
                PrimeCircleIconButton(
                    icon = Icons.Rounded.Share,
                    contentDescription = "Export Full Spec",
                    tint = palette.accent,
                    containerColor = palette.accentSoft,
                    borderColor = palette.accent.copy(alpha = 0.35f),
                    size = 38.dp,
                    iconSize = 18.dp,
                    hapticsEnabled = settings.hapticsEnabled
                ) {
                    val txt = DeviceInspector.formatFullTextReport(report)
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("PrimeDeviceReport", txt))
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Prime Loader Device Audit — ${report.model}")
                        putExtra(Intent.EXTRA_TEXT, txt)
                    }
                    Toast.makeText(context, "Full Device Audit copied & ready to share", Toast.LENGTH_SHORT).show()
                    context.startActivity(Intent.createChooser(intent, "Share Device Audit"))
                }
                Spacer(modifier = Modifier.width(7.dp))
                PrimeCircleIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Re-Scan Device",
                    tint = palette.textSecondary,
                    containerColor = palette.surface,
                    borderColor = palette.borderStrong,
                    size = 38.dp,
                    iconSize = 18.dp,
                    hapticsEnabled = settings.hapticsEnabled,
                    enabled = !inspecting,
                    onClick = onRefreshDevice
                )
            }
        }

        if (inspecting) {
            item(key = "inspecting_bar") {
                PrimeCard(borderColor = palette.accent.copy(alpha = 0.45f), containerColor = palette.accentSoft) {
                    Column(modifier = Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Scanning Bootloader, AVB, Root Persistence, GPU & Partitions...", color = palette.accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                        LinearProgressIndicator(
                            color = palette.accent,
                            trackColor = palette.surface,
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape)
                        )
                    }
                }
            }
        }

        // 1B. Device Intelligence & Verified Capability Registry Card
        item(key = "device_intel_caps") {
            val postColor = when (intelligence.postureLabel) {
                "OPERATIONAL" -> palette.success
                "ATTENTION_REQUIRED", "RESTRICTED" -> palette.danger
                else -> palette.warning
            }
            PrimeCard(borderColor = postColor.copy(alpha = 0.45f)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        SectionCardTitle(Icons.Rounded.VerifiedUser, "Device Intelligence & Capabilities", postColor, Modifier.weight(1f))
                        StatusPillBadge(intelligence.postureLabel, postColor, postColor.copy(alpha = 0.14f))
                    }
                    Text(intelligence.recommendedAction, color = palette.textSecondary, fontSize = 11.5.sp, lineHeight = 16.sp)
                    if (capabilities.probed) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TopologyTag("dmesg:${capShortLabel(capabilities.dmesg.operationSupport)}", Modifier.weight(1f))
                            TopologyTag("cpuW:${capShortLabel(capabilities.cpuFreq.writable)}", Modifier.weight(1f))
                            TopologyTag("vmW:${capShortLabel(capabilities.vmSysctl.writable)}", Modifier.weight(1f))
                            TopologyTag("cli:${capShortLabel(capabilities.moduleCli.exists)}", Modifier.weight(1f))
                        }
                        Text(
                            text = "Evidence: CPU=${capabilities.cpuFreq.operationSupport.name} (${capabilities.cpuFreq.evidence}) | Guard=${capabilities.bootGuardDirs.evidence}",
                            color = palette.textMuted, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }

        // 2. CARD 1: Verified Boot & Security State (Bootloader, Green/Orange/Red State, Dev Options, ADB, OEM)
        item(key = "boot_security_card") {
            PrimeCard(borderColor = vbootColor.copy(alpha = 0.55f)) {
                Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionCardTitle(Icons.Rounded.VerifiedUser, "Verified Boot & Security Audit", vbootColor)

                    // Color-coded Verified Boot State Banner
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(13.dp))
                            .background(vbootSoft)
                            .border(1.dp, vbootColor.copy(alpha = 0.45f), RoundedCornerShape(13.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when (report.verifiedBootState) {
                                VerifiedBootState.GREEN -> Icons.Rounded.Lock
                                VerifiedBootState.ORANGE -> Icons.Rounded.LockOpen
                                VerifiedBootState.RED -> Icons.Rounded.GppBad
                                else -> Icons.Rounded.Shield
                            },
                            contentDescription = null,
                            tint = vbootColor,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(vbootTitle, color = vbootColor, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.4.sp)
                            Text(vbootExplain, color = palette.textSecondary, fontSize = 11.sp, lineHeight = 15.sp)
                        }
                    }

                    // Status Chips Row: Bootloader + Dev Options + USB Debugging
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        SecurityStateTile(
                            label = "Bootloader",
                            value = when (report.bootloaderUnlocked) { true -> "UNLOCKED"; false -> "LOCKED"; null -> "Unknown" },
                            color = when (report.bootloaderUnlocked) { true -> palette.warning; false -> palette.success; null -> palette.textMuted },
                            modifier = Modifier.weight(1f)
                        )
                        SecurityStateTile(
                            label = "Dev Options",
                            value = when (report.developerOptionsEnabled) { true -> "ON"; false -> "OFF"; null -> "N/A" },
                            color = if (report.developerOptionsEnabled == true) palette.accent else palette.textMuted,
                            modifier = Modifier.weight(1f)
                        )
                        SecurityStateTile(
                            label = "USB Debug",
                            value = when (report.adbEnabled) { true -> "ON"; false -> "OFF"; null -> "N/A" },
                            color = if (report.adbEnabled == true) palette.accent else palette.textMuted,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    SpecDetailBox {
                        DeviceSpecRow("flash.locked Prop", report.flashLockedRaw)
                        DeviceSpecRow("dm-verity Mode", report.verityMode)
                        DeviceSpecRow("AVB Version", report.avbVersion)
                        DeviceSpecRow("SELinux Policy", report.seLinuxMode, if (report.seLinuxMode.equals("Enforcing", true)) palette.warning else palette.success)
                        DeviceSpecRow("OEM Unlocking", when (report.oemUnlockAllowed) { true -> "Allowed (1)"; false -> "Locked (0)"; null -> "N/A" })
                        DeviceSpecRow("Storage Encryption", report.encryptionState)
                        DeviceSpecRow("Security Patch", report.securityPatch)
                    }
                }
            }
        }

        // 3. CARD 2: Root Architecture & Persistence (Permanent vs Temporary / LKM / Jailbreak)
        item(key = "root_architecture_card") {
            PrimeCard(borderColor = persistColor.copy(alpha = 0.55f)) {
                Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SectionCardTitle(Icons.Rounded.Security, "Root Architecture & Persistence", persistColor)
                        StatusPillBadge(persistLabel, persistColor, persistSoft)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(persistSoft)
                            .border(1.dp, persistColor.copy(alpha = 0.38f), RoundedCornerShape(12.dp))
                            .padding(11.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = if (report.isJailbreakOrTemp) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = persistColor,
                            modifier = Modifier.size(18.dp).padding(top = 1.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(report.rootPersistenceDetail, color = palette.textPrimary, fontSize = 11.5.sp, lineHeight = 16.sp)
                    }

                    SpecDetailBox {
                        DeviceSpecRow("Root Manager", report.rootManager, palette.accent)
                        if (report.rootVersion.isNotBlank()) DeviceSpecRow("Manager / SU Build", report.rootVersion)
                        DeviceSpecRow("Active Root Daemon", report.activeDaemon)
                        DeviceSpecRow("Zygisk Engine", report.zygiskStatus)
                        DeviceSpecRow("LSPosed / Xposed", report.lsposedStatus)
                        DeviceSpecRow("SusFS Kernel Hook", report.susfsStatus)
                        DeviceSpecRow("Active Root Modules", "${report.activeRootModulesCount} enabled")
                        DeviceSpecRow("su Binary Path", report.suBinaryPath)
                        DeviceSpecRow("BusyBox Path", report.busyboxPath)
                    }
                }
            }
        }

        // 4. CARD 3: Ramdisk & Root Flash Advisor
        item(key = "ramdisk_flash_advisor") {
            PrimeCard(borderColor = palette.accent.copy(alpha = 0.45f)) {
                Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionCardTitle(Icons.Rounded.Storage, "Ramdisk & Root Flash Advisor", palette.accent)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HighlightTargetTile(
                            kicker = "RAMDISK LOCATION",
                            value = report.ramdiskPartition,
                            accent = palette.accent,
                            modifier = Modifier.weight(1f)
                        )
                        HighlightTargetTile(
                            kicker = "FLASH TO ROOT",
                            value = report.recommendedRootFlashPartition,
                            accent = palette.success,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TopologyTag("A/B: ${if (report.isAbDevice) "YES (${report.abSlotSuffix.ifBlank { "_a" }})" else "A-Only"}", Modifier.weight(1f))
                        TopologyTag("Dynamic: ${if (report.isDynamicPartitions) "YES" else "NO"}", Modifier.weight(1f))
                        TopologyTag("SAR: ${if (report.isSystemAsRoot) "YES" else "NO"}", Modifier.weight(1f))
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.surfaceElevated)
                            .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                            .padding(11.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Rounded.Info, null, tint = palette.accent, modifier = Modifier.size(16.dp).padding(top = 1.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(report.rootFlashAdvice, color = palette.textSecondary, fontSize = 11.5.sp, lineHeight = 17.sp)
                    }
                }
            }
        }

        // 5. CARD 4: Full Stock Partition Backup Explorer (dd + SHA-256)
        item(key = "stock_partition_backup") {
            PrimeCard {
                Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        SectionCardTitle(Icons.Rounded.Save, "Full Stock Partition Backup", palette.success, Modifier.weight(1f))
                        StatusPillBadge("${report.backupablePartitions.size} found", palette.success, palette.successSoft)
                    }
                    Text(
                        text = "Read-only stock partition dumper (dd + SHA-256) to /sdcard/Download/. Back up stock images before patching or flashing.",
                        color = palette.textMuted, fontSize = 11.sp, lineHeight = 16.sp
                    )

                    if (backingUpPartition) {
                        LinearProgressIndicator(
                            color = palette.success,
                            trackColor = palette.surfaceElevated,
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape)
                        )
                    }

                    lastPartitionBackup?.let { res ->
                        val col = if (res.success) palette.success else palette.danger
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (res.success) palette.successSoft else palette.dangerSoft)
                                .border(1.dp, col.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(res.message, color = col, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            if (res.outputPath.isNotBlank()) {
                                Text("File: ${res.outputPath}", color = palette.textSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                            }
                            if (res.sha256.isNotBlank()) {
                                Text("SHA-256: ${res.sha256}", color = palette.textMuted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }

                    if (report.backupablePartitions.isEmpty()) {
                        Text(
                            text = "No stock block partitions enumerated yet. Grant Root and tap Re-Scan above.",
                            color = palette.textMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            report.backupablePartitions.forEach { part ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(palette.surfaceElevated)
                                        .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                                        .padding(horizontal = 11.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(part.name, color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                            Box(
                                                modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(palette.surface).padding(horizontal = 5.dp, vertical = 1.dp)
                                            ) { Text(part.sizeMb, color = palette.accent, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold) }
                                        }
                                        Text(part.description, color = palette.textMuted, fontSize = 10.5.sp, maxLines = 2)
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Row(
                                        modifier = Modifier
                                            .primeClickable(RoundedCornerShape(10.dp), enabled = !backingUpPartition, hapticsEnabled = settings.hapticsEnabled, hapticType = PrimeHaptic.CONFIRM) {
                                                pendingBackupPart = part
                                            }
                                            .background(palette.accentSoft, RoundedCornerShape(10.dp))
                                            .border(1.dp, palette.accent.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.Download, null, tint = palette.accent, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Backup", color = palette.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 6. CARD 5: Battery & Power Telemetry
        item(key = "battery_telemetry_card") {
            val battPct = report.batteryPercent.coerceIn(0, 100)
            val battColor = when {
                report.batteryPercent < 0 -> palette.textMuted
                battPct <= 20 -> palette.danger
                battPct <= 45 -> palette.warning
                else -> palette.success
            }
            PrimeCard {
                Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        SectionCardTitle(Icons.Rounded.BatteryChargingFull, "Battery & Power Telemetry", battColor, Modifier.weight(1f))
                        Text(
                            text = if (report.batteryPercent >= 0) "$battPct%" else "N/A",
                            color = battColor, fontSize = 20.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace
                        )
                    }
                    if (report.batteryPercent >= 0) {
                        LinearProgressIndicator(
                            progress = { battPct / 100f },
                            color = battColor,
                            trackColor = palette.surfaceElevated,
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape)
                        )
                    }
                    SpecDetailBox {
                        DeviceSpecRow("Status / Health", "${report.batteryStatus} • ${report.batteryHealth}")
                        DeviceSpecRow("Temperature", if (report.batteryTempC > 0f) String.format(Locale.US, "%.1f°C", report.batteryTempC) else "N/A")
                        DeviceSpecRow("Voltage / Current", "${report.batteryVoltageMv} mV • ${report.batteryCurrentMa} mA")
                        DeviceSpecRow("Charge Cycles", report.batteryCycleCount)
                    }
                }
            }
        }

        // 7. CARD 6: Complete Hardware, SoC, Storage & OS Identity
        item(key = "hardware_os_card") {
            PrimeCard {
                Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionCardTitle(Icons.Rounded.Memory, "Hardware, SoC & System Identity", palette.accent)
                    SpecDetailBox {
                        DeviceSpecRow("Manufacturer / Brand", "${report.manufacturer} / ${report.brand}")
                        DeviceSpecRow("Model / Codename", "${report.model} (${report.deviceCodename})")
                        DeviceSpecRow("Board / SoC", "${report.boardName} • ${report.socName}")
                        DeviceSpecRow("CPU Clusters", "${report.cpuCores} cores (${report.cpuClusterSummary})")
                        if (report.cpuPerCoreMhz.isNotBlank()) DeviceSpecRow("Live Core Clocks", report.cpuPerCoreMhz)
                        if (report.thermalSummary.isNotBlank()) DeviceSpecRow("Thermal Sensors", report.thermalSummary)
                        if (report.networkBaseband.isNotBlank()) DeviceSpecRow("Network / Baseband", report.networkBaseband)
                        DeviceSpecRow("Architecture / ABI", report.cpuArchitecture)
                        DeviceSpecRow("GPU / EGL", report.gpuRenderer)
                        DeviceSpecRow("Display", report.displaySummary)
                        DeviceSpecRow("RAM / ZRAM", "${report.ramUsedMb}/${report.ramTotalMb} MB • Swap ${report.zramTotalMb} MB")
                        DeviceSpecRow("Storage (/data)", "${report.storageFreeGb} free / ${report.storageTotalGb} (${report.dataFsType})")
                        DeviceSpecRow("Android / API", "${report.androidVersion} (API ${report.apiLevel})")
                        DeviceSpecRow("VNDK / Treble", "v${report.vndkVersion} • Treble ${if (report.trebleEnabled) "ON" else "OFF"}")
                        DeviceSpecRow("Kernel Release", report.kernelVersion)
                        DeviceSpecRow("Kernel Type", if (report.isGki) "GKI (${report.kernelBranch})" else "Vendor (${report.kernelBranch})")
                        DeviceSpecRow("Compiler", report.kernelCompiler)
                        DeviceSpecRow("Uptime", report.uptimeLabel)
                        DeviceSpecRow("Boot Session ID", report.bootSessionId.take(24))
                    }

                    // Tap-to-copy Build Fingerprint
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .primeClickable(RoundedCornerShape(12.dp), hapticsEnabled = settings.hapticsEnabled) {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("BuildFingerprint", report.buildFingerprint))
                                Toast.makeText(context, "Build Fingerprint copied", Toast.LENGTH_SHORT).show()
                            }
                            .background(palette.surfaceElevated, RoundedCornerShape(12.dp))
                            .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("BUILD FINGERPRINT (TAP TO COPY)", color = palette.textMuted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                            Text(report.buildFingerprint, color = palette.textSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        }
                        Icon(Icons.Rounded.ContentCopy, null, tint = palette.accent, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }

    pendingBackupPart?.let { part ->
        ConfirmRiskActionModal(
            title = "Dump Stock '${part.name}'?",
            impactSummary = "Reads raw block device (${part.blockPath}, ${part.sizeMb}) safely in read-only mode and writes /sdcard/Download/PrimeBackup_${part.name}.img with SHA-256 verification.",
            confirmLabel = "BACKUP NOW",
            isDanger = false,
            hapticsEnabled = settings.hapticsEnabled,
            onConfirm = { onBackupPartition(part) },
            onDismiss = { pendingBackupPart = null }
        )
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun SectionCardTitle(icon: ImageVector, title: String, tint: Color, modifier: Modifier = Modifier) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(28.dp).clip(RoundedCornerShape(9.dp)).background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) { Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp)) }
        Spacer(modifier = Modifier.width(8.dp))
        Text(title, color = LocalPrimePalette.current.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SecurityStateTile(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    val palette = LocalPrimePalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surfaceElevated)
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .padding(vertical = 9.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, color = palette.textMuted, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Spacer(modifier = Modifier.height(3.dp))
        Text(value, color = color, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace, maxLines = 1)
    }
}

@Composable
private fun HighlightTargetTile(kicker: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    val palette = LocalPrimePalette.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(accent.copy(alpha = 0.10f))
            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(13.dp))
            .padding(11.dp)
    ) {
        Text(kicker, color = accent, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.7.sp, maxLines = 1)
        Spacer(modifier = Modifier.height(4.dp))
        Text(value, color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun capShortLabel(state: CapabilityCheckState): String = when (state) {
    CapabilityCheckState.SUPPORTED -> "OK"
    CapabilityCheckState.PARTIALLY_SUPPORTED -> "PART"
    CapabilityCheckState.UNSUPPORTED -> "NO"
    CapabilityCheckState.PERMISSION_DENIED -> "DENY"
    CapabilityCheckState.UNKNOWN -> "UNK"
    CapabilityCheckState.NOT_TESTED -> "N/T"
}

private fun TopologyTag(text: String, modifier: Modifier = Modifier) {
    val palette = LocalPrimePalette.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(palette.surfaceElevated)
            .border(1.dp, palette.border, RoundedCornerShape(9.dp))
            .padding(vertical = 6.dp, horizontal = 6.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, color = palette.textSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, maxLines = 1) }
}

@Composable
private fun SpecDetailBox(content: @Composable () -> Unit) {
    val palette = LocalPrimePalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(palette.surfaceElevated)
            .border(1.dp, palette.border, RoundedCornerShape(13.dp))
            .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) { content() }
}

@Composable
private fun DeviceSpecRow(label: String, value: String, valueColor: Color = LocalPrimePalette.current.textPrimary) {
    val palette = LocalPrimePalette.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
        Text(label, color = palette.textMuted, fontSize = 11.sp, modifier = Modifier.weight(0.44f))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value.ifBlank { "N/A" },
            color = valueColor,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.56f)
        )
    }
}
