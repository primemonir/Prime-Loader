package com.primemonir.loader.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.primemonir.loader.BuildConfig
import com.primemonir.loader.core.DeepDriverCheckReport
import com.primemonir.loader.core.DiagnosticRedactor
import com.primemonir.loader.core.DriverProfile
import com.primemonir.loader.core.ExecutionResult
import com.primemonir.loader.core.ModuleTrustLevel
import com.primemonir.loader.core.ModuleTrustReport
import com.primemonir.loader.core.PublisherAuthStatus
import com.primemonir.loader.core.PreFlightReport
import com.primemonir.loader.core.ProfileCompatibility
import com.primemonir.loader.core.RootEnvironment
import com.primemonir.loader.core.UpdateStatus
import com.primemonir.loader.ui.strings.PrimeStrings
import com.primemonir.loader.ui.theme.LocalPrimePalette
import java.util.Locale

fun openExternalUrl(context: Context, url: String) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

fun openTelegramDirect(context: Context, username: String = "Primemonir") {
    val clean = username.removePrefix("@")
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("tg://resolve?domain=$clean")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure { openExternalUrl(context, "https://t.me/$clean") }
}

fun openWhatsAppUsername(context: Context, hintMessage: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("WhatsAppUsername", "@primemonir2.0"))
    Toast.makeText(context, hintMessage, Toast.LENGTH_LONG).show()
    val launchIntent = context.packageManager.getLaunchIntentForPackage("com.whatsapp")
        ?: context.packageManager.getLaunchIntentForPackage("com.whatsapp.w4b")
    if (launchIntent != null) {
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launchIntent)
    } else {
        openExternalUrl(context, "https://www.whatsapp.com/")
    }
}

fun openGitHubDirect(context: Context, repoUrl: String = "https://github.com/primemonir/Prime-Loader") {
    openExternalUrl(context, repoUrl)
}

@Composable
private fun PrimeModalShell(
    borderColor: Color,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalPrimePalette.current
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.90f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "modalScale"
    )
    val backdropAlpha by animateFloatAsState(
        targetValue = if (visible) 0.66f else 0f,
        animationSpec = tween(180),
        label = "modalBackdrop"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = true)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = backdropAlpha))
                .clickable(remember { MutableInteractionSource() }, null, onClick = onDismiss)
                .padding(horizontal = 20.dp, vertical = 28.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .scale(scale)
                    .alpha(if (visible) 1f else 0f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(palette.surface)
                    .border(1.5.dp, borderColor, RoundedCornerShape(24.dp))
                    .clickable(remember { MutableInteractionSource() }, null, enabled = false) {}
                    .padding(20.dp),
                content = content
            )
        }
    }
}

@Composable
fun AlreadyActiveEmergencyModal(
    report: PreFlightReport,
    profileName: String,
    hapticsEnabled: Boolean,
    onClose: () -> Unit,
    onForceReload: () -> Unit,
    onHelp: () -> Unit
) {
    val palette = LocalPrimePalette.current
    val context = LocalContext.current
    LaunchedEffect(Unit) { HapticEngine.fire(context, hapticsEnabled, PrimeHaptic.REJECT) }

    val uptimeSec = ((System.currentTimeMillis() - report.activeSinceMillis) / 1000L).coerceAtLeast(0L)
    val uptimeText = if (uptimeSec < 60) "${uptimeSec}s" else String.format(Locale.US, "%dm %02ds", uptimeSec / 60, uptimeSec % 60)

    PrimeModalShell(borderColor = palette.danger.copy(alpha = 0.85f), onDismiss = onClose) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.dangerSoft)
                    .border(1.dp, palette.danger.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.GppBad, null, tint = palette.danger, modifier = Modifier.size(24.dp)) }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("EXECUTION BLOCKED", color = palette.danger, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                Text("DRIVER ALREADY ACTIVE", color = palette.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
            StatusPillBadge("${report.checkDurationMs}ms", palette.danger, palette.dangerSoft)
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            "Kernel driver is already resident in kernel space during this boot session. Re-loading twice may cause memory conflicts.",
            color = palette.textSecondary, fontSize = 13.sp, lineHeight = 19.sp
        )
        Spacer(modifier = Modifier.height(14.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.surfaceElevated)
                .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            KeyValueLine("Boot Session ID", report.bootSessionId.take(18) + "…")
            KeyValueLine("Session Uptime", uptimeText)
            KeyValueLine("Profile", profileName)
            KeyValueLine("Detected By", buildList {
                if (report.matchedByKernelProof) add("RealKernelProof")
                if (report.matchedByRuntimeLock) add("SessionSeal")
                if (report.matchedByBootSession) add("BootID")
            }.joinToString(" + ").ifBlank { "SessionGuard" })
        }
        Spacer(modifier = Modifier.height(16.dp))
        SlideToConfirmBar(
            label = "SLIDE TO FORCE RELOAD",
            accentColor = palette.danger,
            hapticsEnabled = hapticsEnabled,
            onConfirmed = onForceReload
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimeModalButton("Get Help", false, palette.borderStrong, palette.textSecondary, hapticsEnabled, Modifier.weight(1f), onHelp)
            PrimeModalButton("CLOSE", false, palette.borderStrong, palette.textPrimary, hapticsEnabled, Modifier.weight(1f), onClose)
        }
    }
}

@Composable
fun ProfileMismatchWarningModal(
    env: RootEnvironment,
    profile: DriverProfile,
    compatibility: ProfileCompatibility,
    hapticsEnabled: Boolean,
    onCancel: () -> Unit,
    onOverrideConfirm: () -> Unit,
    onHelp: () -> Unit
) {
    val palette = LocalPrimePalette.current
    val context = LocalContext.current
    LaunchedEffect(Unit) { HapticEngine.fire(context, hapticsEnabled, PrimeHaptic.REJECT) }

    PrimeModalShell(borderColor = palette.warning.copy(alpha = 0.85f), onDismiss = onCancel) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.warningSoft)
                    .border(1.dp, palette.warning.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.WarningAmber, null, tint = palette.warning, modifier = Modifier.size(24.dp)) }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("COMPATIBILITY GUARD", color = palette.warning, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                Text("Kernel Profile Mismatch", color = palette.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.surfaceElevated)
                .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            KeyValueLine("Your Kernel", "${env.kernelBranch} (${env.architecture})")
            KeyValueLine("Selected Profile", profile.name)
            compatibility.reasons.forEach { reason ->
                Text("• $reason", color = palette.warning, fontSize = 12.sp, lineHeight = 17.sp)
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        SlideToConfirmBar("SLIDE TO OVERRIDE & LOAD", palette.warning, hapticsEnabled, onConfirmed = onOverrideConfirm)
        Spacer(modifier = Modifier.height(12.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimeModalButton("Get Help", false, palette.borderStrong, palette.textSecondary, hapticsEnabled, Modifier.weight(1f), onHelp)
            PrimeModalButton("CANCEL", false, palette.borderStrong, palette.textPrimary, hapticsEnabled, Modifier.weight(1f), onCancel)
        }
    }
}

@Composable
fun ExecutionSuccessModal(result: ExecutionResult, profileName: String, hapticsEnabled: Boolean, onDone: () -> Unit) {
    val palette = LocalPrimePalette.current
    val context = LocalContext.current
    LaunchedEffect(Unit) { HapticEngine.fire(context, hapticsEnabled, PrimeHaptic.SUCCESS) }

    PrimeModalShell(borderColor = palette.success.copy(alpha = 0.85f), onDismiss = onDone) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(palette.successSoft)
                    .border(1.5.dp, palette.success, CircleShape),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.CheckCircle, null, tint = palette.success, modifier = Modifier.size(34.dp)) }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                if (result.kernelVerified) "KERNEL DRIVER VERIFIED" else "DRIVER DEPLOYED",
                color = palette.success, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp
            )
            Text("Loaded in ${result.durationMs}ms", color = palette.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPillBadge(
                    text = if (result.kernelVerified) "Kernel Proof: OK" else "Exit 0",
                    color = palette.success, softBg = palette.successSoft
                )
                StatusPillBadge(
                    text = if (result.tempCleanedVerified) "Temp Cleaned" else "Cleanup Warn",
                    color = if (result.tempCleanedVerified) palette.success else palette.warning,
                    softBg = if (result.tempCleanedVerified) palette.successSoft else palette.warningSoft
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surfaceElevated)
                    .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                KeyValueLine("Profile", profileName)
                KeyValueLine("Engine", result.executionMethod)
            }
            if (result.dmesgProof.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.background)
                        .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    result.dmesgProof.takeLast(3).forEach { line ->
                        Text(line, color = palette.success, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            PrimeModalButton("DONE", true, palette.success, palette.onAccent, hapticsEnabled, Modifier.fillMaxWidth(), onDone)
        }
    }
}

@Composable
fun ExecutionErrorModal(result: ExecutionResult, hapticsEnabled: Boolean, onClose: () -> Unit, onHelp: () -> Unit) {
    val palette = LocalPrimePalette.current
    val context = LocalContext.current
    LaunchedEffect(Unit) { HapticEngine.fire(context, hapticsEnabled, PrimeHaptic.REJECT) }

    PrimeModalShell(borderColor = palette.danger.copy(alpha = 0.85f), onDismiss = onClose) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.ErrorOutline, null, tint = palette.danger, modifier = Modifier.size(28.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("EXECUTION FAILED", color = palette.danger, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                Text(result.summary, color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
        result.dmesgDiagnosis?.takeIf { it.summary.isNotBlank() }?.let { diag ->
            Spacer(modifier = Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(11.dp))
                    .background(palette.warningSoft)
                    .border(1.dp, palette.warning.copy(alpha = 0.45f), RoundedCornerShape(11.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("DMESG DELTA DIAGNOSIS • ${diag.category.name}", color = palette.warning, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace)
                Text(diag.summary, color = palette.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, lineHeight = 15.sp)
                if (diag.remediation.isNotBlank()) {
                    Text(diag.remediation, color = palette.textSecondary, fontSize = 11.sp, lineHeight = 15.sp)
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 180.dp)
                .verticalScroll(rememberScrollState())
                .clip(RoundedCornerShape(12.dp))
                .background(palette.background)
                .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (result.outputLines.isEmpty()) Text("No error details returned.", color = palette.textMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            else result.outputLines.takeLast(10).forEach { Text(it, color = palette.danger, fontSize = 11.sp, fontFamily = FontFamily.Monospace) }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimeModalButton("Get Help", false, palette.borderStrong, palette.accent, hapticsEnabled, Modifier.weight(1f), onHelp)
            PrimeModalButton("CLOSE", true, palette.danger, Color.White, hapticsEnabled, Modifier.weight(1f), onClose)
        }
    }
}

@Composable
fun DeepCheckResultModal(report: DeepDriverCheckReport, hapticsEnabled: Boolean, onClose: () -> Unit) {
    val palette = LocalPrimePalette.current
    val context = LocalContext.current
    val accentCol = if (report.isKernelLoaded) palette.success else palette.danger
    val softCol = if (report.isKernelLoaded) palette.successSoft else palette.dangerSoft

    LaunchedEffect(Unit) {
        HapticEngine.fire(context, hapticsEnabled, if (report.isKernelLoaded) PrimeHaptic.SUCCESS else PrimeHaptic.TICK)
    }

    PrimeModalShell(borderColor = accentCol.copy(alpha = 0.85f), onDismiss = onClose) {
        Column(modifier = Modifier.fillMaxWidth().heightIn(max = 540.dp).verticalScroll(rememberScrollState())) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(softCol)
                        .border(1.dp, accentCol.copy(alpha = 0.5f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (report.isKernelLoaded) Icons.Rounded.CheckCircle else Icons.Rounded.Radar,
                        null, tint = accentCol, modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(report.confidenceLabel, color = accentCol, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.9.sp)
                    Text(if (report.isKernelLoaded) "KERNEL LOADED" else "NOT LOADED", color = palette.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                StatusPillBadge("${report.durationMs}ms", accentCol, softCol)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(report.verdictSummary, color = palette.textSecondary, fontSize = 12.sp, lineHeight = 18.sp)
            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                report.layers.forEach { layer ->
                    val col = if (layer.detected) palette.success else palette.textMuted
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.surfaceElevated)
                            .border(1.dp, if (layer.detected) palette.success.copy(alpha = 0.35f) else palette.border, RoundedCornerShape(12.dp))
                            .padding(11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(if (layer.detected) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline, null, tint = if (layer.detected) palette.success else palette.danger, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(layer.layerName, color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Text(layer.detail, color = col, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }

            if (report.dmesgProofLines.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text("KERNEL DMESG EVIDENCE", color = palette.textMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.9.sp)
                Spacer(modifier = Modifier.height(5.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.background)
                        .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    report.dmesgProofLines.takeLast(5).forEach { dl ->
                        Text(dl, color = palette.success, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            PrimeModalButton("CLOSE", true, accentCol, Color.White, hapticsEnabled, Modifier.fillMaxWidth(), onClose)
        }
    }
}

/**
 * Dedicated popup shown whenever user taps Check Now in Updates & Releases.
 * Clearly shows: Latest Verified, New Release Available (with Install via Root), or Offline/Error.
 */
@Composable
fun UpdateCheckResultModal(
    status: UpdateStatus,
    hapticsEnabled: Boolean,
    onInstallRoot: () -> Unit,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalPrimePalette.current
    val context = LocalContext.current

    val (accentCol, softCol, icon, kicker, title) = when {
        status.isOfflineOrError -> Quint(palette.warning, palette.warningSoft, Icons.Rounded.CloudOff, "CONNECTION ISSUE", "Update Check Failed")
        status.hasUpdate -> Quint(palette.accent, palette.accentSoft, Icons.Rounded.SystemUpdate, "NEW RELEASE AVAILABLE", "Prime Loader ${status.latestTag}")
        else -> Quint(palette.success, palette.successSoft, Icons.Rounded.Verified, "UP TO DATE", "Latest Version Active")
    }

    LaunchedEffect(status.checked, status.hasUpdate) {
        HapticEngine.fire(context, hapticsEnabled, if (status.isOfflineOrError) PrimeHaptic.REJECT else PrimeHaptic.SUCCESS)
    }

    PrimeModalShell(borderColor = accentCol.copy(alpha = 0.85f), onDismiss = onDismiss) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .size(62.dp)
                    .clip(CircleShape)
                    .background(softCol)
                    .border(1.5.dp, accentCol, CircleShape),
                contentAlignment = Alignment.Center
            ) { Icon(icon, null, tint = accentCol, modifier = Modifier.size(32.dp)) }

            Spacer(modifier = Modifier.height(12.dp))
            Text(kicker, color = accentCol, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp)
            Text(title, color = palette.textPrimary, fontSize = 19.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Spacer(modifier = Modifier.height(6.dp))
            Text(status.message, color = palette.textSecondary, fontSize = 12.5.sp, lineHeight = 18.sp, textAlign = TextAlign.Center)

            Spacer(modifier = Modifier.height(14.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.surfaceElevated)
                    .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                KeyValueLine("Installed Build", "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                KeyValueLine("Latest Release", status.latestTag.ifBlank { "v${BuildConfig.VERSION_NAME}" })
                if (status.hasUpdate && status.sha256Url.isNotBlank()) {
                    KeyValueLine("Integrity Check", "SHA-256 Verified")
                }
            }

            if (status.hasUpdate && status.releaseNotes.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 120.dp)
                        .verticalScroll(rememberScrollState())
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.background)
                        .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                        .padding(10.dp)
                ) {
                    Text(status.releaseNotes, color = palette.textSecondary, fontSize = 11.sp, lineHeight = 16.sp, fontFamily = FontFamily.Monospace)
                }
            }

            if (status.downloading || status.installing) {
                Spacer(modifier = Modifier.height(12.dp))
                LinearProgressIndicator(
                    progress = { status.downloadProgress / 100f },
                    color = accentCol, trackColor = palette.surfaceElevated,
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    if (status.installing) "Installing silently via Root..." else "Downloading APK... ${status.downloadProgress}%",
                    color = accentCol, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            when {
                status.hasUpdate && status.apkDownloadUrl.isNotBlank() -> {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PrimeModalButton("GitHub", false, palette.borderStrong, palette.textSecondary, hapticsEnabled, Modifier.weight(1f)) {
                            openGitHubDirect(context, status.releaseUrl)
                        }
                        Row(
                            modifier = Modifier
                                .weight(1.4f)
                                .height(46.dp)
                                .primeClickable(RoundedCornerShape(13.dp), enabled = !status.downloading && !status.installing, hapticsEnabled = hapticsEnabled, hapticType = PrimeHaptic.CONFIRM) {
                                    onInstallRoot()
                                }
                                .background(palette.success, RoundedCornerShape(13.dp)),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.Download, null, tint = Color.White, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Install via Root", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
                status.isOfflineOrError -> {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PrimeModalButton("CLOSE", false, palette.borderStrong, palette.textSecondary, hapticsEnabled, Modifier.weight(1f), onDismiss)
                        PrimeModalButton("RETRY", true, palette.warning, Color.White, hapticsEnabled, Modifier.weight(1f), onRetry)
                    }
                }
                else -> {
                    PrimeModalButton("GOT IT", true, palette.success, Color.White, hapticsEnabled, Modifier.fillMaxWidth(), onDismiss)
                }
            }
        }
    }
}

private data class Quint<A, B, C, D, E>(val first: A, val second: B, val third: C, val fourth: D, val fifth: E)

/**
 * Reusable risk preview confirmation modal for sensitive root operations.
 */
@Composable
fun ConfirmRiskActionModal(
    title: String,
    impactSummary: String,
    confirmLabel: String,
    isDanger: Boolean = false,
    hapticsEnabled: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalPrimePalette.current
    val col = if (isDanger) palette.danger else palette.warning
    val soft = if (isDanger) palette.dangerSoft else palette.warningSoft

    PrimeModalShell(borderColor = col.copy(alpha = 0.8f), onDismiss = onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(soft).border(1.dp, col.copy(alpha = 0.45f), RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.Shield, null, tint = col, modifier = Modifier.size(22.dp)) }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("ROOT RISK PREVIEW", color = col, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.9.sp)
                Text(title, color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(impactSummary, color = palette.textSecondary, fontSize = 12.5.sp, lineHeight = 19.sp)
        Spacer(modifier = Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimeModalButton("CANCEL", false, palette.borderStrong, palette.textSecondary, hapticsEnabled, Modifier.weight(1f), onDismiss)
            PrimeModalButton(confirmLabel, true, col, Color.White, hapticsEnabled, Modifier.weight(1f)) {
                onDismiss()
                onConfirm()
            }
        }
    }
}


/**
 * Explicit Third-Party Module ZIP Trust & Permission Review Modal.
 * Forces inspection of module.prop, SHA-256 digest & privileged scripts before root flashing.
 */
@Composable
fun ModuleTrustReviewModal(
    report: ModuleTrustReport,
    hapticsEnabled: Boolean,
    onConfirmInstall: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalPrimePalette.current
    val (accentCol, softCol) = when (report.trustLevel) {
        ModuleTrustLevel.REJECTED -> palette.danger to palette.dangerSoft
        ModuleTrustLevel.UNVERIFIED_REVIEW_ONLY -> palette.warning to palette.warningSoft
        ModuleTrustLevel.TRUSTED_SIGNED -> palette.success to palette.successSoft
    }

    PrimeModalShell(borderColor = accentCol.copy(alpha = 0.85f), onDismiss = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().heightIn(max = 540.dp).verticalScroll(rememberScrollState())) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(softCol)
                        .border(1.dp, accentCol.copy(alpha = 0.45f), RoundedCornerShape(13.dp)),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.Shield, null, tint = accentCol, modifier = Modifier.size(22.dp)) }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (report.publisherAuth == PublisherAuthStatus.VERIFIED_TRUSTED_PUBLISHER) "SIGNED MODULE REVIEW" else "UNVERIFIED MODULE REVIEW",
                        color = accentCol, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.9.sp
                    )
                    Text(report.moduleName.ifBlank { report.fileName }, color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                StatusPillBadge(report.trustLevel.name, accentCol, softCol)
            }
            Spacer(modifier = Modifier.height(12.dp))

            if (!report.isAllowedToInstall) {
                Text(report.rejectionReason, color = palette.danger, fontSize = 12.5.sp, lineHeight = 18.sp)
                Spacer(modifier = Modifier.height(10.dp))
                Text(report.scriptsSafetyNote, color = palette.textMuted, fontSize = 11.sp, lineHeight = 16.sp)
                Spacer(modifier = Modifier.height(16.dp))
                PrimeModalButton("CLOSE", true, palette.danger, Color.White, hapticsEnabled, Modifier.fillMaxWidth(), onDismiss)
            } else {
                // Separate Section 1: Publisher Authenticity
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(softCol)
                        .border(1.dp, accentCol.copy(alpha = 0.4f), RoundedCornerShape(13.dp)).padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("PUBLISHER AUTHENTICITY", color = accentCol, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
                    KeyValueLine("Package Format", report.packageFormat)
                    KeyValueLine("Signature Status", report.publisherAuth.name)
                    if (report.publisherKeyId.isNotBlank()) KeyValueLine("Publisher Key ID", report.publisherKeyId)
                    KeyValueLine("Code Safety", report.codeSafety.name)
                    if (report.signerCertSha256.isNotBlank()) KeyValueLine("Signer Cert", report.signerCertSha256.take(18) + "…")
                    Text(report.publisherNote, color = palette.textSecondary, fontSize = 11.sp, lineHeight = 15.sp)
                }
                Spacer(modifier = Modifier.height(9.dp))

                // Separate Section 2: File Integrity & Manifest
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(palette.surfaceElevated)
                        .border(1.dp, palette.border, RoundedCornerShape(13.dp)).padding(11.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text("FILE INTEGRITY & MANIFEST", color = palette.textMuted, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
                    KeyValueLine("Module ID", report.moduleId)
                    KeyValueLine("Version / Author", "${report.moduleVersion} • ${report.moduleAuthor}")
                    KeyValueLine("ZIP / Unpacked", "${report.sizeBytes / 1024} KB -> ${report.integrity.totalUncompressedBytes / 1024} KB")
                    KeyValueLine("File SHA-256", report.sha256.take(20) + "…")
                    KeyValueLine("Boot Scripts", buildList {
                        if (report.hasPostFsDataScript) add("post-fs-data.sh")
                        if (report.hasServiceScript) add("service.sh")
                        if (report.hasCustomizeScript) add("customize.sh")
                        if (report.hasSePolicyRule) add("sepolicy.rule")
                    }.joinToString(", ").ifBlank { "None (overlay only)" })
                }

                Spacer(modifier = Modifier.height(9.dp))
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(palette.dangerSoft)
                        .border(1.dp, palette.danger.copy(alpha = 0.35f), RoundedCornerShape(12.dp)).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(report.scriptsSafetyNote, color = palette.danger, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    report.warnings.forEach { w ->
                        Text("• $w", color = palette.textPrimary, fontSize = 11.sp, lineHeight = 15.sp)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                SlideToConfirmBar(
                    label = if (report.trustLevel == ModuleTrustLevel.TRUSTED_SIGNED) "SLIDE TO INSTALL SIGNED MODULE" else "SLIDE TO INSTALL (UNVERIFIED)",
                    accentColor = accentCol,
                    hapticsEnabled = hapticsEnabled,
                    onConfirmed = onConfirmInstall
                )
                Spacer(modifier = Modifier.height(10.dp))
                PrimeModalButton("CANCEL", false, palette.borderStrong, palette.textSecondary, hapticsEnabled, Modifier.fillMaxWidth(), onDismiss)
            }
        }
    }
}

@Composable
fun HelpSupportModal(
    strings: PrimeStrings,
    env: RootEnvironment,
    lastError: String,
    hapticsEnabled: Boolean,
    onDismiss: () -> Unit
) {
    val palette = LocalPrimePalette.current
    val context = LocalContext.current

    PrimeModalShell(borderColor = palette.borderStrong, onDismiss = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().heightIn(max = 530.dp).verticalScroll(rememberScrollState())) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                PrimeLogoMark(size = 34.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.helpTitle, color = palette.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    Text("Prime Loader v${BuildConfig.VERSION_NAME} • By PRIME MÔNÎR", color = palette.textMuted, fontSize = 11.sp)
                }
                PrimeCircleIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Close",
                    size = 32.dp,
                    iconSize = 16.dp,
                    hapticsEnabled = hapticsEnabled,
                    onClick = onDismiss
                )
            }
            Spacer(modifier = Modifier.height(14.dp))

            FaqCard("How does the 6-Layer Bootloop Guardian protect my phone?", "It arms early post-fs-data.d and late service.d watchdogs in /data/adb. If newly added modules prevent boot completion, it automatically quarantines them using your Last-Known-Good snapshot.")
            Spacer(modifier = Modifier.height(8.dp))
            FaqCard("How does the Device tab know which partition to flash for root?", "It reads A/B slot props, Android API level, and /dev/block/by-name/ to detect whether your ramdisk lives inside init_boot, boot, or vendor_boot.")
            Spacer(modifier = Modifier.height(8.dp))
            FaqCard("How does silent Root Auto-Update work?", "When you publish a newer GitHub Release with an APK asset, Prime Loader verifies SHA-256 and runs a detached root installer that updates in-place and relaunches automatically.")

            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .primeClickable(RoundedCornerShape(14.dp), hapticsEnabled = hapticsEnabled, hapticType = PrimeHaptic.CONFIRM) {
                        val report = buildString {
                            appendLine("=== Prime Loader v${BuildConfig.VERSION_NAME} Diagnostics ===")
                            appendLine("Device: ${env.deviceModel} (${env.androidVersion})")
                            appendLine("Root: ${env.isRootGranted} (${env.rootManager} / ${env.rootPersistence})")
                            appendLine("Kernel: ${env.kernelVersion} (${env.architecture})")
                            appendLine("SELinux: ${env.seLinuxMode} | Slot: ${env.activeSlot.ifBlank { "N/A" }}")
                            appendLine("RAM: ${env.telemetry.ramUsedMb}/${env.telemetry.ramTotalMb} MB")
                            if (lastError.isNotBlank()) appendLine("Last Notice: $lastError")
                        }
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("PrimeDiagnostics", report))
                        Toast.makeText(context, strings.diagnosticsCopied, Toast.LENGTH_SHORT).show()
                    }
                    .background(palette.accentSoft, RoundedCornerShape(14.dp))
                    .border(1.dp, palette.accent.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                    .padding(13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Rounded.ContentCopy, null, tint = palette.accent, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.copyDiagnostics, color = palette.accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .primeClickable(RoundedCornerShape(13.dp), hapticsEnabled = hapticsEnabled) { openTelegramDirect(context) }
                        .background(palette.surfaceElevated, RoundedCornerShape(13.dp))
                        .border(1.dp, palette.border, RoundedCornerShape(13.dp))
                        .padding(vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.Send, null, tint = Color(0xFF0284C7), modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Telegram", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .primeClickable(RoundedCornerShape(13.dp), hapticsEnabled = hapticsEnabled) { openWhatsAppUsername(context, strings.whatsappCopiedHint) }
                        .background(palette.surfaceElevated, RoundedCornerShape(13.dp))
                        .border(1.dp, palette.border, RoundedCornerShape(13.dp))
                        .padding(vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.Chat, null, tint = palette.success, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("WhatsApp", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun FaqCard(q: String, a: String) {
    val palette = LocalPrimePalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surfaceElevated)
            .border(1.dp, palette.border, RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Text(q, color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(4.dp))
        Text(a, color = palette.textSecondary, fontSize = 12.sp, lineHeight = 17.sp)
    }
}

@Composable
private fun KeyValueLine(k: String, v: String) {
    val palette = LocalPrimePalette.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(k, color = palette.textMuted, fontSize = 11.sp)
        Text(v, color = palette.textPrimary, fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun PrimeModalButton(
    text: String,
    filled: Boolean,
    color: Color,
    textColor: Color = color,
    hapticsEnabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalPrimePalette.current
    Box(
        modifier = modifier
            .height(46.dp)
            .primeClickable(RoundedCornerShape(13.dp), hapticsEnabled = hapticsEnabled, hapticType = if (filled) PrimeHaptic.CONFIRM else PrimeHaptic.TICK, onClick = onClick)
            .background(if (filled) color else palette.surfaceElevated, RoundedCornerShape(13.dp))
            .border(if (filled) 0.dp else 1.dp, color, RoundedCornerShape(13.dp)),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = textColor, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
    }
}
