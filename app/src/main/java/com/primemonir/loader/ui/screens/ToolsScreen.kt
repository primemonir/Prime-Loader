package com.primemonir.loader.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ListAlt
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primemonir.loader.core.ProcessEntry
import com.primemonir.loader.core.UserSettings
import com.primemonir.loader.ui.components.ConfirmRiskActionModal
import com.primemonir.loader.ui.components.PrimeCard
import com.primemonir.loader.ui.components.PrimeCircleIconButton
import com.primemonir.loader.ui.components.PrimeHaptic
import com.primemonir.loader.ui.components.SlideToConfirmBar
import com.primemonir.loader.ui.components.StatusPillBadge
import com.primemonir.loader.ui.components.primeClickable
import com.primemonir.loader.ui.strings.PrimeStrings
import com.primemonir.loader.ui.theme.LocalPrimePalette
import com.primemonir.loader.ui.viewmodel.PrimeUiState
import java.util.Locale

@Composable
fun ToolsScreen(
    ui: PrimeUiState,
    settings: UserSettings,
    strings: PrimeStrings,
    listState: LazyListState,
    onRunDeepCheck: () -> Unit,
    onRefreshCpu: () -> Unit,
    onApplyCpuPreset: (String) -> Unit,
    onApplyCpuGovernor: (String) -> Unit,
    onBoostRam: () -> Unit,
    onTuneSwappiness: (Int) -> Unit,
    onLoadProcesses: () -> Unit,
    onKillProcess: (ProcessEntry) -> Unit,
    onRunBenchmark: () -> Unit,
    onBackupPartition: (String) -> Unit,
    onLoadApps: (String) -> Unit,
    onToggleFreezeApp: (String, Boolean, String) -> Unit,
    onForceStopApp: (String) -> Unit,
    onFlushNetwork: () -> Unit,
    onRollbackChange: (String) -> Unit,
    onRollbackAllChanges: () -> Unit,
    onSearchProps: (String) -> Unit,
    onRunShell: (String) -> Unit,
    onLoadDmesg: (String) -> Unit,
    onRunDiagnostic: () -> Unit,
    onToggleSeLinux: () -> Unit,
    onLoadLogcat: (String, String) -> Unit,
    onSetDisplayDpi: (Int?) -> Unit,
    onLoadStorage: () -> Unit,
    onPanicReset: () -> Unit,
    onPowerAction: (String) -> Unit
) {
    val palette = LocalPrimePalette.current
    val gap = if (settings.compactDensity) 10.dp else 13.dp

    var shellInput by remember { mutableStateOf("") }
    var dmesgFilter by remember { mutableStateOf("paradise") }
    var appQuery by remember { mutableStateOf("") }
    var propQuery by remember { mutableStateOf("ro.product") }
    var logcatLevel by remember { mutableStateOf("E") }
    var logcatQuery by remember { mutableStateOf("") }
    var selectedPowerMode by remember { mutableStateOf("soft_reboot") }

    var pendingKillProc by remember { mutableStateOf<ProcessEntry?>(null) }
    var showSeLinuxRiskModal by remember { mutableStateOf(false) }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        item(key = "tools_header") {
            Column {
                Text(strings.toolsTitle, color = palette.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Text(strings.toolsSubtitle, color = palette.textSecondary, fontSize = 11.5.sp)
            }
        }

        // TOOL 1: Instant 5-Layer Real Kernel Driver Checker
        item(key = "deep_driver_check") {
            val check = ui.lastDeepCheck
            val loaded = check?.isKernelLoaded == true
            val accentCol = when {
                check == null -> palette.accent
                loaded -> palette.success
                else -> palette.warning
            }
            PrimeCard(borderColor = accentCol.copy(alpha = 0.55f)) {
                Column(modifier = Modifier.padding(15.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(accentCol.copy(alpha = 0.14f))
                                .border(1.dp, accentCol.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Rounded.Radar, null, tint = accentCol, modifier = Modifier.size(21.dp)) }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.deepCheckTitle, color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            Text(strings.deepCheckSubtitle, color = palette.textMuted, fontSize = 11.sp)
                        }
                    }

                    if (check != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(palette.surfaceElevated)
                                .border(1.dp, palette.border, RoundedCornerShape(12.dp)).padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPillBadge(
                                text = if (loaded) "VERIFIED LOADED" else "NOT LOADED",
                                color = if (loaded) palette.success else palette.danger,
                                softBg = if (loaded) palette.successSoft else palette.dangerSoft,
                                pulsing = loaded
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("${check.checkedAt} (${check.durationMs}ms)", color = palette.textMuted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            check.layers.forEach { l ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        if (l.detected) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                        null, tint = if (l.detected) palette.success else palette.danger, modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(l.layerName, color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("• ${l.detail}", color = palette.textMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(45.dp)
                            .primeClickable(RoundedCornerShape(12.dp), enabled = !ui.checkingDriver, hapticsEnabled = settings.hapticsEnabled, hapticType = PrimeHaptic.CONFIRM, onClick = onRunDeepCheck)
                            .background(palette.accent, RoundedCornerShape(12.dp)),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.Radar, null, tint = palette.onAccent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (ui.checkingDriver) "SCANNING KERNEL..." else strings.runDeepCheck, color = palette.onAccent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        // TOOL 2: CPU Governor & Thermal Performance Tuner
        item(key = "cpu_governor") {
            PrimeCard {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Speed, null, tint = palette.accent, modifier = Modifier.size(19.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("CPU Governor & Thermal Tuner", color = palette.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                            val tempStr = if (ui.cpuState.cpuTempC > 0f) String.format(Locale.US, " • %.1f°C", ui.cpuState.cpuTempC) else ""
                            Text("Active: ${ui.cpuState.currentGovernor} • ${ui.cpuState.currentFreqMhz}/${ui.cpuState.maxFreqMhz} MHz$tempStr", color = palette.textSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                        }
                        PrimeCircleIconButton(
                            icon = Icons.Rounded.Refresh, contentDescription = "Refresh CPU",
                            tint = palette.accent, size = 32.dp, iconSize = 16.dp, hapticsEnabled = settings.hapticsEnabled, onClick = onRefreshCpu
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            Triple("performance", "Performance", palette.danger),
                            Triple("balanced", "Balanced", palette.accent),
                            Triple("battery", "Power Save", palette.success)
                        ).forEach { (id, label, col) ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .primeClickable(RoundedCornerShape(10.dp), hapticsEnabled = settings.hapticsEnabled, hapticType = PrimeHaptic.CONFIRM) { onApplyCpuPreset(id) }
                                    .background(col.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                                    .border(1.dp, col.copy(alpha = 0.42f), RoundedCornerShape(10.dp))
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) { Text(label, color = col, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                    if (ui.cpuState.availableGovernors.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ui.cpuState.availableGovernors.forEach { gov ->
                                val isCur = gov.equals(ui.cpuState.currentGovernor, true)
                                Box(
                                    modifier = Modifier
                                        .primeClickable(CircleShape, hapticsEnabled = settings.hapticsEnabled) { onApplyCpuGovernor(gov) }
                                        .background(if (isCur) palette.accentSoft else palette.surfaceElevated, CircleShape)
                                        .border(1.dp, if (isCur) palette.accent else palette.border, CircleShape)
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) { Text(gov, color = if (isCur) palette.accent else palette.textSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace) }
                            }
                        }
                    }
                }
            }
        }

        // TOOL 3: RAM Kernel Cache Dropper & Swappiness Tuner
        item(key = "ram_booster") {
            val tel = ui.env.telemetry
            PrimeCard {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Memory, null, tint = palette.success, modifier = Modifier.size(19.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("RAM & Kernel Cache Booster", color = palette.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                            Text("RAM: ${tel.ramUsedMb}/${tel.ramTotalMb} MB • Swap: ${tel.swapUsedMb}/${tel.swapTotalMb} MB • Swappiness: ${tel.swappiness}", color = palette.textMuted, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                    if (ui.lastRamBoostMsg.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(ui.lastRamBoostMsg, color = palette.success, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .weight(1.3f)
                                .height(40.dp)
                                .primeClickable(RoundedCornerShape(10.dp), hapticsEnabled = settings.hapticsEnabled, hapticType = PrimeHaptic.CONFIRM, onClick = onBoostRam)
                                .background(palette.success, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) { Text("DROP CACHES NOW", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold) }
                        listOf(20, 60, 100).forEach { sw ->
                            val active = tel.swappiness == sw
                            Box(
                                modifier = Modifier
                                    .weight(0.55f)
                                    .height(40.dp)
                                    .primeClickable(RoundedCornerShape(10.dp), hapticsEnabled = settings.hapticsEnabled) { onTuneSwappiness(sw) }
                                    .background(if (active) palette.accentSoft else palette.surfaceElevated, RoundedCornerShape(10.dp))
                                    .border(1.dp, if (active) palette.accent else palette.border, RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) { Text("SW $sw", color = if (active) palette.accent else palette.textSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }

        // TOOL 4: Root Speed & Latency Benchmark
        item(key = "latency_benchmark") {
            PrimeCard {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Timer, null, tint = palette.accent, modifier = Modifier.size(19.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Root Speed & Latency Benchmark", color = palette.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                            Text("Measures real su, dmesg & kernel pre-check speed in ms", color = palette.textMuted, fontSize = 11.sp)
                        }
                        Box(
                            modifier = Modifier
                                .primeClickable(CircleShape, enabled = !ui.runningBenchmark, hapticsEnabled = settings.hapticsEnabled, hapticType = PrimeHaptic.CONFIRM, onClick = onRunBenchmark)
                                .background(palette.accentSoft, CircleShape)
                                .border(1.dp, palette.accent.copy(alpha = 0.4f), CircleShape)
                                .padding(horizontal = 11.dp, vertical = 5.dp)
                        ) { Text(if (ui.runningBenchmark) "..." else "Run Test", color = palette.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    }
                    ui.latencyBenchmark?.let { bm ->
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf("su -c" to "${bm.suLatencyMs}ms", "dmesg" to "${bm.dmesgLatencyMs}ms", "Check" to "${bm.preFlightLatencyMs}ms", "Total" to "${bm.totalMs}ms").forEach { (lbl, ms) ->
                                Column(
                                    modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(palette.surfaceElevated)
                                        .border(1.dp, palette.border, RoundedCornerShape(10.dp)).padding(vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(lbl, color = palette.textMuted, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                                    Text(ms, color = palette.success, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                    }
                }
            }
        }

        // TOOL 5: Live Top Process Monitor & OS-Protected Root Process Killer
        item(key = "process_monitor") {
            PrimeCard {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.ListAlt, null, tint = palette.warning, modifier = Modifier.size(19.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Live Process Monitor & Killer", color = palette.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                            Text("Restricted to user app PIDs (UID >= 10000) • All system/root UIDs locked", color = palette.textMuted, fontSize = 11.sp)
                        }
                        Box(
                            modifier = Modifier
                                .primeClickable(CircleShape, enabled = !ui.loadingProcesses, hapticsEnabled = settings.hapticsEnabled, onClick = onLoadProcesses)
                                .background(palette.surfaceElevated, CircleShape)
                                .border(1.dp, palette.borderStrong, CircleShape)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) { Text(if (ui.loadingProcesses) "..." else "Scan PIDs", color = palette.textPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                    }
                    if (ui.topProcesses.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            ui.topProcesses.take(10).forEach { proc ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(palette.surfaceElevated)
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(proc.name, color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("PID ${proc.pid} • UID ${proc.uid} (${proc.user}) • ${proc.memMb} • ${proc.cpuPct}", color = palette.textMuted, fontSize = 9.sp, fontFamily = FontFamily.Monospace)
                                    }
                                    if (proc.isProtected) {
                                        Box(
                                            modifier = Modifier.size(26.dp).clip(CircleShape).background(palette.successSoft),
                                            contentAlignment = Alignment.Center
                                        ) { Icon(Icons.Rounded.VerifiedUser, "OS Protected", tint = palette.success, modifier = Modifier.size(14.dp)) }
                                    } else {
                                        PrimeCircleIconButton(
                                            icon = Icons.Rounded.Close, contentDescription = "Kill PID",
                                            tint = palette.danger, containerColor = palette.dangerSoft, borderColor = palette.danger.copy(alpha = 0.35f),
                                            size = 28.dp, iconSize = 14.dp, hapticsEnabled = settings.hapticsEnabled
                                        ) { pendingKillProc = proc }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // TOOL 6: Quick Boot / Init_Boot Partition Backup
        item(key = "partition_backup") {
            PrimeCard {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Save, null, tint = palette.accent, modifier = Modifier.size(19.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Quick Boot / Init_Boot Backup", color = palette.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                            Text("Read-only dd dump to Download + SHA-256 (see Device tab for all partitions)", color = palette.textMuted, fontSize = 11.sp)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("boot" to "Backup boot", "init_boot" to "Backup init_boot").forEach { (part, label) ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .primeClickable(RoundedCornerShape(10.dp), enabled = !ui.backingUpPartition, hapticsEnabled = settings.hapticsEnabled, hapticType = PrimeHaptic.CONFIRM) { onBackupPartition(part) }
                                    .background(palette.surfaceElevated, RoundedCornerShape(10.dp))
                                    .border(1.dp, palette.borderStrong, RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) { Text(if (ui.backingUpPartition) "Dumping..." else label, color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                    ui.lastPartitionBackup?.let { res ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                .background(if (res.success) palette.successSoft else palette.dangerSoft).padding(10.dp)
                        ) {
                            Text(res.message, color = if (res.success) palette.success else palette.danger, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            if (res.sha256.isNotBlank()) Text("SHA-256: ${res.sha256}", color = palette.textSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
        }

        // TOOL 7: Root App Freezer & Force-Stop Manager
        item(key = "app_freezer") {
            PrimeCard {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Apps, null, tint = Color(0xFF0284C7), modifier = Modifier.size(19.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Root App Freezer & Cache Trimmer", color = palette.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                            Text("Freeze/unfreeze user apps or force-stop & clear caches", color = palette.textMuted, fontSize = 11.sp)
                        }
                        Box(
                            modifier = Modifier
                                .primeClickable(CircleShape, hapticsEnabled = settings.hapticsEnabled) { onLoadApps(appQuery) }
                                .background(palette.accentSoft, CircleShape)
                                .border(1.dp, palette.accent.copy(alpha = 0.4f), CircleShape)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) { Text(if (ui.loadingApps) "..." else "Load Apps", color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(palette.background)
                            .border(1.dp, palette.border, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Search, null, tint = palette.textMuted, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (appQuery.isEmpty()) Text("Filter apps by name or package...", color = palette.textMuted, fontSize = 11.sp)
                            BasicTextField(
                                value = appQuery, onValueChange = { appQuery = it }, singleLine = true,
                                textStyle = TextStyle(color = palette.textPrimary, fontSize = 11.sp, fontFamily = FontFamily.Monospace),
                                cursorBrush = SolidColor(palette.accent), modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    if (ui.managedApps.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            ui.managedApps.take(10).forEach { app ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(palette.surfaceElevated).padding(9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(app.label, color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(app.packageName, color = palette.textMuted, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    PrimeCircleIconButton(
                                        icon = Icons.Rounded.StopCircle, contentDescription = "Force Stop",
                                        tint = palette.warning, containerColor = palette.warningSoft, borderColor = palette.warning.copy(alpha = 0.35f),
                                        size = 28.dp, iconSize = 15.dp, hapticsEnabled = settings.hapticsEnabled
                                    ) { onForceStopApp(app.packageName) }
                                    Spacer(modifier = Modifier.width(7.dp))
                                    Row(
                                        modifier = Modifier
                                            .primeClickable(CircleShape, hapticsEnabled = settings.hapticsEnabled, hapticType = PrimeHaptic.CONFIRM) {
                                                onToggleFreezeApp(app.packageName, !app.disabled, appQuery)
                                            }
                                            .background(if (app.disabled) palette.successSoft else palette.dangerSoft, CircleShape)
                                            .border(1.dp, if (app.disabled) palette.success.copy(alpha = 0.4f) else palette.danger.copy(alpha = 0.4f), CircleShape)
                                            .padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.AcUnit, null, tint = if (app.disabled) palette.success else palette.danger, modifier = Modifier.size(12.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(if (app.disabled) "Unfreeze" else "Freeze", color = if (app.disabled) palette.success else palette.danger, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // TOOL 8: Network Stack Flush & Safe Change Rollback History
        item(key = "safe_changes_network") {
            PrimeCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Restore, null, tint = palette.accent, modifier = Modifier.size(19.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Safe Change History & Network Flush", color = palette.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                            Text("Verified rollback of system tweaks to original values + DNS/ARP cache flush", color = palette.textMuted, fontSize = 11.sp)
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .primeClickable(RoundedCornerShape(10.dp), hapticsEnabled = settings.hapticsEnabled, hapticType = PrimeHaptic.CONFIRM, onClick = onRollbackAllChanges)
                                .background(palette.warningSoft, RoundedCornerShape(10.dp))
                                .border(1.dp, palette.warning.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) { Text("Rollback All Tweaks", color = palette.warning, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .primeClickable(RoundedCornerShape(10.dp), hapticsEnabled = settings.hapticsEnabled, onClick = onFlushNetwork)
                                .background(palette.surfaceElevated, RoundedCornerShape(10.dp))
                                .border(1.dp, palette.borderStrong, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.NetworkCheck, null, tint = palette.accent, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Flush DNS / ARP", color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    if (ui.networkStatusMsg.isNotBlank()) {
                        Text(ui.networkStatusMsg, color = palette.success, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    }
                    if (ui.changeHistory.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            ui.changeHistory.take(6).forEach { rec ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(palette.surfaceElevated).padding(9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rec.target, color = palette.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("Prev: ${rec.previousValue} -> ${rec.appliedValue} ${if (rec.rolledBack) "(Restored)" else ""}", color = palette.textMuted, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace)
                                    }
                                    if (!rec.rolledBack && rec.restoreCommand.isNotBlank()) {
                                        Box(
                                            modifier = Modifier
                                                .primeClickable(CircleShape, hapticsEnabled = settings.hapticsEnabled, hapticType = PrimeHaptic.CONFIRM) { onRollbackChange(rec.key) }
                                                .background(palette.accentSoft, CircleShape)
                                                .border(1.dp, palette.accent.copy(alpha = 0.4f), CircleShape)
                                                .padding(horizontal = 9.dp, vertical = 4.dp)
                                        ) { Text("Undo", color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // TOOL 9: Interactive Root Shell + System getprop Explorer
        item(key = "root_shell_and_props") {
            PrimeCard {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Terminal, null, tint = palette.accent, modifier = Modifier.size(19.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Root Shell & System getprop", color = palette.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("id", "uname -a", "lsmod", "getenforce", "dmesg | grep -i paradise | tail -n 8", "ls /data/adb/modules").forEach { preset ->
                            Box(
                                modifier = Modifier
                                    .primeClickable(CircleShape, hapticsEnabled = settings.hapticsEnabled) { onRunShell(preset) }
                                    .background(palette.surfaceElevated, CircleShape)
                                    .border(1.dp, palette.border, CircleShape)
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) { Text(preset, color = palette.textSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace) }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 90.dp, max = 165.dp)
                            .verticalScroll(rememberScrollState()).clip(RoundedCornerShape(12.dp))
                            .background(palette.background).border(1.dp, palette.border, RoundedCornerShape(12.dp)).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        ui.shellHistory.takeLast(24).forEach { line ->
                            Text(line, color = if (line.startsWith("$ ")) palette.accent else palette.textSecondary, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(palette.background)
                                .border(1.dp, palette.borderStrong, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            if (shellInput.isEmpty()) Text("Enter root command...", color = palette.textMuted, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                            BasicTextField(
                                value = shellInput, onValueChange = { shellInput = it }, singleLine = true,
                                textStyle = TextStyle(color = palette.textPrimary, fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                                cursorBrush = SolidColor(palette.accent), modifier = Modifier.fillMaxWidth()
                            )
                        }
                        PrimeCircleIconButton(
                            icon = Icons.Rounded.PlayArrow, contentDescription = "Execute",
                            tint = palette.onAccent, containerColor = palette.accent, borderColor = palette.accent,
                            size = 40.dp, iconSize = 20.dp, hapticsEnabled = settings.hapticsEnabled
                        ) {
                            if (shellInput.isNotBlank()) { onRunShell(shellInput); shellInput = "" }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(palette.background)
                                .border(1.dp, palette.border, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            if (propQuery.isEmpty()) Text("Search getprop (e.g. ro.build)...", color = palette.textMuted, fontSize = 11.sp)
                            BasicTextField(
                                value = propQuery, onValueChange = { propQuery = it }, singleLine = true,
                                textStyle = TextStyle(color = palette.textPrimary, fontSize = 11.sp, fontFamily = FontFamily.Monospace),
                                cursorBrush = SolidColor(palette.accent), modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .primeClickable(RoundedCornerShape(10.dp), hapticsEnabled = settings.hapticsEnabled) { onSearchProps(propQuery) }
                                .background(palette.surfaceElevated, RoundedCornerShape(10.dp))
                                .border(1.dp, palette.borderStrong, RoundedCornerShape(10.dp))
                                .padding(horizontal = 11.dp, vertical = 8.dp)
                        ) { Text("getprop", color = palette.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace) }
                    }
                    if (ui.systemProps.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 140.dp).verticalScroll(rememberScrollState())
                                .clip(RoundedCornerShape(10.dp)).background(palette.background).border(1.dp, palette.border, RoundedCornerShape(10.dp)).padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            ui.systemProps.forEach { (k, v) ->
                                Text("$k = $v", color = palette.textSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }
            }
        }

        // TOOL 10: Kernel dmesg Inspector + SELinux Switcher + Diagnostic Audit
        item(key = "dmesg_selinux_audit") {
            PrimeCard {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Shield, null, tint = palette.warning, modifier = Modifier.size(19.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("dmesg, SELinux & Diagnostic Audit", color = palette.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Box(
                            modifier = Modifier
                                .primeClickable(CircleShape, hapticsEnabled = settings.hapticsEnabled) { onLoadDmesg(dmesgFilter) }
                                .background(palette.accentSoft, CircleShape)
                                .border(1.dp, palette.accent.copy(alpha = 0.4f), CircleShape)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) { Text("dmesg", color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("paradise", "avc", "ksu", "").forEach { chip ->
                            val lbl = if (chip.isBlank()) "All" else chip
                            Box(
                                modifier = Modifier
                                    .primeClickable(CircleShape, hapticsEnabled = settings.hapticsEnabled) { dmesgFilter = chip; onLoadDmesg(chip) }
                                    .background(if (dmesgFilter == chip) palette.accentSoft else palette.surfaceElevated, CircleShape)
                                    .border(1.dp, if (dmesgFilter == chip) palette.accent else palette.border, CircleShape)
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) { Text(lbl, color = if (dmesgFilter == chip) palette.accent else palette.textSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace) }
                        }
                    }
                    if (ui.dmesgLines.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 150.dp).verticalScroll(rememberScrollState())
                                .clip(RoundedCornerShape(10.dp)).background(palette.background).border(1.dp, palette.border, RoundedCornerShape(10.dp)).padding(9.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            ui.dmesgLines.takeLast(25).forEach { Text(it, color = palette.textSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace) }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimeCard(modifier = Modifier.weight(1f), hapticsEnabled = settings.hapticsEnabled, onClick = { showSeLinuxRiskModal = true }) {
                            Column(modifier = Modifier.padding(11.dp)) {
                                Text("SELinux Mode", color = palette.textMuted, fontSize = 10.sp)
                                Text(ui.env.seLinuxMode, color = if (ui.env.seLinuxMode.equals("Enforcing", true)) palette.warning else palette.success, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text("Tap to toggle", color = palette.textMuted, fontSize = 9.sp)
                            }
                        }
                        PrimeCard(modifier = Modifier.weight(1f), hapticsEnabled = settings.hapticsEnabled, onClick = onRunDiagnostic) {
                            Column(modifier = Modifier.padding(11.dp)) {
                                Text("System Audit", color = palette.textMuted, fontSize = 10.sp)
                                Text(if (ui.diagnosticItems.isEmpty()) "Run Audit" else "${ui.diagnosticItems.count { it.passed }}/${ui.diagnosticItems.size} OK", color = palette.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text("Tap to inspect", color = palette.textMuted, fontSize = 9.sp)
                            }
                        }
                    }
                    if (ui.diagnosticItems.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ui.diagnosticItems.forEach { item ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(if (item.passed) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline, null, tint = if (item.passed) palette.success else palette.danger, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("${item.label}: ", color = palette.textMuted, fontSize = 10.5.sp)
                                    Text(item.value, color = palette.textPrimary, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }


        // TOOL 12: Live Logcat Viewer (Root)
        item(key = "live_logcat") {
            PrimeCard {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.BugReport, null, tint = palette.danger, modifier = Modifier.size(19.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Live Logcat Viewer (Root)", color = palette.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        Box(
                            modifier = Modifier
                                .primeClickable(CircleShape, hapticsEnabled = settings.hapticsEnabled) { onLoadLogcat(logcatLevel, logcatQuery) }
                                .background(palette.accentSoft, CircleShape)
                                .border(1.dp, palette.accent.copy(alpha = 0.4f), CircleShape)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) { Text("Capture", color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        listOf("E" to "ERR", "W" to "WARN", "I" to "INFO", "D" to "DBG").forEach { (lvl, lbl) ->
                            val sel = logcatLevel == lvl
                            Box(
                                modifier = Modifier
                                    .primeClickable(CircleShape, hapticsEnabled = settings.hapticsEnabled) { logcatLevel = lvl; onLoadLogcat(lvl, logcatQuery) }
                                    .background(if (sel) palette.accentSoft else palette.surfaceElevated, CircleShape)
                                    .border(1.dp, if (sel) palette.accent else palette.border, CircleShape)
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                            ) { Text(lbl, color = if (sel) palette.accent else palette.textSecondary, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold) }
                        }
                        Box(
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(9.dp)).background(palette.background)
                                .border(1.dp, palette.border, RoundedCornerShape(9.dp)).padding(horizontal = 9.dp, vertical = 6.dp)
                        ) {
                            if (logcatQuery.isEmpty()) Text("Tag filter...", color = palette.textMuted, fontSize = 10.5.sp)
                            BasicTextField(
                                value = logcatQuery, onValueChange = { logcatQuery = it }, singleLine = true,
                                textStyle = TextStyle(color = palette.textPrimary, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace),
                                cursorBrush = SolidColor(palette.accent), modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    if (ui.logcatLines.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 150.dp).verticalScroll(rememberScrollState())
                                .clip(RoundedCornerShape(10.dp)).background(palette.background).border(1.dp, palette.border, RoundedCornerShape(10.dp)).padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            ui.logcatLines.takeLast(25).forEach { ln ->
                                Text(ln, color = if (logcatLevel == "E") palette.danger else palette.textSecondary, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }
            }
        }

        // TOOL 13: Safe Display DPI Override (wm density + Instant Reset)
        item(key = "dpi_override") {
            PrimeCard {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AspectRatio, null, tint = palette.accent, modifier = Modifier.size(19.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Display DPI Override (wm density)", color = palette.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                            Text(ui.displayDensity.ifBlank { "Tap preset or Reset to inspect" }, color = palette.textMuted, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                    Spacer(modifier = Modifier.height(9.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(360, 400, 440, 480).forEach { dpi ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .primeClickable(RoundedCornerShape(9.dp), hapticsEnabled = settings.hapticsEnabled, hapticType = PrimeHaptic.CONFIRM) { onSetDisplayDpi(dpi) }
                                    .background(palette.surfaceElevated, RoundedCornerShape(9.dp))
                                    .border(1.dp, palette.borderStrong, RoundedCornerShape(9.dp))
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) { Text("$dpi", color = palette.textPrimary, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold) }
                        }
                        Box(
                            modifier = Modifier
                                .weight(1.2f)
                                .primeClickable(RoundedCornerShape(9.dp), hapticsEnabled = settings.hapticsEnabled, hapticType = PrimeHaptic.CONFIRM) { onSetDisplayDpi(null) }
                                .background(palette.successSoft, RoundedCornerShape(9.dp))
                                .border(1.dp, palette.success.copy(alpha = 0.45f), RoundedCornerShape(9.dp))
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) { Text("Reset", color = palette.success, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold) }
                    }
                }
            }
        }

        // TOOL 14: Storage & Partition Space Analyzer (df -h)
        item(key = "storage_analyzer") {
            PrimeCard {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Storage, null, tint = Color(0xFF0D9488), modifier = Modifier.size(19.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Partition & /data Space Analyzer", color = palette.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                            Text("Inspect free & used blocks across /data, /system, /vendor & /sdcard", color = palette.textMuted, fontSize = 11.sp)
                        }
                        Box(
                            modifier = Modifier
                                .primeClickable(CircleShape, hapticsEnabled = settings.hapticsEnabled, onClick = onLoadStorage)
                                .background(palette.accentSoft, CircleShape)
                                .border(1.dp, palette.accent.copy(alpha = 0.4f), CircleShape)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) { Text("Analyze", color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                    }
                    if (ui.storageMounts.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            ui.storageMounts.forEach { m ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(9.dp)).background(palette.surfaceElevated)
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(m.mountPoint, color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                                    Text("${m.used} / ${m.size} (${m.usePct})", color = palette.accent, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // TOOL 11: Instant Power / Soft Reboot Controller + Panic Clean
        item(key = "power_and_panic") {
            PrimeCard(borderColor = palette.danger.copy(alpha = 0.4f)) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.PowerSettingsNew, null, tint = palette.danger, modifier = Modifier.size(19.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Power, Soft Reboot & Panic Clean", color = palette.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("soft_reboot" to "Soft Reboot", "reboot" to "Reboot", "recovery" to "Recovery", "fastboot" to "Fastboot").forEach { (id, label) ->
                            val isSel = selectedPowerMode == id
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .primeClickable(RoundedCornerShape(9.dp), hapticsEnabled = settings.hapticsEnabled) { selectedPowerMode = id }
                                    .background(if (isSel) palette.dangerSoft else palette.surfaceElevated, RoundedCornerShape(9.dp))
                                    .border(1.dp, if (isSel) palette.danger else palette.border, RoundedCornerShape(9.dp))
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) { Text(label, color = if (isSel) palette.danger else palette.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    SlideToConfirmBar(
                        label = "SLIDE TO ${selectedPowerMode.replace('_', ' ').uppercase()}",
                        accentColor = palette.danger,
                        hapticsEnabled = settings.hapticsEnabled,
                        onConfirmed = { onPowerAction(selectedPowerMode) }
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .primeClickable(RoundedCornerShape(11.dp), hapticsEnabled = settings.hapticsEnabled, hapticType = PrimeHaptic.CONFIRM, onClick = onPanicReset)
                            .background(palette.warningSoft, RoundedCornerShape(11.dp))
                            .border(1.dp, palette.warning.copy(alpha = 0.45f), RoundedCornerShape(11.dp))
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.CleaningServices, null, tint = palette.warning, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Panic Clean Temp & Session Seal", color = palette.warning, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    pendingKillProc?.let { proc ->
        ConfirmRiskActionModal(
            title = "Stop User App PID ${proc.pid}?",
            impactSummary = "Sends graceful SIGTERM (kill -15) to user-owned app '${proc.name}' (UID ${proc.uid}, RAM ${proc.memMb}). System & root UIDs (< 10000) are hard-blocked.",
            confirmLabel = "STOP APP",
            isDanger = false,
            hapticsEnabled = settings.hapticsEnabled,
            onConfirm = { onKillProcess(proc) },
            onDismiss = { pendingKillProc = null }
        )
    }

    if (showSeLinuxRiskModal) {
        val targetPerm = ui.env.seLinuxMode.equals("Enforcing", true)
        ConfirmRiskActionModal(
            title = "Switch SELinux to ${if (targetPerm) "Permissive" else "Enforcing"}?",
            impactSummary = if (targetPerm) "Switching SELinux to Permissive lowers kernel MAC enforcement until reboot or restored to Enforcing."
            else "Restores full Android SELinux Enforcing policy immediately.",
            confirmLabel = if (targetPerm) "SET PERMISSIVE" else "SET ENFORCING",
            isDanger = targetPerm,
            hapticsEnabled = settings.hapticsEnabled,
            onConfirm = onToggleSeLinux,
            onDismiss = { showSeLinuxRiskModal = false }
        )
    }
}
