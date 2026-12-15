package com.primemonir.loader.ui.screens

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.primemonir.loader.BuildConfig
import com.primemonir.loader.core.RootEnvironment
import com.primemonir.loader.core.RootFailureReason
import com.primemonir.loader.core.SpeedPreset
import com.primemonir.loader.ui.components.PrimeCard
import com.primemonir.loader.ui.components.PrimeHaptic
import com.primemonir.loader.ui.components.PrimeLogoMark
import com.primemonir.loader.ui.components.StatusPillBadge
import com.primemonir.loader.ui.components.primeClickable
import com.primemonir.loader.ui.theme.LocalPrimePalette
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val StructuralEase = CubicBezierEasing(0.22f, 1.0f, 0.36f, 1.0f)

internal fun isSystemReducedMotionEnabled(context: Context): Boolean = runCatching {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
}.getOrDefault(false)

/**
 * Optional In-App Branded Structural Logo Reveal (separate from Android native SplashScreen API).
 *
 * Structural Assembly Sequence (one-shot, <= 680ms, zero infinite loops):
 *  1. Clean Obsidian Dark canvas appears.
 *  2. Outer segmented architectural ring forms cleanly (`ringAnim`).
 *  3. Central custom interlocking "P" monogram assembles (`monoAnim`).
 *  4. Secondary hooded crown & lower Android platform anchor reveal (`secAnim`).
 *  5. Single restrained metallic reflection sweeps across the emblem (`reflAnim`).
 *  6. Emblem settles into its final stable state.
 *  7. PRIME LOADER wordmark appears cleanly (`wordAnim`).
 *  8. Lightweight loading indicator appears ONLY while [isStillLoading] is genuinely true;
 *     never adds artificial startup delay and bypasses immediately under reduced motion.
 */
@Composable
fun AnimatedSplashEntry(
    speedPreset: SpeedPreset,
    isStillLoading: Boolean,
    onCompleted: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val reducedMotion = remember(speedPreset) {
        speedPreset == SpeedPreset.INSTANT || isSystemReducedMotionEnabled(context)
    }

    var isResumed by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isResumed = true
                Lifecycle.Event.ON_PAUSE -> isResumed = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val ringAnim = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val monoAnim = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val secAnim = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val reflAnim = remember { Animatable(-1f) }
    val wordAnim = remember { Animatable(if (reducedMotion) 1f else 0f) }
    var sequenceFinished by remember { mutableStateOf(reducedMotion) }

    LaunchedEffect(reducedMotion, isResumed) {
        if (!isResumed) return@LaunchedEffect
        if (reducedMotion) {
            ringAnim.snapTo(1f)
            monoAnim.snapTo(1f)
            secAnim.snapTo(1f)
            wordAnim.snapTo(1f)
            sequenceFinished = true
            return@LaunchedEffect
        }
        if (!sequenceFinished) {
            val f = speedPreset.factor.coerceIn(0.45f, 1.0f)
            coroutineScope {
                // Step 2: Outer emblem ring structure forms (0..220ms)
                launch { ringAnim.animateTo(1f, tween((220 * f).toInt(), easing = StructuralEase)) }
                // Step 3: Central custom P monogram assembles (110..350ms)
                launch {
                    delay((110 * f).toLong())
                    monoAnim.animateTo(1f, tween((240 * f).toInt(), easing = StructuralEase))
                }
                // Step 4: Hooded crown & Android platform anchor reveal (230..420ms)
                launch {
                    delay((230 * f).toLong())
                    secAnim.animateTo(1f, tween((190 * f).toInt(), easing = StructuralEase))
                }
                // Step 5 & 7: Single metallic reflection sweep + PRIME LOADER wordmark (380..620ms)
                launch {
                    delay((380 * f).toLong())
                    launch { wordAnim.animateTo(1f, tween((210 * f).toInt(), easing = StructuralEase)) }
                    reflAnim.snapTo(0f)
                    reflAnim.animateTo(1f, tween((240 * f).toInt(), easing = StructuralEase))
                    reflAnim.snapTo(-1f)
                }
            }
            sequenceFinished = true
        }
    }

    LaunchedEffect(sequenceFinished, isStillLoading) {
        if (sequenceFinished && !isStillLoading) {
            onCompleted()
        }
    }

    // Step 1: Clean Obsidian Dark startup canvas (matches official dark emblem reference)
    val darkBg = Color(0xFF0B0E14)
    val textMain = Color(0xFFF8FAFC)
    val textSub = Color(0xFFCBD5E1)
    val textMuted = Color(0xFF94A3B8)
    val crimson = Color(0xFFDC2626)
    val blue = Color(0xFF3B82F6)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(darkBg),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            PrimeLogoMark(
                size = 112.dp,
                ringProgress = ringAnim.value,
                monogramProgress = monoAnim.value,
                secondaryProgress = secAnim.value,
                reflectionProgress = reflAnim.value,
                darkPaletteOverride = true,
                contentDesc = "Prime Loader official emblem"
            )
            Spacer(modifier = Modifier.height(22.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.alpha(wordAnim.value)
            ) {
                Text("PRIME", color = textMain, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 4.2.sp)
                Spacer(modifier = Modifier.width(8.dp))
                Text("LOADER", color = textSub, fontSize = 24.sp, fontWeight = FontWeight.Normal, letterSpacing = 4.2.sp)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.alpha(wordAnim.value)
            ) {
                Box(modifier = Modifier.width(14.dp).height(2.dp).clip(CircleShape).background(crimson))
                Box(modifier = Modifier.width(14.dp).height(2.dp).clip(CircleShape).background(blue))
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = "v${BuildConfig.VERSION_NAME} • SYSTEM ENGINE",
                    color = textMuted,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.6.sp
                )
            }

            // Step 8: Lightweight progress indicator ONLY when actual loading is still happening
            Spacer(modifier = Modifier.height(22.dp))
            Box(modifier = Modifier.height(18.dp), contentAlignment = Alignment.Center) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = isStillLoading,
                    enter = fadeIn(tween(150)),
                    exit = fadeOut(tween(120))
                ) {
                    LinearProgressIndicator(
                        color = blue,
                        trackColor = Color(0xFF1E293B),
                        modifier = Modifier
                            .width(148.dp)
                            .height(2.5.dp)
                            .clip(CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
fun RootGuardGateScreen(
    env: RootEnvironment,
    hapticsEnabled: Boolean,
    onRetryRoot: () -> Unit,
    onSafePreview: () -> Unit,
    onHelp: () -> Unit
) {
    val palette = LocalPrimePalette.current
    val (headline, detail) = when (env.failureReason) {
        RootFailureReason.PERMISSION_DENIED -> "Root Permission Denied" to "Superuser binary detected, but root access was not granted to Prime Loader. Approve the prompt inside KernelSU Next, Magisk, Magisk Delta, or APatch."
        RootFailureReason.SHELL_TIMEOUT -> "Root Shell Timeout" to "The superuser daemon did not respond within the bounded timeout. Ensure your root manager is awake."
        else -> "Root Access Not Detected" to "Prime Loader requires verified uid=0 root privileges for kernel inspection and system management. You can inspect limited device diagnostics in Safe Preview."
    }

    Box(modifier = Modifier.fillMaxSize().background(palette.background).padding(24.dp), contentAlignment = Alignment.Center) {
        PrimeCard(borderColor = palette.danger.copy(alpha = 0.55f)) {
            Column(modifier = Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                PrimeLogoMark(size = 56.dp, contentDesc = "Prime Loader emblem")
                Spacer(modifier = Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.GppMaybe, "Root guard alert", tint = palette.danger, modifier = Modifier.size(16.dp))
                    StatusPillBadge("ROOT GUARD", palette.danger, palette.dangerSoft)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(headline, color = palette.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(modifier = Modifier.height(8.dp))
                Text(detail, color = palette.textSecondary, fontSize = 13.sp, lineHeight = 19.sp, textAlign = TextAlign.Center)
                Spacer(modifier = Modifier.height(16.dp))
                Column(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(palette.surfaceElevated)
                        .border(1.dp, palette.border, RoundedCornerShape(14.dp)).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text("Detected Environment", color = palette.textMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Text("• Status: ${env.rootManager}", color = palette.textPrimary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                    Text("• Kernel: ${env.kernelVersion.take(28)}", color = palette.textSecondary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                    Text("• Arch: ${env.architecture}", color = palette.textSecondary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                }
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .primeClickable(RoundedCornerShape(14.dp), hapticsEnabled = hapticsEnabled, hapticType = PrimeHaptic.CONFIRM, onClick = onRetryRoot)
                        .background(palette.accent, RoundedCornerShape(14.dp)),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Rounded.Refresh, null, tint = palette.onAccent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("REQUEST ROOT ACCESS", color = palette.onAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .primeClickable(RoundedCornerShape(12.dp), hapticsEnabled = hapticsEnabled, onClick = onSafePreview)
                            .background(palette.surfaceElevated, RoundedCornerShape(12.dp))
                            .border(1.dp, palette.border, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) { Text("Safe Preview", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .primeClickable(RoundedCornerShape(12.dp), hapticsEnabled = hapticsEnabled, onClick = onHelp)
                            .background(palette.surfaceElevated, RoundedCornerShape(12.dp))
                            .border(1.dp, palette.border, RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) { Text("Get Help", color = palette.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
        }
    }
}

@Composable
fun BiometricLockOverlay(hapticsEnabled: Boolean = true, onRequestUnlock: () -> Unit) {
    val palette = LocalPrimePalette.current
    LaunchedEffect(Unit) { onRequestUnlock() }
    Box(modifier = Modifier.fillMaxSize().background(palette.background), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            PrimeLogoMark(size = 88.dp, contentDesc = "Prime Loader locked emblem")
            Spacer(modifier = Modifier.height(18.dp))
            Text("Prime Loader Locked", color = palette.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Text("Verify biometrics or device PIN to continue", color = palette.textSecondary, fontSize = 13.sp)
            Spacer(modifier = Modifier.height(24.dp))
            Row(
                modifier = Modifier
                    .primeClickable(CircleShape, hapticsEnabled = hapticsEnabled, hapticType = PrimeHaptic.CONFIRM, onClick = onRequestUnlock)
                    .background(palette.accentSoft, CircleShape)
                    .border(1.dp, palette.accent, CircleShape)
                    .padding(horizontal = 24.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Fingerprint, "Unlock with biometrics", tint = palette.accent, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Unlock Now", color = palette.accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
