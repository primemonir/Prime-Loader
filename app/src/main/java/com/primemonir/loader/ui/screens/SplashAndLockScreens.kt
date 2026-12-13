package com.primemonir.loader.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primemonir.loader.BuildConfig
import com.primemonir.loader.core.RootEnvironment
import com.primemonir.loader.core.RootFailureReason
import com.primemonir.loader.core.SpeedPreset
import com.primemonir.loader.ui.components.HapticEngine
import com.primemonir.loader.ui.components.PrimeCard
import com.primemonir.loader.ui.components.PrimeHaptic
import com.primemonir.loader.ui.components.PrimeLogoMark
import com.primemonir.loader.ui.components.StatusPillBadge
import com.primemonir.loader.ui.components.primeClickable
import com.primemonir.loader.ui.theme.LocalPrimePalette
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun AnimatedSplashEntry(speedPreset: SpeedPreset, hapticsEnabled: Boolean, onCompleted: () -> Unit) {
    val palette = LocalPrimePalette.current
    val context = LocalContext.current

    var showBrand by remember { mutableStateOf(false) }
    var showSub by remember { mutableStateOf(false) }
    var barTarget by remember { mutableFloatStateOf(0f) }

    val logoScale by animateFloatAsState(
        targetValue = if (barTarget > 0f) 1f else 0.86f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessLow),
        label = "splashLogoScale"
    )
    val brandAlpha by animateFloatAsState(if (showBrand) 1f else 0f, tween(380, easing = FastOutSlowInEasing), label = "brandA")
    val brandOffsetY by animateFloatAsState(if (showBrand) 0f else 28f, spring(0.72f, Spring.StiffnessMediumLow), label = "brandY")
    val brandScale by animateFloatAsState(if (showBrand) 1f else 0.88f, spring(0.70f, Spring.StiffnessMediumLow), label = "brandS")
    val subAlpha by animateFloatAsState(if (showSub) 1f else 0f, tween(320), label = "subA")
    val barProgress by animateFloatAsState(barTarget, tween(740, easing = FastOutSlowInEasing), label = "barP")

    val shimmerLoop = rememberInfiniteTransition(label = "brandShimmer")
    val shimmerX by shimmerLoop.animateFloat(
        initialValue = -240f, targetValue = 680f,
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart),
        label = "shimX"
    )

    val titleBrush = Brush.linearGradient(
        colors = listOf(palette.textPrimary, palette.accent, palette.textPrimary),
        start = Offset(shimmerX, 0f),
        end = Offset(shimmerX + 260f, 80f)
    )

    val bgAura = Brush.radialGradient(
        colors = listOf(palette.accent.copy(alpha = if (palette.isDark) 0.14f else 0.09f), palette.background),
        radius = 860f
    )

    LaunchedEffect(Unit) {
        if (speedPreset == SpeedPreset.INSTANT) { onCompleted(); return@LaunchedEffect }
        barTarget = 1f
        delay(180)
        showBrand = true
        HapticEngine.fire(context, hapticsEnabled, PrimeHaptic.TICK)
        delay(200)
        showSub = true
        delay((680 * speedPreset.factor).toLong().coerceAtLeast(380L))
        onCompleted()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .background(bgAura),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            PrimeLogoMark(
                size = 136.dp,
                animatedEntry = true,
                showOrbitalRing = true,
                modifier = Modifier.scale(logoScale)
            )
            Spacer(modifier = Modifier.height(26.dp))

            // Stylish Kinetic Gradient-Shimmer Wordmark
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .offset { IntOffset(0, brandOffsetY.roundToInt()) }
                    .scale(brandScale)
                    .alpha(brandAlpha)
            ) {
                Text(
                    text = "PRIME",
                    style = TextStyle(
                        brush = titleBrush,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 5.5.sp
                    )
                )
                Spacer(modifier = Modifier.width(9.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(palette.accent)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "LOADER",
                        color = palette.onAccent,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 2.8.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.alpha(subAlpha)
            ) {
                StatusPillBadge("v${BuildConfig.VERSION_NAME}", palette.accent, palette.accentSoft, pulsing = true)
                Text(
                    text = "KERNEL & ROOT SUITE",
                    color = palette.textSecondary,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.8.sp
                )
            }

            Spacer(modifier = Modifier.height(26.dp))
            LinearProgressIndicator(
                progress = { barProgress },
                color = palette.accent,
                trackColor = palette.surfaceElevated,
                modifier = Modifier
                    .width(190.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .alpha(brandAlpha)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "ENGINEERED BY PRIME MÔNÎR",
                color = palette.textMuted,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.2.sp,
                modifier = Modifier.alpha(subAlpha)
            )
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
        RootFailureReason.PERMISSION_DENIED -> "Root Permission Denied" to "Superuser binary detected, but root access was not granted to Prime Loader. Approve the prompt inside KernelSU Next, Magisk, or APatch."
        RootFailureReason.SHELL_TIMEOUT -> "Root Shell Timeout" to "The superuser daemon did not respond in time. Ensure your root manager is awake."
        else -> "Root Access Not Detected" to "Prime Loader requires verified uid=0 root privileges to inject kernel drivers, arm Bootloop Guardian, and unlock all Root Power Tools."
    }

    Box(modifier = Modifier.fillMaxSize().background(palette.background).padding(24.dp), contentAlignment = Alignment.Center) {
        PrimeCard(borderColor = palette.danger.copy(alpha = 0.55f)) {
            Column(modifier = Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier.size(64.dp).clip(CircleShape).background(palette.dangerSoft).border(1.5.dp, palette.danger.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.GppMaybe, null, tint = palette.danger, modifier = Modifier.size(32.dp)) }
                Spacer(modifier = Modifier.height(14.dp))
                StatusPillBadge("ROOT GUARD", palette.danger, palette.dangerSoft)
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
            PrimeLogoMark(size = 92.dp, showOrbitalRing = true)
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
                Icon(Icons.Rounded.Fingerprint, null, tint = palette.accent, modifier = Modifier.size(22.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Unlock Now", color = palette.accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
