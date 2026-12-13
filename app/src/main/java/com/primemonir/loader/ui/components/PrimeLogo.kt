package com.primemonir.loader.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.primemonir.loader.ui.theme.LocalPrimePalette

@Composable
fun PrimeLogoMark(
    size: Dp = 44.dp,
    animatedEntry: Boolean = false,
    showOrbitalRing: Boolean = false,
    strokeColor: Color = LocalPrimePalette.current.textPrimary,
    accentColor: Color = LocalPrimePalette.current.accent,
    fillColor: Color = LocalPrimePalette.current.surfaceElevated,
    modifier: Modifier = Modifier
) {
    var targetProgress by remember { mutableFloatStateOf(if (animatedEntry) 0f else 1f) }
    val progress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = if (animatedEntry) 760 else 1, easing = FastOutSlowInEasing),
        label = "logoDraw"
    )

    val infinite = rememberInfiniteTransition(label = "logoOrbit")
    val orbitAngle by infinite.animateFloat(
        initialValue = 0f, targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "orbit"
    )
    val counterOrbit by infinite.animateFloat(
        initialValue = 360f, targetValue = 0f,
        animationSpec = infiniteRepeatable(tween(6400, easing = LinearEasing), RepeatMode.Restart),
        label = "counterOrbit"
    )
    val corePulse by infinite.animateFloat(
        initialValue = 0.68f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "corePulse"
    )

    LaunchedEffect(animatedEntry) { if (animatedEntry) targetProgress = 1f }

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = minOf(w, h) / 100f
        val center = Offset(w / 2f, h / 2f)

        if (showOrbitalRing) {
            // Soft ambient halo glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accentColor.copy(alpha = 0.22f * progress), Color.Transparent),
                    center = center,
                    radius = w * 0.52f
                ),
                radius = w * 0.52f,
                center = center
            )
            // Outer orbital arc
            val inset1 = 1.8f * s
            val arcSize1 = Size(w - inset1 * 2, h - inset1 * 2)
            drawArc(
                color = accentColor.copy(alpha = 0.62f * progress),
                startAngle = orbitAngle, sweepAngle = 82f, useCenter = false,
                topLeft = Offset(inset1, inset1), size = arcSize1,
                style = Stroke(2.2f * s, cap = StrokeCap.Round)
            )
            drawArc(
                color = strokeColor.copy(alpha = 0.28f * progress),
                startAngle = orbitAngle + 180f, sweepAngle = 64f, useCenter = false,
                topLeft = Offset(inset1, inset1), size = arcSize1,
                style = Stroke(1.5f * s, cap = StrokeCap.Round)
            )
            // Counter-rotating precision inner tick ring
            val inset2 = 5.4f * s
            val arcSize2 = Size(w - inset2 * 2, h - inset2 * 2)
            drawArc(
                color = accentColor.copy(alpha = 0.28f * progress),
                startAngle = counterOrbit, sweepAngle = 48f, useCenter = false,
                topLeft = Offset(inset2, inset2), size = arcSize2,
                style = Stroke(1.3f * s, cap = StrokeCap.Round)
            )
            drawArc(
                color = accentColor.copy(alpha = 0.28f * progress),
                startAngle = counterOrbit + 180f, sweepAngle = 48f, useCenter = false,
                topLeft = Offset(inset2, inset2), size = arcSize2,
                style = Stroke(1.3f * s, cap = StrokeCap.Round)
            )
        }

        val outerShield = Path().apply {
            moveTo(50f * s, 10f * s); lineTo(79f * s, 21f * s); lineTo(86.5f * s, 49f * s)
            lineTo(75.5f * s, 76.5f * s); lineTo(50f * s, 90.5f * s); lineTo(24.5f * s, 76.5f * s)
            lineTo(13.5f * s, 49f * s); lineTo(21f * s, 21f * s); close()
        }
        val innerShield = Path().apply {
            moveTo(50f * s, 15.5f * s); lineTo(74f * s, 25.2f * s); lineTo(80f * s, 49f * s)
            lineTo(71f * s, 72.5f * s); lineTo(50f * s, 84.2f * s); lineTo(29f * s, 72.5f * s)
            lineTo(20f * s, 49f * s); lineTo(26f * s, 25.2f * s); close()
        }
        val androidDome = Path().apply {
            moveTo(29.5f * s, 49.5f * s)
            cubicTo(29.5f * s, 36f * s, 38.8f * s, 29f * s, 50f * s, 29f * s)
            cubicTo(61.2f * s, 29f * s, 70.5f * s, 36f * s, 70.5f * s, 49.5f * s)
            close()
        }
        val visorPath = Path().apply {
            moveTo(34f * s, 40.8f * s); lineTo(66f * s, 40.8f * s)
            lineTo(63.2f * s, 47.2f * s); lineTo(36.8f * s, 47.2f * s); close()
        }
        val lowerTorso = Path().apply {
            moveTo(31.5f * s, 54f * s); lineTo(68.5f * s, 54f * s); lineTo(64.2f * s, 71.5f * s)
            lineTo(50f * s, 79.5f * s); lineTo(35.8f * s, 71.5f * s); close()
        }
        val coreDiamond = Path().apply {
            moveTo(50f * s, 57.2f * s); lineTo(58.2f * s, 65.4f * s)
            lineTo(50f * s, 73.6f * s); lineTo(41.8f * s, 65.4f * s); close()
        }
        val crownGem = Path().apply {
            moveTo(50f * s, 13.5f * s); lineTo(53f * s, 16.5f * s)
            lineTo(50f * s, 19.5f * s); lineTo(47f * s, 16.5f * s); close()
        }

        fun drawPartial(path: Path, color: Color, width: Float, fraction: Float) {
            if (fraction <= 0.01f) return
            if (fraction >= 0.99f) {
                drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
            } else {
                val pm = PathMeasure().apply { setPath(path, false) }
                val out = Path()
                pm.getSegment(0f, pm.length * fraction, out, true)
                drawPath(out, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }

        val shieldFrac = (progress / 0.45f).coerceIn(0f, 1f)
        val androidFrac = ((progress - 0.20f) / 0.44f).coerceIn(0f, 1f)
        val coreFrac = ((progress - 0.50f) / 0.50f).coerceIn(0f, 1f)

        drawPath(outerShield, fillColor.copy(alpha = (progress * 0.96f).coerceIn(0f, 1f)))
        drawPartial(outerShield, strokeColor, 3.0f * s, shieldFrac)
        drawPartial(innerShield, accentColor.copy(alpha = 0.46f), 1.5f * s, shieldFrac)

        if (shieldFrac > 0.55f) {
            val pinAlpha = ((shieldFrac - 0.55f) / 0.45f).coerceIn(0f, 1f)
            val pinColor = accentColor.copy(alpha = 0.92f * pinAlpha)
            drawPath(crownGem, pinColor)
            drawLine(pinColor, Offset(6.5f * s, 43.5f * s), Offset(14f * s, 43.5f * s), 2.3f * s, StrokeCap.Round)
            drawLine(pinColor, Offset(6.5f * s, 54.5f * s), Offset(14f * s, 54.5f * s), 2.3f * s, StrokeCap.Round)
            drawLine(pinColor, Offset(86f * s, 43.5f * s), Offset(93.5f * s, 43.5f * s), 2.3f * s, StrokeCap.Round)
            drawLine(pinColor, Offset(86f * s, 54.5f * s), Offset(93.5f * s, 54.5f * s), 2.3f * s, StrokeCap.Round)
        }
        if (androidFrac > 0.1f) {
            val antColor = accentColor.copy(alpha = androidFrac)
            drawLine(antColor, Offset(38f * s, 31.5f * s), Offset(32f * s, 22f * s), 3.0f * s, StrokeCap.Round)
            drawLine(antColor, Offset(62f * s, 31.5f * s), Offset(68f * s, 22f * s), 3.0f * s, StrokeCap.Round)
        }
        drawPath(androidDome, strokeColor.copy(alpha = 0.08f * androidFrac))
        drawPartial(androidDome, strokeColor, 2.9f * s, androidFrac)
        if (androidFrac > 0.48f) {
            drawPath(visorPath, Color(0xFF070B12).copy(alpha = ((androidFrac - 0.48f) * 2f).coerceIn(0f, 1f)))
        }
        if (coreFrac > 0.05f) {
            val eyeAlpha = (coreFrac * if (showOrbitalRing) corePulse else 1f).coerceIn(0f, 1f)
            val leftEye = Path().apply { moveTo(39f * s, 42.6f * s); lineTo(46.5f * s, 42.6f * s); lineTo(45.2f * s, 45.6f * s); lineTo(39f * s, 45.6f * s); close() }
            val rightEye = Path().apply { moveTo(53.5f * s, 42.6f * s); lineTo(61f * s, 42.6f * s); lineTo(61f * s, 45.6f * s); lineTo(54.8f * s, 45.6f * s); close() }
            drawPath(leftEye, accentColor.copy(alpha = eyeAlpha))
            drawPath(rightEye, accentColor.copy(alpha = eyeAlpha))
        }
        drawPartial(lowerTorso, strokeColor.copy(alpha = 0.72f), 2.2f * s, androidFrac)
        if (coreFrac > 0.1f) {
            drawPath(coreDiamond, accentColor.copy(alpha = coreFrac * if (showOrbitalRing) corePulse else 0.96f))
            drawCircle(Color.White.copy(alpha = 0.92f * coreFrac), 2.7f * s, Offset(50f * s, 65.4f * s))
        }
    }
}
