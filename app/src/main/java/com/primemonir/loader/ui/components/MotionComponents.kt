package com.primemonir.loader.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primemonir.loader.ui.theme.LocalPrimeBorderWidth
import com.primemonir.loader.ui.theme.LocalPrimeCardRadius
import com.primemonir.loader.ui.theme.LocalPrimePalette
import kotlin.math.roundToInt

enum class PrimeHaptic { TICK, CONFIRM, SUCCESS, REJECT }

object HapticEngine {
    fun fire(context: Context, enabled: Boolean, type: PrimeHaptic) {
        if (!enabled) return
        runCatching {
            val vibrator: Vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            if (!vibrator.hasVibrator()) return
            val effect = when (type) {
                PrimeHaptic.TICK -> VibrationEffect.createOneShot(10, 68)
                PrimeHaptic.CONFIRM -> VibrationEffect.createOneShot(20, 145)
                PrimeHaptic.SUCCESS -> VibrationEffect.createWaveform(longArrayOf(0, 16, 44, 24), intArrayOf(0, 115, 0, 175), -1)
                PrimeHaptic.REJECT -> VibrationEffect.createWaveform(longArrayOf(0, 24, 38, 28), intArrayOf(0, 185, 0, 185), -1)
            }
            vibrator.vibrate(effect)
        }
    }
}

/**
 * Shape-bounded ripple + tactile spring press scale + optional haptic feedback.
 * Eliminates the rectangular selection box flash across EVERY rounded button, chip & icon.
 */
fun Modifier.primeClickable(
    shape: Shape = CircleShape,
    enabled: Boolean = true,
    hapticsEnabled: Boolean = true,
    hapticType: PrimeHaptic = PrimeHaptic.TICK,
    pressScale: Float = 0.96f,
    rippleColor: Color = Color.Unspecified,
    onClick: () -> Unit
): Modifier = composed {
    val context = LocalContext.current
    val palette = LocalPrimePalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressScale else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh),
        label = "primeTapScale"
    )
    val overlayAlpha by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.16f else 0f,
        animationSpec = tween(durationMillis = if (pressed) 75 else 170),
        label = "primeTapGlow"
    )
    val tintColor = if (rippleColor != Color.Unspecified) rippleColor.copy(alpha = 1f) else palette.accent

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clip(shape)
        .drawWithContent {
            drawContent()
            if (overlayAlpha > 0.004f) {
                drawRect(color = tintColor.copy(alpha = overlayAlpha))
            }
        }
        .clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled
        ) {
            HapticEngine.fire(context, hapticsEnabled, hapticType)
            onClick()
        }
}

@Composable
fun PrimeCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(LocalPrimeCardRadius.current),
    containerColor: Color = LocalPrimePalette.current.surface,
    borderColor: Color = LocalPrimePalette.current.border,
    hapticsEnabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val borderWidth = LocalPrimeBorderWidth.current
    val palette = LocalPrimePalette.current

    val tapMod = if (onClick != null) {
        Modifier.primeClickable(
            shape = shape,
            hapticsEnabled = hapticsEnabled,
            hapticType = PrimeHaptic.TICK,
            pressScale = 0.98f,
            onClick = onClick
        )
    } else Modifier

    val isTranslucent = containerColor.alpha < 0.99f
    val solidContainer = if (isTranslucent) containerColor.compositeOver(palette.surface) else containerColor

    Surface(
        modifier = modifier.then(tapMod),
        shape = shape,
        color = solidContainer,
        border = BorderStroke(borderWidth, borderColor),
        shadowElevation = if (palette.isDark || isTranslucent) 0.dp else 1.5.dp
    ) { content() }
}

@Composable
fun PrimeCircleIconButton(
    icon: ImageVector,
    contentDescription: String?,
    tint: Color = LocalPrimePalette.current.textSecondary,
    containerColor: Color = LocalPrimePalette.current.surfaceElevated,
    borderColor: Color = LocalPrimePalette.current.borderStrong,
    size: Dp = 36.dp,
    iconSize: Dp = 18.dp,
    hapticsEnabled: Boolean = true,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .primeClickable(shape = CircleShape, enabled = enabled, hapticsEnabled = hapticsEnabled, pressScale = 0.92f, onClick = onClick)
            .background(containerColor, CircleShape)
            .border(LocalPrimeBorderWidth.current, borderColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(iconSize))
    }
}

@Composable
fun PrimeSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, hapticsEnabled: Boolean = true, enabled: Boolean = true) {
    val palette = LocalPrimePalette.current
    val trackColor by animateColorAsState(if (checked) palette.accent else palette.surfaceElevated, tween(160), label = "swTrack")
    val borderColor by animateColorAsState(if (checked) palette.accent else palette.borderStrong, tween(160), label = "swBorder")
    val thumbOffset by animateDpAsState(if (checked) 22.dp else 2.dp, spring(0.75f, Spring.StiffnessMedium), label = "swThumb")

    Box(
        modifier = Modifier
            .width(48.dp)
            .height(28.dp)
            .primeClickable(shape = CircleShape, enabled = enabled, hapticsEnabled = hapticsEnabled, pressScale = 0.95f) {
                onCheckedChange(!checked)
            }
            .background(trackColor.copy(alpha = if (enabled) 1f else 0.45f), CircleShape)
            .border(1.dp, borderColor, CircleShape)
            .padding(2.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(22.dp)
                .clip(CircleShape)
                .background(if (checked) palette.onAccent else palette.textSecondary)
        )
    }
}

@Composable
fun StatusPillBadge(
    text: String,
    color: Color,
    softBg: Color,
    pulsing: Boolean = false,
    modifier: Modifier = Modifier
) {
    val dotAlpha = if (pulsing) {
        val inf = rememberInfiniteTransition(label = "badgePulse")
        val a by inf.animateFloat(0.32f, 1f, infiniteRepeatable(tween(950, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "a")
        a
    } else 1f

    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(softBg)
            .border(1.dp, color.copy(alpha = 0.36f), CircleShape)
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(color.copy(alpha = dotAlpha)))
        Text(
            text = text, color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold,
            letterSpacing = 0.35.sp, maxLines = 1, softWrap = false,
            modifier = Modifier.padding(start = 5.dp)
        )
    }
}

@Composable
fun SlideToConfirmBar(
    label: String,
    accentColor: Color,
    hapticsEnabled: Boolean,
    onConfirmed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPrimePalette.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val thumbSize = 44.dp
    var dragPx by remember { mutableFloatStateOf(0f) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(CircleShape)
            .background(accentColor.copy(alpha = 0.12f))
            .border(1.dp, accentColor.copy(alpha = 0.45f), CircleShape)
            .padding(4.dp)
    ) {
        val maxDragPx = with(density) { (maxWidth - thumbSize).toPx().coerceAtLeast(1f) }
        val progress = (dragPx / maxDragPx).coerceIn(0f, 1f)

        // Progressive fill trail behind thumb
        if (progress > 0.02f) {
            val fillDp = with(density) { (dragPx + thumbSize.toPx() * 0.5f).toDp() }
            Box(
                modifier = Modifier
                    .width(fillDp)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.22f))
            )
        }

        Text(
            text = label,
            color = accentColor.copy(alpha = (1f - progress * 0.9f).coerceIn(0.2f, 1f)),
            fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp, maxLines = 1,
            modifier = Modifier.align(Alignment.Center)
        )
        Box(
            modifier = Modifier
                .offset { IntOffset(dragPx.roundToInt(), 0) }
                .size(thumbSize)
                .clip(CircleShape)
                .background(accentColor)
                .pointerInput(maxDragPx) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            if (dragPx >= maxDragPx * 0.78f) {
                                HapticEngine.fire(context, hapticsEnabled, PrimeHaptic.CONFIRM)
                                onConfirmed()
                            }
                            dragPx = 0f
                        },
                        onDragCancel = { dragPx = 0f },
                        onHorizontalDrag = { _, dragAmount -> dragPx = (dragPx + dragAmount).coerceIn(0f, maxDragPx) }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.ChevronRight, null, tint = palette.onAccent, modifier = Modifier.size(24.dp))
        }
    }
}
