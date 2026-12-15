package com.primemonir.loader.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primemonir.loader.core.AppAccent
import com.primemonir.loader.core.AppLanguage
import com.primemonir.loader.core.AppThemeMode
import com.primemonir.loader.core.BorderStylePreset
import com.primemonir.loader.core.CardStylePreset
import com.primemonir.loader.core.FontScalePreset

@Immutable
data class PrimePalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceGlass: Color,
    val border: Color,
    val borderStrong: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val success: Color,
    val successSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val danger: Color,
    val dangerSoft: Color
)

val LocalPrimeCardRadius = staticCompositionLocalOf<Dp> { 18.dp }
val LocalPrimeBorderWidth = staticCompositionLocalOf<Dp> { 1.dp }
val LocalPrimeCompactDensity = staticCompositionLocalOf { false }

val LocalPrimePalette = staticCompositionLocalOf {
    PrimePalette(
        isDark = false,
        background = Color(0xFFF4F6F9),
        surface = Color(0xFFFFFFFF),
        surfaceElevated = Color(0xFFEDF1F7),
        surfaceGlass = Color(0xF6FFFFFF),
        border = Color(0xFFE2E8F0),
        borderStrong = Color(0xFFCBD5E1),
        textPrimary = Color(0xFF0B0E14),
        textSecondary = Color(0xFF475569),
        textMuted = Color(0xFF64748B),
        accent = Color(0xFF2563EB),
        accentSoft = Color(0x182563EB),
        onAccent = Color(0xFFFFFFFF),
        success = Color(0xFF059669),
        successSoft = Color(0x18059669),
        warning = Color(0xFFD97706),
        warningSoft = Color(0x1AD97706),
        danger = Color(0xFFDC2626),
        dangerSoft = Color(0x1ADC2626)
    )
}

private val PrimeTypography = Typography(
    headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 26.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, letterSpacing = (-0.25).sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, letterSpacing = (-0.1).sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, letterSpacing = 0.2.sp),
    labelSmall = TextStyle(fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 0.3.sp)
)

@Composable
fun PrimeTheme(
    themeMode: AppThemeMode,
    accent: AppAccent,
    cardStyle: CardStylePreset = CardStylePreset.BALANCED,
    borderStyle: BorderStylePreset = BorderStylePreset.STANDARD,
    fontScale: FontScalePreset = FontScalePreset.STANDARD,
    compactDensity: Boolean = false,
    language: AppLanguage = AppLanguage.EN,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val effectiveMode = when (themeMode) {
        AppThemeMode.SYSTEM -> if (systemDark) AppThemeMode.NIGHT else AppThemeMode.DAY
        else -> themeMode
    }
    val isDark = effectiveMode != AppThemeMode.DAY

    val rawAccent = when (accent) {
        AppAccent.ELECTRIC_BLUE -> if (isDark) Color(0xFF3B82F6) else Color(0xFF2563EB)
        AppAccent.SLATE -> if (isDark) Color(0xFFCBD5E1) else Color(0xFF1E293B)
        AppAccent.EMERALD -> if (isDark) Color(0xFF10B981) else Color(0xFF059669)
        AppAccent.INDIGO -> if (isDark) Color(0xFF818CF8) else Color(0xFF4F46E5)
        AppAccent.AMBER -> if (isDark) Color(0xFFF59E0B) else Color(0xFFD97706)
        AppAccent.CRIMSON -> if (isDark) Color(0xFFF87171) else Color(0xFFDC2626)
        AppAccent.TEAL -> if (isDark) Color(0xFF2DD4BF) else Color(0xFF0D9488)
    }

    val onAccentColor = when {
        !isDark -> Color(0xFFFFFFFF)
        accent == AppAccent.SLATE -> Color(0xFF0B0E14)
        else -> Color(0xFFFFFFFF)
    }

    val target = when (effectiveMode) {
        AppThemeMode.DAY -> PrimePalette(
            isDark = false,
            background = Color(0xFFF4F6F9),
            surface = Color(0xFFFFFFFF),
            surfaceElevated = Color(0xFFEDF1F7),
            surfaceGlass = Color(0xF6FFFFFF),
            border = Color(0xFFE2E8F0),
            borderStrong = Color(0xFFCBD5E1),
            textPrimary = Color(0xFF0B0E14),
            textSecondary = Color(0xFF475569),
            textMuted = Color(0xFF64748B),
            accent = rawAccent,
            accentSoft = rawAccent.copy(alpha = 0.12f),
            onAccent = onAccentColor,
            success = Color(0xFF059669),
            successSoft = Color(0x18059669),
            warning = Color(0xFFD97706),
            warningSoft = Color(0x1AD97706),
            danger = Color(0xFFDC2626),
            dangerSoft = Color(0x1ADC2626)
        )
        AppThemeMode.NIGHT -> PrimePalette(
            isDark = true,
            background = Color(0xFF0B0E14),
            surface = Color(0xFF111622),
            surfaceElevated = Color(0xFF1A2233),
            surfaceGlass = Color(0xF2111622),
            border = Color(0xFF222C3E),
            borderStrong = Color(0xFF334155),
            textPrimary = Color(0xFFF8FAFC),
            textSecondary = Color(0xFF94A3B8),
            textMuted = Color(0xFF64748B),
            accent = rawAccent,
            accentSoft = rawAccent.copy(alpha = 0.16f),
            onAccent = onAccentColor,
            success = Color(0xFF10B981),
            successSoft = Color(0x1F10B981),
            warning = Color(0xFFF59E0B),
            warningSoft = Color(0x1FF59E0B),
            danger = Color(0xFFEF4444),
            dangerSoft = Color(0x1FEF4444)
        )
        else -> PrimePalette(
            isDark = true,
            background = Color(0xFF000000),
            surface = Color(0xFF090C11),
            surfaceElevated = Color(0xFF121720),
            surfaceGlass = Color(0xF2080B10),
            border = Color(0xFF1B232F),
            borderStrong = Color(0xFF2D3748),
            textPrimary = Color(0xFFF8FAFC),
            textSecondary = Color(0xFF94A3B8),
            textMuted = Color(0xFF64748B),
            accent = rawAccent,
            accentSoft = rawAccent.copy(alpha = 0.17f),
            onAccent = onAccentColor,
            success = Color(0xFF10B981),
            successSoft = Color(0x2210B981),
            warning = Color(0xFFF59E0B),
            warningSoft = Color(0x22F59E0B),
            danger = Color(0xFFEF4444),
            dangerSoft = Color(0x22EF4444)
        )
    }

    val animBg by animateColorAsState(target.background, tween(180), label = "bg")
    val animSurface by animateColorAsState(target.surface, tween(180), label = "surf")
    val animAccent by animateColorAsState(target.accent, tween(180), label = "acc")

    val animatedPalette = target.copy(
        background = animBg,
        surface = animSurface,
        accent = animAccent,
        accentSoft = animAccent.copy(alpha = if (isDark) 0.16f else 0.12f)
    )

    val m3Scheme = if (isDark) {
        darkColorScheme(
            primary = animatedPalette.accent,
            onPrimary = animatedPalette.onAccent,
            background = animatedPalette.background,
            onBackground = animatedPalette.textPrimary,
            surface = animatedPalette.surface,
            onSurface = animatedPalette.textPrimary,
            error = animatedPalette.danger
        )
    } else {
        lightColorScheme(
            primary = animatedPalette.accent,
            onPrimary = animatedPalette.onAccent,
            background = animatedPalette.background,
            onBackground = animatedPalette.textPrimary,
            surface = animatedPalette.surface,
            onSurface = animatedPalette.textPrimary,
            error = animatedPalette.danger
        )
    }

    val currentDensity = LocalDensity.current
    val scaledDensity = Density(
        density = currentDensity.density,
        fontScale = (currentDensity.fontScale * fontScale.scale).coerceIn(0.82f, 1.35f)
    )
    val layoutDir = if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalPrimePalette provides animatedPalette,
        LocalPrimeCardRadius provides cardStyle.cornerDp.dp,
        LocalPrimeBorderWidth provides borderStyle.widthDp.dp,
        LocalPrimeCompactDensity provides compactDensity,
        LocalDensity provides scaledDensity,
        LocalLayoutDirection provides layoutDir
    ) {
        MaterialTheme(colorScheme = m3Scheme, typography = PrimeTypography, content = content)
    }
}
