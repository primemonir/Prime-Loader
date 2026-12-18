package com.primemonir.loader.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primemonir.loader.ui.theme.LocalPrimePalette

/**
 * Official PRIME LOADER Standalone Emblem (v1.0.3 PathMeasure Vector Engine):
 *  - Progressive Vector Stroke-Draw (`strokeProgress`: 0f..1f via pre-allocated PathMeasure)
 *  - Smooth Metallic Fill Reveal (`fillProgress`: 0f..1f)
 *  - Crimson/Blue Metallic Shimmer Sweep (`reflectionProgress`: 0f..1f)
 *  - ZERO per-frame Path or PathMeasure allocations.
 *  - Optically simplified geometry at <= 26.dp.
 */
@Composable
fun PrimeLogoMark(
    size: Dp = 44.dp,
    ringProgress: Float = 1f,
    monogramProgress: Float = 1f,
    secondaryProgress: Float = 1f,
    reflectionProgress: Float = -1f,
    strokeProgress: Float = 1f,
    fillProgress: Float = 1f,
    monochrome: Boolean = false,
    darkPaletteOverride: Boolean? = null,
    contentDesc: String? = "Prime Loader emblem",
    modifier: Modifier = Modifier
) {
    val palette = LocalPrimePalette.current
    val isDark = darkPaletteOverride ?: palette.isDark
    val useSmallOptics = size <= 26.dp

    val silver = if (monochrome) palette.textPrimary else if (isDark) Color(0xFFE2E8F0) else Color(0xFF0F172A)
    val silverMid = if (monochrome) palette.textPrimary else if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)
    val cavity = if (isDark) Color(0xFF070A0F) else Color(0xFF0B0E14)
    val crimson = if (monochrome) palette.textPrimary else if (isDark) Color(0xFFDC2626) else Color(0xFFB91C1C)
    val blue = if (monochrome) palette.textPrimary else if (isDark) Color(0xFF3B82F6) else Color(0xFF2563EB)
    val androidCol = if (monochrome) palette.textPrimary else if (isDark) Color(0xFFCBD5E1) else Color(0xFF334155)

    val rProg = ringProgress.coerceIn(0f, 1f)
    val mProg = monogramProgress.coerceIn(0f, 1f)
    val sProg = secondaryProgress.coerceIn(0f, 1f)
    val stProg = strokeProgress.coerceIn(0f, 1f)
    val flProg = fillProgress.coerceIn(0f, 1f)

    // Pre-allocated path pool (19 geometry paths + 1 PathMeasure segment buffer = ZERO per-frame allocations)
    val paths = remember { Array(19) { Path() } }
    val pathMeasure = remember { PathMeasure() }
    val segmentPath = remember { Path() }

    val semanticsMod = if (contentDesc != null) {
        Modifier.semantics { contentDescription = contentDesc }
    } else Modifier

    Canvas(modifier = modifier.size(size).then(semanticsMod)) {
        val sc = minOf(this.size.width, this.size.height) / 100f
        val strokeWidth = (1.55f * sc).coerceAtLeast(1.1f)
        val strokeStyle = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val drawStrokePhase = stProg > 0.005f && flProg < 0.995f

        fun buildPoly(idx: Int, pts: FloatArray, dx: Float = 0f, dy: Float = 0f): Path {
            val p = paths[idx]
            p.reset()
            var i = 0
            while (i < pts.size) {
                val x = (pts[i] + dx) * sc
                val y = (pts[i + 1] + dy) * sc
                if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                i += 2
            }
            p.close()
            return p
        }

        fun DrawScope.renderPoly(
            path: Path,
            fillColor: Color,
            layerAlpha: Float,
            strokeTint: Color = fillColor
        ) {
            val effFillAlpha = layerAlpha * flProg
            if (effFillAlpha > 0.01f) {
                drawPath(path, fillColor.copy(alpha = effFillAlpha))
            }
            if (drawStrokePhase && layerAlpha > 0.01f) {
                pathMeasure.setPath(path, false)
                val len = pathMeasure.length
                if (len > 0f) {
                    segmentPath.reset()
                    pathMeasure.getSegment(0f, len * stProg, segmentPath, true)
                    val strokeAlpha = (1f - flProg * 0.78f).coerceIn(0f, 1f) * layerAlpha
                    if (strokeAlpha > 0.01f) {
                        drawPath(segmentPath, color = strokeTint.copy(alpha = strokeAlpha), style = strokeStyle)
                    }
                }
            }
        }

        if (useSmallOptics) {
            if (rProg > 0.01f) {
                renderPoly(buildPoly(0, floatArrayOf(14f,50f, 19f,28f, 36f,15f, 38f,21f, 24f,32f, 20f,50f, 25f,68f, 38f,79f, 36f,85f, 19f,72f)), crimson, rProg)
                renderPoly(buildPoly(1, floatArrayOf(86f,50f, 81f,28f, 64f,15f, 62f,21f, 76f,32f, 80f,50f, 75f,68f, 62f,79f, 64f,85f, 81f,72f)), blue, rProg)
            }
            if (mProg > 0.01f) {
                renderPoly(buildPoly(2, floatArrayOf(30f,31f, 38f,37f, 38f,68f, 30f,77f)), crimson, mProg)
                renderPoly(buildPoly(3, floatArrayOf(30f,29f, 66f,29f, 79f,43f, 58f,63f, 34f,77f, 46f,60f, 54f,56f, 67f,44f, 60f,37f, 38f,37f)), silver, mProg)
                renderPoly(buildPoly(4, floatArrayOf(42f,41f, 60f,41f, 63f,44.5f, 53f,53f, 48.5f,50f, 55f,45f, 42f,45f)), blue, mProg)
            }
            return@Canvas
        }

        // Layer 1: Outer Segmented Architectural Ring & Lower Cradle
        if (rProg > 0.01f) {
            renderPoly(buildPoly(0, floatArrayOf(18f,25f, 27f,17f, 35f,13f, 37f,17f, 29f,21f, 22f,28f)), silverMid, rProg, silver)
            renderPoly(buildPoly(1, floatArrayOf(82f,25f, 73f,17f, 65f,13f, 63f,17f, 71f,21f, 78f,28f)), silverMid, rProg, silver)
            renderPoly(buildPoly(2, floatArrayOf(10f,46f, 12f,33f, 16f,28f, 20f,31f, 16f,36f, 15f,48f, 17f,62f, 22f,71f, 18f,74f, 12f,64f)), crimson, rProg)
            renderPoly(buildPoly(3, floatArrayOf(90f,46f, 88f,33f, 84f,28f, 80f,31f, 84f,36f, 85f,48f, 83f,62f, 78f,71f, 82f,74f, 88f,64f)), blue, rProg)
            renderPoly(buildPoly(4, floatArrayOf(24f,73f, 36f,82f, 50f,88f, 64f,82f, 76f,73f, 78f,77f, 65f,86f, 50f,92f, 35f,86f, 22f,77f)), silverMid, rProg, silver)
        }

        // Layer 2: Secondary Upper Hooded Crown + Lower Android Anchor
        if (sProg > 0.01f) {
            renderPoly(buildPoly(5, floatArrayOf(50f,10f, 49f,21f, 34f,33f, 32f,31f, 42f,18f)), silverMid, sProg, silver)
            renderPoly(buildPoly(6, floatArrayOf(50f,10f, 58f,18f, 68f,31f, 66f,33f, 51f,21f)), silver, sProg)
            if (!monochrome) {
                renderPoly(buildPoly(7, floatArrayOf(50f,22f, 63f,33f, 58f,36f, 42f,36f, 37f,33f)), cavity, sProg, silverMid)
                renderPoly(buildPoly(8, floatArrayOf(41f,29.5f, 48f,31.8f, 47.2f,33.4f, 42.5f,31.5f)), blue, sProg)
                renderPoly(buildPoly(9, floatArrayOf(59f,29.5f, 52f,31.8f, 52.8f,33.4f, 57.5f,31.5f)), crimson, sProg)
            }
            renderPoly(buildPoly(10, floatArrayOf(45.5f,78.5f, 46.8f,76.2f, 50f,75.3f, 53.2f,76.2f, 54.5f,78.5f)), androidCol, sProg)
            renderPoly(buildPoly(11, floatArrayOf(45.5f,79.4f, 54.5f,79.4f, 54.5f,83.2f, 52.5f,84.4f, 47.5f,84.4f, 45.5f,83.2f)), androidCol, sProg)
            renderPoly(buildPoly(12, floatArrayOf(38.5f,79.6f, 43.5f,79.6f, 43.5f,80.8f, 38.5f,80.8f)), silverMid, sProg * 0.85f)
            renderPoly(buildPoly(13, floatArrayOf(56.5f,79.6f, 61.5f,79.6f, 61.5f,80.8f, 56.5f,80.8f)), silverMid, sProg * 0.85f)
        }

        // Layer 3: HERO Central Custom Interlocking "P" Monogram
        if (mProg > 0.01f) {
            val pSpine = buildPoly(14, floatArrayOf(33f,39f, 39.5f,44f, 39.5f,67f, 33f,75f))
            val pBow = buildPoly(15, floatArrayOf(33f,37.5f, 63.5f,37.5f, 75.5f,49.5f, 56.5f,65.5f, 36.5f,76f, 46.5f,62f, 53.5f,59f, 65.5f,49.5f, 59f,43.5f, 39.5f,43.5f))
            val pInner = buildPoly(16, floatArrayOf(42f,46.5f, 59.5f,46.5f, 62.5f,49.5f, 53f,57f, 49.5f,55f, 56.5f,49.5f, 45f,49.5f))

            renderPoly(pSpine, crimson, mProg)
            renderPoly(pBow, silver, mProg)
            renderPoly(pInner, silverMid, mProg, silver)

            if (!monochrome) {
                val blueFacet = buildPoly(17, floatArrayOf(53f,57f, 62.5f,49.5f, 64.5f,51.2f, 55f,58.8f))
                renderPoly(blueFacet, blue, mProg)
            }
            val lowerBlade = buildPoly(18, floatArrayOf(34.5f,75.5f, 46.5f,57f, 51f,57f, 51f,61.5f, 43.5f,69f))
            renderPoly(lowerBlade, silver, mProg)

            // Layer 4: Crimson/Blue One-Shot Metallic Shimmer Sweep clipped to central P
            if (!monochrome && flProg > 0.5f && reflectionProgress in 0.001f..0.999f) {
                val sweep = (-18f + reflectionProgress * 136f) * sc
                val band = 20f * sc
                val shimmerBrush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        crimson.copy(alpha = 0.24f),
                        Color.White.copy(alpha = 0.34f),
                        blue.copy(alpha = 0.24f),
                        Color.Transparent
                    ),
                    start = Offset(sweep - band, sweep - band),
                    end = Offset(sweep + band, sweep + band)
                )
                clipPath(pBow) { drawRect(shimmerBrush) }
                clipPath(pSpine) { drawRect(shimmerBrush) }
            }
        }
    }
}

/**
 * Complete Brand Lockup (Emblem + PRIME LOADER Wordmark + Dual Crimson/Blue Accent Bar).
 */
@Composable
fun PrimeWordmarkLockup(
    emblemSize: Dp = 84.dp,
    subtitle: String = "ANDROID ROOT & KERNEL SUITE",
    modifier: Modifier = Modifier
) {
    val palette = LocalPrimePalette.current
    val crimson = if (palette.isDark) Color(0xFFDC2626) else Color(0xFFB91C1C)
    val blue = if (palette.isDark) Color(0xFF3B82F6) else Color(0xFF2563EB)

    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        PrimeLogoMark(size = emblemSize, contentDesc = "Prime Loader official emblem")
        Spacer(modifier = Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("PRIME", color = palette.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 3.5.sp)
            Spacer(modifier = Modifier.width(7.dp))
            Text("LOADER", color = palette.textSecondary, fontSize = 22.sp, fontWeight = FontWeight.Normal, letterSpacing = 3.5.sp)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(modifier = Modifier.width(16.dp).height(2.dp).clip(CircleShape).background(crimson))
            Box(modifier = Modifier.width(16.dp).height(2.dp).clip(CircleShape).background(blue))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = subtitle,
                color = palette.textMuted,
                fontSize = 9.5.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.5.sp
            )
        }
    }
}
