package com.primemonir.loader.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.ui.res.painterResource
import com.primemonir.loader.R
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primemonir.loader.core.AdaptiveRecommendation
import com.primemonir.loader.core.BootloopGuardianStatus
import com.primemonir.loader.core.IoTunerState
import com.primemonir.loader.core.KernelHealthScan
import com.primemonir.loader.core.NetworkTunerState
import com.primemonir.loader.core.RootModuleEntry
import com.primemonir.loader.core.UserSettings
import com.primemonir.loader.core.ZramTunerState
import com.primemonir.loader.ui.components.ConfirmRiskActionModal
import com.primemonir.loader.ui.components.PrimeCard
import com.primemonir.loader.ui.components.PrimeCircleIconButton
import com.primemonir.loader.ui.components.PrimeHaptic
import com.primemonir.loader.ui.components.PrimeSwitch
import com.primemonir.loader.ui.components.StatusPillBadge
import com.primemonir.loader.ui.components.primeClickable
import com.primemonir.loader.ui.strings.PrimeStrings
import com.primemonir.loader.ui.theme.LocalPrimePalette
import kotlin.math.roundToInt

@Composable
fun ModulesScreen(
    settings: UserSettings,
    strings: PrimeStrings,
    guardianStatus: BootloopGuardianStatus,
    guardianBusy: Boolean,
    ioState: IoTunerState,
    networkState: NetworkTunerState,
    healthScan: KernelHealthScan?,
    zramState: ZramTunerState,
    moduleFlashMsg: String,
    loadingRootModules: Boolean,
    adaptiveRecommendations: List<AdaptiveRecommendation>,
    installedRootModules: List<RootModuleEntry>,
    listState: LazyListState,
    // Bootloop Guardian actions
    onRefreshGuardian: () -> Unit,
    onInstallGuardian: (threshold: Int, timeoutSec: Int, smartLkg: Boolean, volPanic: Boolean) -> Unit,
    onUninstallGuardian: () -> Unit,
    onSaveLkgSnapshot: () -> Unit,
    onRestoreQuarantined: () -> Unit,
    onClearRescueLogs: () -> Unit,
    onToggleWhitelistModule: (moduleId: String, whitelist: Boolean) -> Unit,
    // 12 Prime Engine Module controls
    onToggleCoreShredder: (Boolean) -> Unit,
    onToggleAutoProfile: (Boolean) -> Unit,
    onToggleAutoBoot: (Boolean) -> Unit,
    onToggleSessionGuard: (Boolean) -> Unit,
    onToggleThermalGuard: (Boolean) -> Unit,
    onSetThermalThreshold: (Int) -> Unit,
    onRunThermalGuardNow: () -> Unit,
    onToggleMemoryOptimizer: (Boolean) -> Unit,
    onToggleIoBoost: (Boolean) -> Unit,
    onToggleAggressiveDoze: (Boolean) -> Unit,
    onToggleNetworkTuner: (Boolean) -> Unit,
    onApplyTcpAlgo: (String) -> Unit,
    onFlushNetwork: () -> Unit,
    onTogglePanicWatcher: (Boolean) -> Unit,
    onToggleAvcMonitor: (Boolean) -> Unit,
    onScanKernelHealth: () -> Unit,
    // Live /data/adb/modules
    onRunDex2Oat: () -> Unit,
    onToggleUnverifiedModuleReview: (Boolean) -> Unit,
    onInstallModuleZip: (Uri, String) -> Unit,
    onRefreshRootModules: () -> Unit,
    onToggleRootModule: (String, Boolean) -> Unit
) {
    val palette = LocalPrimePalette.current
    val context = LocalContext.current
    val modZipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            var name = "root_module.zip"
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) name = c.getString(idx) ?: name
            }
            onInstallModuleZip(uri, name)
        }
    }
    val gap = if (settings.compactDensity) 10.dp else 13.dp

    // Local Guardian config editors synced with live status
    var thresh by remember { mutableIntStateOf(guardianStatus.failureThreshold) }
    var timeoutSec by remember { mutableIntStateOf(guardianStatus.bootTimeoutSec) }
    var smartLkg by remember { mutableStateOf(guardianStatus.smartLkgDiffEnabled) }
    var volPanic by remember { mutableStateOf(guardianStatus.volumeDownPanicEnabled) }
    var showGuardianConfig by remember { mutableStateOf(!guardianStatus.installed) }
    var showRescueLogs by remember { mutableStateOf(false) }
    var showUninstallConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(guardianStatus.installed, guardianStatus.failureThreshold, guardianStatus.bootTimeoutSec, guardianStatus.smartLkgDiffEnabled, guardianStatus.volumeDownPanicEnabled) {
        thresh = guardianStatus.failureThreshold
        timeoutSec = guardianStatus.bootTimeoutSec
        smartLkg = guardianStatus.smartLkgDiffEnabled
        volPanic = guardianStatus.volumeDownPanicEnabled
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        // 1. Page Header
        item(key = "mod_header") {
            Column {
                Text(strings.modulesTitle, color = palette.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Text(strings.modulesSubtitle, color = palette.textSecondary, fontSize = 11.5.sp)
            }
        }

        if (adaptiveRecommendations.isNotEmpty()) {
            item(key = "adaptive_resource_card") {
                PrimeCard(borderColor = palette.accent.copy(alpha = 0.4f)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("ADAPTIVE RESOURCE ENGINE", color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                        adaptiveRecommendations.take(3).forEach { rec ->
                            Column(
                                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(palette.surfaceElevated)
                                    .border(1.dp, palette.border, RoundedCornerShape(10.dp)).padding(10.dp)
                            ) {
                                Text(rec.title, color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text(rec.rationale, color = palette.textSecondary, fontSize = 10.5.sp, lineHeight = 15.sp)
                            }
                        }
                    }
                }
            }
        }

        // 2. HERO MODULE #1: Prime Bootloop Guardian (6-Layer System Bootloop Protection)
        item(key = "bootloop_guardian_hero") {
            val guardColor = if (guardianStatus.installed) palette.success else palette.warning
            val guardSoft = if (guardianStatus.installed) palette.successSoft else palette.warningSoft

            PrimeCard(borderColor = guardColor.copy(alpha = 0.65f)) {
                Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(guardSoft)
                                .border(1.dp, guardColor.copy(alpha = 0.45f), RoundedCornerShape(13.dp)),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Rounded.HealthAndSafety, null, tint = guardColor, modifier = Modifier.size(22.dp)) }
                        Spacer(modifier = Modifier.width(11.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Prime Bootloop Guardian", color = palette.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.ExtraBold)
                            Text("6-Layer /data/adb System Bootloop Shield", color = palette.textSecondary, fontSize = 11.sp)
                        }
                        StatusPillBadge(
                            text = if (guardianStatus.installed) "ARMED" else "OFF",
                            color = guardColor,
                            softBg = guardSoft,
                            pulsing = guardianStatus.installed
                        )
                    }

                    Text(guardianStatus.statusSummary, color = palette.textSecondary, fontSize = 11.5.sp, lineHeight = 16.sp)

                    // 4-Pill Live Layer Telemetry Strip
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GuardMiniStat("post-fs-data", if (guardianStatus.postFsDataActive) "ACTIVE" else "OFF", if (guardianStatus.postFsDataActive) palette.success else palette.textMuted, Modifier.weight(1f))
                        GuardMiniStat("service.d", if (guardianStatus.serviceWatchdogActive) "ACTIVE" else "OFF", if (guardianStatus.serviceWatchdogActive) palette.success else palette.textMuted, Modifier.weight(1f))
                        GuardMiniStat("LKG Snap", "${guardianStatus.lkgSnapshotCount} mods", palette.accent, Modifier.weight(1f))
                        GuardMiniStat("Fail Cnt", "${guardianStatus.currentBootCounter}/${guardianStatus.failureThreshold}", if (guardianStatus.currentBootCounter > 0) palette.warning else palette.success, Modifier.weight(1f))
                    }

                    // Expandable Configuration Drawer
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .primeClickable(RoundedCornerShape(11.dp), hapticsEnabled = settings.hapticsEnabled) {
                                showGuardianConfig = !showGuardianConfig
                            }
                            .background(palette.surfaceElevated, RoundedCornerShape(11.dp))
                            .border(1.dp, palette.border, RoundedCornerShape(11.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Guardian Policy & Triggers", color = palette.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            Text("Last Healthy Boot: ${guardianStatus.lastHealthyBootTime.take(19)}", color = palette.textMuted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(if (showGuardianConfig) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown, null, tint = palette.accent, modifier = Modifier.size(18.dp))
                    }

                    AnimatedVisibility(
                        visible = showGuardianConfig,
                        enter = expandVertically(tween(180)) + fadeIn(tween(150)),
                        exit = shrinkVertically(tween(150)) + fadeOut(tween(120))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(13.dp))
                                .background(palette.surfaceElevated)
                                .border(1.dp, palette.border, RoundedCornerShape(13.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Threshold selector (2 / 3 / 4)
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("Rescue Threshold", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(2, 3, 4).forEach { n ->
                                        val sel = thresh == n
                                        Box(
                                            modifier = Modifier
                                                .primeClickable(RoundedCornerShape(8.dp), hapticsEnabled = settings.hapticsEnabled) { thresh = n }
                                                .background(if (sel) palette.accent else palette.surface, RoundedCornerShape(8.dp))
                                                .border(1.dp, if (sel) palette.accent else palette.border, RoundedCornerShape(8.dp))
                                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                        ) { Text("$n fails", color = if (sel) palette.onAccent else palette.textSecondary, fontSize = 10.5.sp, fontWeight = FontWeight.Bold) }
                                    }
                                }
                            }

                            // Boot timeout slider (60s - 180s)
                            Column {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Soft-Bootloop Timeout", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Text("${timeoutSec}s", color = palette.accent, fontSize = 12.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                                }
                                Slider(
                                    value = timeoutSec.toFloat(),
                                    onValueChange = { timeoutSec = (it / 5f).roundToInt() * 5 },
                                    valueRange = 60f..180f,
                                    colors = SliderDefaults.colors(thumbColor = palette.accent, activeTrackColor = palette.accent)
                                )
                            }

                            // Smart LKG Diff toggle
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Smart LKG Diff Quarantine", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Text("Disables newly installed modules first before full safe mode", color = palette.textMuted, fontSize = 10.5.sp)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                PrimeSwitch(smartLkg, { smartLkg = it }, settings.hapticsEnabled)
                            }

                            // Optional Volume-Down Panic toggle
                            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Volume-Down Early Panic Safe-Boot", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    Text("Hold Vol-Down during early boot (2s window) to disable modules", color = palette.textMuted, fontSize = 10.5.sp)
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                PrimeSwitch(volPanic, { volPanic = it }, settings.hapticsEnabled)
                            }
                        }
                    }

                    // Primary Guardian Action Buttons
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .weight(1.3f)
                                .height(42.dp)
                                .primeClickable(RoundedCornerShape(12.dp), enabled = !guardianBusy, hapticsEnabled = settings.hapticsEnabled, hapticType = PrimeHaptic.CONFIRM) {
                                    onInstallGuardian(thresh, timeoutSec, smartLkg, volPanic)
                                }
                                .background(palette.accent, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (guardianBusy) "Working..." else if (guardianStatus.installed) "UPDATE GUARDIAN" else "ARM GUARDIAN",
                                color = palette.onAccent, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.5.sp
                            )
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .primeClickable(RoundedCornerShape(12.dp), enabled = !guardianBusy, hapticsEnabled = settings.hapticsEnabled, onClick = onSaveLkgSnapshot)
                                .background(palette.surfaceElevated, RoundedCornerShape(12.dp))
                                .border(1.dp, palette.borderStrong, RoundedCornerShape(12.dp)),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.Save, null, tint = palette.accent, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Save LKG", color = palette.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Quarantine Recovery Banner (shown when modules were rescued!)
                    if (guardianStatus.quarantinedModules.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.warningSoft)
                                .border(1.dp, palette.warning.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Quarantined (${guardianStatus.quarantinedModules.size})", color = palette.warning, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                                Text(guardianStatus.quarantinedModules.joinToString(", "), color = palette.textSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                            }
                            Row(
                                modifier = Modifier
                                    .primeClickable(CircleShape, hapticsEnabled = settings.hapticsEnabled, hapticType = PrimeHaptic.CONFIRM, onClick = onRestoreQuarantined)
                                    .background(palette.warning, CircleShape)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Restore, null, tint = Color.White, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Restore", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Secondary Row: Rescue Logs + Refresh + Uninstall
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .primeClickable(RoundedCornerShape(10.dp), hapticsEnabled = settings.hapticsEnabled) { showRescueLogs = !showRescueLogs }
                                .background(palette.surfaceElevated, RoundedCornerShape(10.dp))
                                .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) { Text(if (showRescueLogs) "Hide Rescue Logs" else "Rescue Logs (${guardianStatus.recentRescueLogs.size})", color = palette.textSecondary, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold) }

                        PrimeCircleIconButton(
                            icon = Icons.Rounded.Refresh, contentDescription = "Refresh Guardian",
                            size = 32.dp, iconSize = 16.dp, hapticsEnabled = settings.hapticsEnabled, onClick = onRefreshGuardian
                        )
                        if (guardianStatus.installed || guardianStatus.postFsDataActive || guardianStatus.serviceWatchdogActive) {
                            PrimeCircleIconButton(
                                icon = Icons.Rounded.DeleteOutline, contentDescription = "Uninstall Guardian",
                                tint = palette.danger, containerColor = palette.dangerSoft, borderColor = palette.danger.copy(alpha = 0.4f),
                                size = 32.dp, iconSize = 16.dp, hapticsEnabled = settings.hapticsEnabled
                            ) { showUninstallConfirm = true }
                        }
                    }

                    AnimatedVisibility(visible = showRescueLogs) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(11.dp))
                                .background(palette.background)
                                .border(1.dp, palette.border, RoundedCornerShape(11.dp))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("GUARDIAN RESCUE LOG", color = palette.textMuted, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                Text(
                                    text = "Clear",
                                    color = palette.danger, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.primeClickable(RoundedCornerShape(6.dp), hapticsEnabled = settings.hapticsEnabled, onClick = onClearRescueLogs).padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            if (guardianStatus.recentRescueLogs.isEmpty()) {
                                Text("No rescue events recorded yet.", color = palette.textMuted, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                            } else {
                                guardianStatus.recentRescueLogs.takeLast(8).forEach { ln ->
                                    Text(ln, color = palette.textSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. PRIME ENGINE CONTROL MODULES (Modules #2 to #12 — System Engine & Guard Modules)
        item(key = "section_prime_modules") {
            Row(modifier = Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("PRIME ENGINE CONTROL MODULES", color = palette.textMuted, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp, modifier = Modifier.weight(1f))
                StatusPillBadge("14 MODULES", palette.accent, palette.accentSoft)
            }
        }

        // Module #2: ARM64 ELF Core & Temp Shredder
        item(key = "mod_elf_shredder") {
            PrimeEngineModuleCard(
                icon = Icons.Rounded.CleaningServices, tint = palette.accent,
                title = "ARM64 ELF Core & Temp Shredder",
                subtitle = "Decodes embedded .ko drivers in memory, executes via MT-parity root insmod, and zero-overwrites staged artifacts.",
                badge = if (settings.coreTempShredderEnabled) "SHRED ON" else "BASIC",
                checked = settings.coreTempShredderEnabled, hapticsEnabled = settings.hapticsEnabled,
                onToggle = onToggleCoreShredder
            )
        }

        // Module #3: Smart Auto-Profile Matcher v2
        item(key = "mod_smart_matcher") {
            PrimeEngineModuleCard(
                icon = Icons.Rounded.AutoAwesome, tint = palette.success,
                title = "Smart Auto-Profile Matcher v2",
                subtitle = "Automatically inspects kernel branch, ABI & embedded ELF vermagic to lock the optimal driver profile.",
                badge = if (settings.autoSelectMatchingProfile) "SMART" else "MANUAL",
                checked = settings.autoSelectMatchingProfile, hapticsEnabled = settings.hapticsEnabled,
                onToggle = onToggleAutoProfile
            )
        }

        // Module #4: Boot Auto-Start Engine
        item(key = "mod_auto_boot") {
            PrimeEngineModuleCard(
                icon = Icons.Rounded.AutoMode, tint = palette.accent,
                title = "Boot Auto-Start Engine",
                subtitle = "Deploys your selected driver ${settings.bootDelaySeconds}s after reboot with built-in Bootloop Watchdog safety.",
                badge = if (settings.autoStartWithBoot) "${settings.bootDelaySeconds}s DELAY" else "OFF",
                checked = settings.autoStartWithBoot, hapticsEnabled = settings.hapticsEnabled,
                onToggle = onToggleAutoBoot
            )
        }

        // Module #5: Session Guard
        item(key = "mod_session_guard") {
            PrimeEngineModuleCard(
                icon = Icons.Rounded.VerifiedUser, tint = palette.success,
                title = "Session Guard (dmesg + boot_id)",
                subtitle = "Prevents accidental double-loads across the entire boot session using live kernel proof & tmpfs boot_id lock.",
                badge = if (settings.sessionGuardEnabled) "ACTIVE" else "BYPASS",
                checked = settings.sessionGuardEnabled, hapticsEnabled = settings.hapticsEnabled,
                onToggle = onToggleSessionGuard
            )
        }

        // Module #6: Thermal Guard & Cooling Governor
        item(key = "mod_thermal_guard") {
            PrimeEngineModuleCard(
                icon = Icons.Rounded.Thermostat, tint = palette.warning,
                title = "Thermal Guard & Cooling Governor",
                subtitle = "Monitors SoC/battery temperature and steps CPU governor down cleanly when heat crosses ${settings.thermalThresholdC}°C.",
                badge = "${settings.thermalThresholdC}°C MAX",
                checked = settings.thermalGuardEnabled, hapticsEnabled = settings.hapticsEnabled,
                onToggle = onToggleThermalGuard
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(40, 44, 48, 52).forEach { deg ->
                        val sel = settings.thermalThresholdC == deg
                        Box(
                            modifier = Modifier
                                .primeClickable(CircleShape, hapticsEnabled = settings.hapticsEnabled) { onSetThermalThreshold(deg) }
                                .background(if (sel) palette.warningSoft else palette.surfaceElevated, CircleShape)
                                .border(1.dp, if (sel) palette.warning else palette.border, CircleShape)
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) { Text("${deg}°C", color = if (sel) palette.warning else palette.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace) }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .primeClickable(CircleShape, hapticsEnabled = settings.hapticsEnabled, hapticType = PrimeHaptic.CONFIRM, onClick = onRunThermalGuardNow)
                            .background(palette.accentSoft, CircleShape)
                            .border(1.dp, palette.accent.copy(alpha = 0.4f), CircleShape)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) { Text("Check Now", color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }

        // Module #7: ZRAM & VM Memory Optimizer
        item(key = "mod_memory_opt") {
            PrimeEngineModuleCard(
                icon = Icons.Rounded.Memory, tint = palette.accent,
                title = "ZRAM & VM Memory Optimizer",
                subtitle = "Tunes vm.swappiness (30), vfs_cache_pressure (60) and trims stale Linux page caches via Root.",
                badge = if (settings.memoryOptimizerEnabled) "TUNED" else "STOCK",
                checked = settings.memoryOptimizerEnabled, hapticsEnabled = settings.hapticsEnabled,
                onToggle = onToggleMemoryOptimizer
            )
        }

        // Module #8: I/O Scheduler & Read-Ahead Booster
        item(key = "mod_io_boost") {
            PrimeEngineModuleCard(
                icon = Icons.Rounded.Storage, tint = Color(0xFF0284C7),
                title = "I/O Scheduler & Read-Ahead Booster",
                subtitle = "Optimizes /sys/block/${ioState.blockDevice}/queue read_ahead_kb (${ioState.readAheadKb} KB) & disables iostats overhead.",
                badge = ioState.currentScheduler.uppercase().take(10),
                checked = settings.ioBoostEnabled, hapticsEnabled = settings.hapticsEnabled,
                onToggle = onToggleIoBoost
            )
        }

        // Module #9: Aggressive Deep Doze Optimizer
        item(key = "mod_agg_doze") {
            PrimeEngineModuleCard(
                icon = Icons.Rounded.BatterySaver, tint = palette.success,
                title = "Aggressive Deep Doze Optimizer",
                subtitle = "Engages Android deep deviceidle via Root to reduce standby background battery drain.",
                badge = if (settings.aggressiveDozeEnabled) "DEEP IDLE" else "NORMAL",
                checked = settings.aggressiveDozeEnabled, hapticsEnabled = settings.hapticsEnabled,
                onToggle = onToggleAggressiveDoze
            )
        }

        // Module #10: TCP Congestion & DNS Latency Tuner
        item(key = "mod_net_tuner") {
            PrimeEngineModuleCard(
                icon = Icons.Rounded.NetworkCheck, tint = Color(0xFF4F46E5),
                title = "TCP Congestion & DNS Latency Tuner",
                subtitle = "Active TCP: ${networkState.currentCongestion.uppercase()} • Flushes DNS/ARP caches and switches kernel TCP congestion control.",
                badge = networkState.currentCongestion.uppercase(),
                checked = settings.networkTunerEnabled, hapticsEnabled = settings.hapticsEnabled,
                onToggle = onToggleNetworkTuner
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val algos = networkState.availableCongestions.ifEmpty { listOf("cubic", "bbr", "reno") }
                    algos.take(5).forEach { algo ->
                        val active = algo.equals(networkState.currentCongestion, true)
                        Box(
                            modifier = Modifier
                                .primeClickable(CircleShape, hapticsEnabled = settings.hapticsEnabled, hapticType = PrimeHaptic.CONFIRM) { onApplyTcpAlgo(algo) }
                                .background(if (active) palette.accentSoft else palette.surfaceElevated, CircleShape)
                                .border(1.dp, if (active) palette.accent else palette.border, CircleShape)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) { Text(algo, color = if (active) palette.accent else palette.textSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold) }
                    }
                    Box(
                        modifier = Modifier
                            .primeClickable(CircleShape, hapticsEnabled = settings.hapticsEnabled, onClick = onFlushNetwork)
                            .background(palette.surfaceElevated, CircleShape)
                            .border(1.dp, palette.borderStrong, CircleShape)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) { Text("Flush DNS", color = palette.textPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }

        // Module #11: Kernel Oops / Panic Log Watcher
        item(key = "mod_panic_watcher") {
            PrimeEngineModuleCard(
                icon = Icons.Rounded.BugReport, tint = palette.danger,
                title = "Kernel Oops / Panic Log Watcher",
                subtitle = "Scans live dmesg ring buffer for kernel oops, call traces, soft lockups & memory faults.",
                badge = if (healthScan != null) "${healthScan.oopsCount} ALERTS" else "READY",
                checked = settings.panicWatcherEnabled, hapticsEnabled = settings.hapticsEnabled,
                onToggle = onTogglePanicWatcher
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (healthScan != null) "Last scan ${healthScan.scannedAt} • ${healthScan.oopsCount} critical hit(s)" else "Tap Scan to inspect live dmesg",
                            color = palette.textMuted, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .primeClickable(CircleShape, hapticsEnabled = settings.hapticsEnabled, onClick = onScanKernelHealth)
                                .background(palette.accentSoft, CircleShape)
                                .border(1.dp, palette.accent.copy(alpha = 0.4f), CircleShape)
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) { Text("Scan Now", color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                    }
                    if (healthScan != null && healthScan.oopsLines.isNotEmpty()) {
                        Column(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(palette.background).border(1.dp, palette.danger.copy(alpha = 0.35f), RoundedCornerShape(10.dp)).padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            healthScan.oopsLines.takeLast(4).forEach { ln ->
                                Text(ln, color = palette.danger, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }
            }
        }

        // Module #12: SELinux & AVC Denial Monitor
        item(key = "mod_avc_monitor") {
            PrimeEngineModuleCard(
                icon = Icons.Rounded.Shield, tint = palette.warning,
                title = "SELinux & AVC Denial Monitor",
                subtitle = "Tracks recent 'avc: denied' kernel policy denials so you can diagnose blocked root scripts quickly.",
                badge = if (healthScan != null) "${healthScan.avcDenialCount} AVC" else "IDLE",
                checked = settings.avcMonitorEnabled, hapticsEnabled = settings.hapticsEnabled,
                onToggle = onToggleAvcMonitor
            ) {
                if (healthScan != null && healthScan.avcLines.isNotEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(palette.background).border(1.dp, palette.border, RoundedCornerShape(10.dp)).padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        healthScan.avcLines.takeLast(4).forEach { ln ->
                            Text(ln, color = palette.warning, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
        }


        // Charging Control Policy Notice (Removed for Hardware Safety)
        item(key = "mod_charging_policy") {
            PrimeCard(borderColor = palette.border) {
                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(palette.surfaceElevated)
                            .border(1.dp, palette.border, RoundedCornerShape(11.dp)),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.BatteryChargingFull, null, tint = palette.textMuted, modifier = Modifier.size(18.dp)) }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Charging Sysfs Control (Removed for Safety)", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text("Vendor PMIC charging nodes vary dangerously across OEMs; read-only battery telemetry remains available in Device Audit.", color = palette.textMuted, fontSize = 10.5.sp, lineHeight = 15.sp)
                    }
                }
            }
        }

        // Module #14: ZRAM Compression & Swap Inspector
        item(key = "mod_zram_tuner") {
            PrimeCard {
                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(palette.accentSoft)
                            .border(1.dp, palette.accent.copy(alpha = 0.34f), RoundedCornerShape(11.dp)),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.Memory, null, tint = palette.accent, modifier = Modifier.size(18.dp)) }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("ZRAM Compression Engine", color = palette.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPillBadge("${zramState.sizeMb} MB", palette.accent, palette.accentSoft)
                            StatusPillBadge(zramState.currentAlgo.uppercase(), palette.success, palette.successSoft)
                        }
                        if (zramState.availableAlgos.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Supported: ${zramState.availableAlgos.joinToString(", ")}", color = palette.textMuted, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
        }

        // Module #15: ART / Dalvik Dex2Oat Optimizer
        item(key = "mod_dex2oat") {
            PrimeCard {
                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(36.dp).clip(RoundedCornerShape(11.dp)).background(Color(0x1F4F46E5))
                            .border(1.dp, Color(0x554F46E5), RoundedCornerShape(11.dp)),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.RocketLaunch, null, tint = Color(0xFF4F46E5), modifier = Modifier.size(18.dp)) }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("ART / Dalvik Dex2Oat Optimizer", color = palette.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                        Text("Triggers Android's background dexopt compiler via Root for faster app launches.", color = palette.textSecondary, fontSize = 11.sp, lineHeight = 15.sp)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .primeClickable(CircleShape, hapticsEnabled = settings.hapticsEnabled, hapticType = PrimeHaptic.CONFIRM, onClick = onRunDex2Oat)
                            .background(palette.accentSoft, CircleShape)
                            .border(1.dp, palette.accent.copy(alpha = 0.45f), CircleShape)
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                    ) { Text("Optimize", color = palette.accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }

        // 4. LIVE INSTALLED ROOT MODULES (/data/adb/modules) + Guardian Whitelist Shield!
        item(key = "section_installed_root_mods") {
            Row(modifier = Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("INSTALLED ROOT MODULES (/data/adb/modules)", color = palette.textMuted, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                    Text("Toggle enable/disable or tap shield to whitelist in Bootloop Guardian", color = palette.textMuted, fontSize = 10.sp)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Row(
                    modifier = Modifier
                        .primeClickable(CircleShape, hapticsEnabled = settings.hapticsEnabled, onClick = onRefreshRootModules)
                        .background(palette.surfaceElevated, CircleShape)
                        .border(1.dp, palette.borderStrong, CircleShape)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Refresh, null, tint = palette.accent, modifier = Modifier.size(13.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Scan", color = palette.accent, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        item(key = "install_module_zip_card") {
            PrimeCard(borderColor = palette.accent.copy(alpha = 0.4f)) {
                Column(modifier = Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.FileUpload, null, tint = palette.accent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Install Module (.plmod / .zip)", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text("Signed .plmod verified via key registry; unsigned ZIPs require Review-Only", color = palette.textMuted, fontSize = 10.5.sp)
                        }
                        Box(
                            modifier = Modifier
                                .primeClickable(CircleShape, hapticsEnabled = settings.hapticsEnabled, hapticType = PrimeHaptic.CONFIRM) {
                                    modZipPicker.launch(arrayOf("application/zip", "*/*"))
                                }
                                .background(palette.accent, CircleShape)
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) { Text("Flash ZIP", color = palette.onAccent, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold) }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(palette.surfaceElevated)
                            .border(1.dp, palette.border, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Allow Unverified Review-Only Mode", color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text("OFF by default: unsigned/untrusted ZIPs are rejected unless enabled", color = palette.textMuted, fontSize = 9.5.sp)
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        PrimeSwitch(settings.allowUnverifiedModuleReviewOnly, onToggleUnverifiedModuleReview, settings.hapticsEnabled)
                    }
                    if (moduleFlashMsg.isNotBlank()) {
                        Text(moduleFlashMsg, color = palette.accent, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }
        }

        if (loadingRootModules && installedRootModules.isEmpty()) {
            item(key = "loading_root_mods") {
                PrimeCard {
                    Row(modifier = Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Extension, null, tint = palette.accent, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Scanning /data/adb/modules...", color = palette.accent, fontSize = 12.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        } else if (installedRootModules.isEmpty()) {
            item(key = "no_root_mods") {
                PrimeCard {
                    Row(modifier = Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                        Image(painter = painterResource(id = R.drawable.ic_prime_emblem_small), contentDescription = null, modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("No Magisk / Magisk Delta / KernelSU / APatch modules found in /data/adb/modules (or tap Scan).", color = palette.textMuted, fontSize = 12.sp)
                    }
                }
            }
        } else {
            items(installedRootModules.size, key = { idx -> "rmod_${installedRootModules[idx].id}" }) { idx ->
                val mod = installedRootModules[idx]
                val isWhitelisted = mod.id in guardianStatus.whitelistedModules
                PrimeCard(borderColor = if (mod.enabled) palette.border else palette.warning.copy(alpha = 0.45f)) {
                    Row(modifier = Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mod.name,
                                color = palette.textPrimary,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .widthIn(max = 148.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(palette.surfaceElevated)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(mod.version, color = palette.accent, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text(mod.author, color = palette.textMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            }
                            if (mod.description.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(mod.description, color = palette.textSecondary, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 15.sp)
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        PrimeCircleIconButton(
                            icon = if (isWhitelisted) Icons.Rounded.GppGood else Icons.Rounded.Security,
                            contentDescription = "Whitelist in Bootloop Guardian",
                            tint = if (isWhitelisted) palette.success else palette.textMuted,
                            containerColor = if (isWhitelisted) palette.successSoft else palette.surfaceElevated,
                            borderColor = if (isWhitelisted) palette.success.copy(alpha = 0.45f) else palette.border,
                            size = 32.dp,
                            iconSize = 16.dp,
                            hapticsEnabled = settings.hapticsEnabled
                        ) { onToggleWhitelistModule(mod.id, !isWhitelisted) }
                        Spacer(modifier = Modifier.width(8.dp))
                        PrimeSwitch(checked = mod.enabled, onCheckedChange = { onToggleRootModule(mod.id, it) }, hapticsEnabled = settings.hapticsEnabled)
                    }
                }
            }
        }
    }

    if (showUninstallConfirm) {
        ConfirmRiskActionModal(
            title = "Uninstall Bootloop Guardian?",
            impactSummary = "Removes /data/adb/post-fs-data.d/00_prime_bootguard.sh, service.d watchdog & rescue configuration. Your installed root modules will remain untouched.",
            confirmLabel = "UNINSTALL",
            isDanger = true,
            hapticsEnabled = settings.hapticsEnabled,
            onConfirm = onUninstallGuardian,
            onDismiss = { showUninstallConfirm = false }
        )
    }
}

@Composable
private fun GuardMiniStat(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    val palette = LocalPrimePalette.current
    val context = LocalContext.current
    val modZipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            var name = "root_module.zip"
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) name = c.getString(idx) ?: name
            }
            onInstallModuleZip(uri, name)
        }
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surfaceElevated)
            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
            .padding(vertical = 7.dp, horizontal = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, color = palette.textMuted, fontSize = 8.5.sp, fontFamily = FontFamily.Monospace, maxLines = 1)
        Spacer(modifier = Modifier.height(2.dp))
        Text(value, color = color, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace, maxLines = 1)
    }
}

@Composable
private fun PrimeEngineModuleCard(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    badge: String,
    checked: Boolean,
    hapticsEnabled: Boolean,
    onToggle: (Boolean) -> Unit,
    extraContent: (@Composable () -> Unit)? = null
) {
    val palette = LocalPrimePalette.current
    val context = LocalContext.current
    val modZipPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            var name = "root_module.zip"
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && c.moveToFirst()) name = c.getString(idx) ?: name
            }
            onInstallModuleZip(uri, name)
        }
    }
    PrimeCard(borderColor = if (checked) tint.copy(alpha = 0.42f) else palette.border) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(tint.copy(alpha = 0.14f))
                        .border(1.dp, tint.copy(alpha = 0.34f), RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center
                ) { Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp)) }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, color = palette.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(modifier = Modifier.height(3.dp))
                    Box(modifier = Modifier.clip(RoundedCornerShape(5.dp)).background(tint.copy(alpha = 0.13f)).padding(horizontal = 6.dp, vertical = 1.5.dp)) {
                        Text(badge, color = tint, fontSize = 8.5.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace, maxLines = 1)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(subtitle, color = palette.textSecondary, fontSize = 11.sp, lineHeight = 15.5.sp)
                }
                Spacer(modifier = Modifier.width(8.dp))
                PrimeSwitch(checked = checked, onCheckedChange = onToggle, hapticsEnabled = hapticsEnabled)
            }
            if (extraContent != null) {
                extraContent()
            }
        }
    }
}
