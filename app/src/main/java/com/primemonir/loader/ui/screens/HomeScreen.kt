package com.primemonir.loader.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primemonir.loader.core.CompatibilityState
import com.primemonir.loader.core.CpuState
import com.primemonir.loader.core.DriverProfile
import com.primemonir.loader.core.LoaderPhase
import com.primemonir.loader.core.LogEntry
import com.primemonir.loader.core.ProfileCompatibility
import com.primemonir.loader.core.ProfileSourceType
import com.primemonir.loader.core.RootEnvironment
import com.primemonir.loader.core.RootPersistenceType
import com.primemonir.loader.core.UpdateStatus
import com.primemonir.loader.core.UserSettings
import com.primemonir.loader.ui.components.LiveLogConsoleCard
import com.primemonir.loader.ui.components.PrimeCard
import com.primemonir.loader.ui.components.PrimeCircleIconButton
import com.primemonir.loader.ui.components.PrimeHaptic
import com.primemonir.loader.ui.components.StatusPillBadge
import com.primemonir.loader.ui.components.primeClickable
import com.primemonir.loader.ui.strings.PrimeStrings
import com.primemonir.loader.ui.theme.LocalPrimePalette
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun HomeScreen(
    env: RootEnvironment,
    cpuState: CpuState,
    profiles: List<DriverProfile>,
    selectedProfile: DriverProfile?,
    compatibility: ProfileCompatibility,
    phase: LoaderPhase,
    lastDurationMs: Long,
    activeSinceMillis: Long,
    checkingDriver: Boolean,
    logs: List<LogEntry>,
    consoleExpanded: Boolean,
    updateStatus: UpdateStatus,
    guardianArmed: Boolean,
    settings: UserSettings,
    strings: PrimeStrings,
    listState: LazyListState,
    onRefreshEnv: () -> Unit,
    onOpenDeviceTab: () -> Unit,
    onSelectProfile: (String) -> Unit,
    onImportPayload: (Uri, String) -> Unit,
    onRemoveCustomPayload: () -> Unit,
    onInitializeClick: () -> Unit,
    onQuickDeepCheck: () -> Unit,
    onToggleConsole: () -> Unit,
    onClearLogs: () -> Unit,
    onExportLogsFile: () -> Unit,
    onInstallUpdate: () -> Unit
) {
    val palette = LocalPrimePalette.current
    val context = LocalContext.current
    var showProfilePicker by remember { mutableStateOf(false) }
    val gap = if (settings.compactDensity) 10.dp else 14.dp

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            var name = "custom_driver.ko.sh"
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) name = cursor.getString(idx) ?: name
            }
            onImportPayload(uri, name)
        }
    }

    val ramTempText = buildString {
        if (env.telemetry.ramTotalMb > 0) {
            append(String.format(Locale.US, "%.1f/%.1fG", env.telemetry.ramUsedMb / 1024f, env.telemetry.ramTotalMb / 1024f))
        }
        val temp = when { cpuState.cpuTempC > 0f -> cpuState.cpuTempC; env.telemetry.cpuTempC > 0f -> env.telemetry.cpuTempC; else -> env.telemetry.batteryTempC }
        if (temp > 0f) {
            if (isNotEmpty()) append(" • ")
            append(String.format(Locale.US, "%.0f°C", temp))
        }
        if (isEmpty()) append(env.telemetry.uptimeLabel)
    }

    val rootPersistShort = when (env.rootPersistence) {
        RootPersistenceType.PERMANENT -> "Perm"
        RootPersistenceType.TEMPORARY_LKM_JAILBREAK -> "Temp/JB"
        else -> ""
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        // 1. Executive Device Greeting & Quick Actions
        item(key = "hero_title") {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = env.deviceModel,
                            color = palette.textPrimary,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = (-0.4).sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (guardianArmed) {
                            StatusPillBadge("GUARD ON", palette.success, palette.successSoft)
                        }
                    }
                    val speedSuffix = if (env.probeDurationMs > 0L) " • ${env.probeDurationMs}ms" else ""
                    Text(
                        text = "${env.androidVersion} • ${strings.homeSubtitle}$speedSuffix",
                        color = palette.textSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                PrimeCircleIconButton(
                    icon = Icons.Rounded.PhoneAndroid,
                    contentDescription = "Device Audit",
                    tint = palette.accent,
                    containerColor = palette.accentSoft,
                    borderColor = palette.accent.copy(alpha = 0.35f),
                    size = 38.dp,
                    iconSize = 18.dp,
                    hapticsEnabled = settings.hapticsEnabled,
                    onClick = onOpenDeviceTab
                )
                Spacer(modifier = Modifier.width(7.dp))
                PrimeCircleIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Refresh",
                    tint = palette.textSecondary,
                    containerColor = palette.surface,
                    borderColor = palette.borderStrong,
                    size = 38.dp,
                    iconSize = 18.dp,
                    hapticsEnabled = settings.hapticsEnabled,
                    onClick = onRefreshEnv
                )
            }
        }

        // 2. Live Auto-Update Banner (only appears when update detected / installing)
        if (updateStatus.hasUpdate || updateStatus.downloading || updateStatus.installing) {
            item(key = "live_update_banner") {
                PrimeCard(borderColor = palette.success.copy(alpha = 0.65f), containerColor = palette.successSoft) {
                    Column(modifier = Modifier.fillMaxWidth().padding(13.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.SystemUpdate, null, tint = palette.success, modifier = Modifier.size(19.dp))
                            Spacer(modifier = Modifier.width(9.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Update ${updateStatus.latestTag} Available", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                Text(updateStatus.message, color = palette.textSecondary, fontSize = 11.sp)
                            }
                            if (!updateStatus.downloading && !updateStatus.installing && updateStatus.apkDownloadUrl.isNotBlank()) {
                                Box(
                                    modifier = Modifier
                                        .primeClickable(CircleShape, hapticsEnabled = settings.hapticsEnabled, hapticType = PrimeHaptic.CONFIRM, onClick = onInstallUpdate)
                                        .background(palette.success, CircleShape)
                                        .padding(horizontal = 13.dp, vertical = 6.dp)
                                ) { Text("Install", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold) }
                            }
                        }
                        if (updateStatus.downloading || updateStatus.installing) {
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { updateStatus.downloadProgress / 100f },
                                color = palette.success, trackColor = palette.surface,
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape)
                            )
                        }
                    }
                }
            }
        }

        // 3. 2x2 Hardware & Root Telemetry Grid
        item(key = "status_grid") {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    val rootVal = if (rootPersistShort.isNotBlank()) "${env.rootManager} ($rootPersistShort)" else env.rootManager
                    TelemetryMiniCard(
                        icon = Icons.Rounded.Security,
                        label = strings.cardRoot,
                        value = rootVal,
                        accent = if (env.isRootGranted) palette.success else palette.warning,
                        hapticsEnabled = settings.hapticsEnabled,
                        onClick = onOpenDeviceTab,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryMiniCard(
                        icon = Icons.Rounded.Memory,
                        label = strings.cardKernel,
                        value = "${env.kernelBranch.ifBlank { "..." }} • ${if (env.isGki) "GKI" else env.architecture.substringBefore('-')}",
                        accent = palette.accent,
                        hapticsEnabled = settings.hapticsEnabled,
                        onClick = onOpenDeviceTab,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    TelemetryMiniCard(
                        icon = Icons.Rounded.Shield,
                        label = strings.cardSelinux,
                        value = env.seLinuxMode,
                        accent = if (env.seLinuxMode.equals("Enforcing", true)) palette.warning else palette.success,
                        hapticsEnabled = settings.hapticsEnabled,
                        onClick = onOpenDeviceTab,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryMiniCard(
                        icon = Icons.Rounded.Speed,
                        label = strings.cardRam,
                        value = ramTempText,
                        accent = palette.textSecondary,
                        hapticsEnabled = settings.hapticsEnabled,
                        onClick = onOpenDeviceTab,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 4. Smart Profile Matcher v2 Selector Card
        item(key = "profile_selector") {
            PrimeCard(hapticsEnabled = settings.hapticsEnabled, onClick = { showProfilePicker = !showProfilePicker }) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Tune, null, tint = palette.accent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(strings.profileSectionTitle, color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        val (cCol, cSoft) = when (compatibility.state) {
                            CompatibilityState.EXACT_RELEASE_VERIFIED -> palette.success to palette.successSoft
                            CompatibilityState.NOT_TESTED -> palette.warning to palette.warningSoft
                            CompatibilityState.INCOMPATIBLE -> palette.danger to palette.dangerSoft
                            CompatibilityState.UNKNOWN -> palette.textMuted to palette.surfaceElevated
                        }
                        StatusPillBadge(
                            text = compatibility.matchBadge,
                            color = cCol,
                            softBg = cSoft
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = if (showProfilePicker) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(9.dp))
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = selectedProfile?.name ?: "Smart Auto-Match Kernel Driver",
                                color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = selectedProfile?.description ?: "",
                                color = palette.textMuted, fontSize = 11.sp, maxLines = 2, lineHeight = 15.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            modifier = Modifier
                                .primeClickable(RoundedCornerShape(11.dp), hapticsEnabled = settings.hapticsEnabled) {
                                    filePicker.launch(arrayOf("*/*"))
                                }
                                .background(palette.surfaceElevated, RoundedCornerShape(11.dp))
                                .border(1.dp, palette.borderStrong, RoundedCornerShape(11.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.FileUpload, null, tint = palette.accent, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(strings.importPayload, color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }

                    AnimatedVisibility(
                        visible = showProfilePicker,
                        enter = expandVertically(tween(180)) + fadeIn(tween(160)),
                        exit = shrinkVertically(tween(150)) + fadeOut(tween(120))
                    ) {
                        Column(modifier = Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            profiles.forEach { prof ->
                                val isSel = prof.id == selectedProfile?.id
                                val sizeKb = if (prof.sizeBytes > 0L) " • ${prof.sizeBytes / 1024} KB" else ""
                                val isExactBranch = prof.sourceType == ProfileSourceType.BUNDLED_ASSET &&
                                    prof.targetKernelPrefix.equals(env.kernelBranch, true)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .primeClickable(RoundedCornerShape(12.dp), hapticsEnabled = settings.hapticsEnabled) {
                                            onSelectProfile(prof.id)
                                            showProfilePicker = false
                                        }
                                        .background(if (isSel) palette.accentSoft else palette.surfaceElevated, RoundedCornerShape(12.dp))
                                        .border(1.dp, if (isSel) palette.accent else palette.border, RoundedCornerShape(12.dp))
                                        .padding(11.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(prof.name, color = if (isSel) palette.accent else palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (isExactBranch) {
                                                Icon(Icons.Rounded.AutoAwesome, null, tint = palette.success, modifier = Modifier.size(13.dp))
                                            }
                                        }
                                        Text("Target: ${prof.targetKernelPrefix} • ${prof.targetArch}$sizeKb", color = palette.textMuted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                                    }
                                    if (prof.sourceType == ProfileSourceType.CUSTOM_FILE) {
                                        PrimeCircleIconButton(
                                            icon = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Remove Custom Payload",
                                            tint = palette.danger,
                                            containerColor = palette.dangerSoft,
                                            borderColor = palette.danger.copy(alpha = 0.35f),
                                            size = 28.dp,
                                            iconSize = 15.dp,
                                            hapticsEnabled = settings.hapticsEnabled,
                                            onClick = onRemoveCustomPayload
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                    }
                                    if (isSel) Icon(Icons.Rounded.CheckCircle, null, tint = palette.accent, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. Upgraded Concentric Reactor-Ring Master Action Zone
        item(key = "master_action") {
            MasterReactorActionZone(
                phase = phase,
                lastDurationMs = lastDurationMs,
                activeSinceMillis = activeSinceMillis,
                kernelBranch = env.kernelBranch,
                checkingDriver = checkingDriver,
                strings = strings,
                hapticsEnabled = settings.hapticsEnabled,
                onClick = onInitializeClick,
                onQuickDeepCheck = onQuickDeepCheck
            )
        }

        // 6. Isolated-Scroll Runtime Log Console
        item(key = "live_console") {
            LiveLogConsoleCard(
                logs = logs,
                title = strings.liveConsoleTitle,
                expandLabel = strings.expandConsole,
                collapseLabel = strings.collapseConsole,
                typingSpeed = settings.logTypingSpeed,
                showMilliseconds = settings.showLogMilliseconds,
                fontSizeSp = settings.consoleFontSizeSp,
                expanded = consoleExpanded,
                hapticsEnabled = settings.hapticsEnabled,
                onToggleExpand = onToggleConsole,
                onClear = onClearLogs,
                onSaveToFile = onExportLogsFile
            )
        }
    }
}

@Composable
private fun TelemetryMiniCard(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    hapticsEnabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPrimePalette.current
    PrimeCard(modifier = modifier, hapticsEnabled = hapticsEnabled, onClick = onClick) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(22.dp).clip(RoundedCornerShape(7.dp)).background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) { Icon(icon, null, tint = accent, modifier = Modifier.size(13.dp)) }
                Spacer(modifier = Modifier.width(6.dp))
                Text(label, color = palette.textMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                color = palette.textPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MasterReactorActionZone(
    phase: LoaderPhase,
    lastDurationMs: Long,
    activeSinceMillis: Long,
    kernelBranch: String,
    checkingDriver: Boolean,
    strings: PrimeStrings,
    hapticsEnabled: Boolean,
    onClick: () -> Unit,
    onQuickDeepCheck: () -> Unit
) {
    val palette = LocalPrimePalette.current
    val infinite = rememberInfiniteTransition(label = "reactorLoop")
    val breathe by infinite.animateFloat(0.93f, 1.04f, infiniteRepeatable(tween(1900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breathe")
    val sweepAngle by infinite.animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart), label = "sweep")
    val outerOrbit by infinite.animateFloat(360f, 0f, infiniteRepeatable(tween(5200, easing = LinearEasing), RepeatMode.Restart), label = "outerOrbit")

    val ringColor by animateColorAsState(
        targetValue = when (phase) {
            LoaderPhase.ACTIVE -> palette.success
            LoaderPhase.SCANNING -> palette.warning
            LoaderPhase.DEPLOYING -> palette.accent
            LoaderPhase.ERROR -> palette.danger
            LoaderPhase.STANDBY -> palette.accent
        },
        animationSpec = tween(220),
        label = "ringCol"
    )

    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(phase, activeSinceMillis) {
        while (phase == LoaderPhase.ACTIVE && activeSinceMillis > 0L) {
            nowMs = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val uptimeStr = if (phase == LoaderPhase.ACTIVE && activeSinceMillis > 0L) {
        val sec = ((nowMs - activeSinceMillis) / 1000L).coerceAtLeast(0L)
        String.format(Locale.US, "Verified Active • Session %02d:%02d", sec / 60, sec % 60)
    } else if (lastDurationMs > 0L) "Last load: ${lastDurationMs}ms • Kernel $kernelBranch"
    else "MT-Speed Direct ELF Engine • Kernel $kernelBranch"

    val mainLabel = when (phase) {
        LoaderPhase.STANDBY -> strings.btnInitialize
        LoaderPhase.SCANNING -> strings.btnScanning
        LoaderPhase.DEPLOYING -> strings.btnDeploying
        LoaderPhase.ACTIVE -> strings.btnCoreActive
        LoaderPhase.ERROR -> strings.btnInitialize
    }

    PrimeCard(borderColor = ringColor.copy(alpha = if (phase == LoaderPhase.ACTIVE) 0.55f else 0.25f)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 22.dp, horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(188.dp)
                    .primeClickable(
                        shape = CircleShape,
                        enabled = phase != LoaderPhase.SCANNING && phase != LoaderPhase.DEPLOYING,
                        hapticsEnabled = hapticsEnabled,
                        hapticType = PrimeHaptic.CONFIRM,
                        pressScale = 0.94f,
                        rippleColor = ringColor.copy(alpha = 0.28f),
                        onClick = onClick
                    ),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val maxR = size.minDimension / 2f

                    // Ambient radial energy aura
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(ringColor.copy(alpha = 0.22f), ringColor.copy(alpha = 0.04f), Color.Transparent),
                            center = Offset(cx, cy),
                            radius = maxR * if (phase == LoaderPhase.STANDBY) breathe else 1f
                        ),
                        radius = maxR,
                        center = Offset(cx, cy)
                    )

                    // Outer segmented reactor ticks (24 ticks)
                    val tickOuter = maxR - 3.dp.toPx()
                    val tickInner = maxR - 7.5.dp.toPx()
                    for (i in 0 until 24) {
                        val deg = i * 15.0
                        val rad = deg * PI / 180.0
                        val alpha = if (i % 3 == 0) 0.45f else 0.18f
                        drawLine(
                            color = ringColor.copy(alpha = alpha),
                            start = Offset(cx + (tickInner * cos(rad)).toFloat(), cy + (tickInner * sin(rad)).toFloat()),
                            end = Offset(cx + (tickOuter * cos(rad)).toFloat(), cy + (tickOuter * sin(rad)).toFloat()),
                            strokeWidth = if (i % 3 == 0) 1.8.dp.toPx() else 1.1.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }

                    // Counter-rotating precision orbital arcs
                    val arcInset = 11.dp.toPx()
                    val arcSz = Size(size.width - arcInset * 2, size.height - arcInset * 2)
                    drawArc(ringColor.copy(alpha = 0.45f), outerOrbit, 68f, false, Offset(arcInset, arcInset), arcSz, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round))
                    drawArc(ringColor.copy(alpha = 0.28f), outerOrbit + 180f, 54f, false, Offset(arcInset, arcInset), arcSz, style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))

                    // Primary reactor ring
                    val innerInset = 18.dp.toPx()
                    val innerSz = Size(size.width - innerInset * 2, size.height - innerInset * 2)
                    val strokeW = 3.6.dp.toPx()
                    drawCircle(ringColor.copy(alpha = 0.22f), maxR - innerInset, style = Stroke(strokeW))

                    if (phase == LoaderPhase.SCANNING || phase == LoaderPhase.DEPLOYING) {
                        drawArc(ringColor, sweepAngle, 126f, false, Offset(innerInset, innerInset), innerSz, style = Stroke(strokeW + 1.2.dp.toPx(), cap = StrokeCap.Round))
                    } else if (phase == LoaderPhase.ACTIVE) {
                        drawCircle(ringColor, maxR - innerInset, style = Stroke(strokeW))
                    }
                }

                // Core tactile reactor core button
                Column(
                    modifier = Modifier
                        .size(134.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(
                                listOf(palette.surface, palette.surfaceElevated)
                            )
                        )
                        .border(1.8.dp, ringColor.copy(alpha = 0.60f), CircleShape),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (phase == LoaderPhase.ACTIVE) Icons.Rounded.CheckCircle else Icons.Rounded.PowerSettingsNew,
                        contentDescription = null,
                        tint = ringColor,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = mainLabel,
                        color = palette.textPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.9.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(uptimeStr, color = palette.textSecondary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            Spacer(modifier = Modifier.height(11.dp))

            Row(
                modifier = Modifier
                    .primeClickable(CircleShape, enabled = !checkingDriver, hapticsEnabled = hapticsEnabled, onClick = onQuickDeepCheck)
                    .background(palette.surfaceElevated, CircleShape)
                    .border(1.dp, palette.borderStrong, CircleShape)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Radar, null, tint = palette.accent, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (checkingDriver) "Checking..." else strings.deepCheckTitle,
                    color = palette.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
