package com.primemonir.loader.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primemonir.loader.BuildConfig
import com.primemonir.loader.core.AppThemeMode
import com.primemonir.loader.core.LoaderPhase
import com.primemonir.loader.core.NavBarStyle
import com.primemonir.loader.core.NavTab
import com.primemonir.loader.core.RootEnvironment
import com.primemonir.loader.ui.theme.LocalPrimeBorderWidth
import com.primemonir.loader.ui.theme.LocalPrimePalette
import java.util.Locale

@Composable
fun PrimeStickyHeader(
    appName: String,
    phaseLabel: String,
    phase: LoaderPhase,
    themeMode: AppThemeMode,
    env: RootEnvironment,
    compactHeader: Boolean,
    showTelemetryStrip: Boolean,
    collapsed: Boolean,
    hapticsEnabled: Boolean,
    onBrandHomeClick: () -> Unit,
    onQuickToggleTheme: () -> Unit,
    onInfoClick: () -> Unit
) {
    val palette = LocalPrimePalette.current
    val isCompact = compactHeader || collapsed
    val padV by animateDpAsState(if (isCompact) 8.dp else 12.dp, tween(170, easing = FastOutSlowInEasing), label = "hdrPad")
    val borderAlpha by animateFloatAsState(if (collapsed) 1f else 0.5f, tween(170), label = "hdrBorder")

    val (pillColor, pillBg, isPulsing) = when (phase) {
        LoaderPhase.ACTIVE -> Triple(palette.success, palette.successSoft, true)
        LoaderPhase.SCANNING -> Triple(palette.warning, palette.warningSoft, true)
        LoaderPhase.DEPLOYING -> Triple(palette.accent, palette.accentSoft, true)
        LoaderPhase.ERROR -> Triple(palette.danger, palette.dangerSoft, false)
        LoaderPhase.STANDBY -> Triple(palette.textMuted, palette.surfaceElevated, false)
    }

    val headerGradient = Brush.verticalGradient(
        colors = listOf(palette.surfaceGlass, palette.surface.copy(alpha = 0.96f))
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(headerGradient)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = padV),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Clickable Executive Brand Cluster — taps jump straight to Home Dashboard Top!
            Row(
                modifier = Modifier
                    .primeClickable(
                        shape = RoundedCornerShape(14.dp),
                        hapticsEnabled = hapticsEnabled,
                        pressScale = 0.95f,
                        onClick = onBrandHomeClick
                    )
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PrimeLogoMark(size = if (isCompact) 30.dp else 36.dp)
                Spacer(modifier = Modifier.width(9.dp))
                Column(verticalArrangement = Arrangement.Center) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = appName.uppercase(),
                            color = palette.textPrimary,
                            fontSize = if (isCompact) 13.5.sp else 15.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.8.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.accentSoft)
                                .border(1.dp, palette.accent.copy(alpha = 0.38f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}",
                                color = palette.accent,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1
                            )
                        }
                    }
                    if (!isCompact) {
                        Text(
                            text = "KERNEL & ROOT SUITE",
                            color = palette.textMuted,
                            fontSize = 8.5.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.3.sp,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            StatusPillBadge(text = phaseLabel, color = pillColor, softBg = pillBg, pulsing = isPulsing)
            Spacer(modifier = Modifier.width(7.dp))

            PrimeCircleIconButton(
                icon = if (palette.isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                contentDescription = "Switch Theme",
                tint = palette.textSecondary,
                size = 33.dp,
                iconSize = 16.dp,
                hapticsEnabled = hapticsEnabled,
                onClick = onQuickToggleTheme
            )
            Spacer(modifier = Modifier.width(6.dp))
            PrimeCircleIconButton(
                icon = Icons.Rounded.Info,
                contentDescription = "Quick Info",
                tint = palette.accent,
                containerColor = palette.accentSoft,
                borderColor = palette.accent.copy(alpha = 0.35f),
                size = 33.dp,
                iconSize = 16.dp,
                hapticsEnabled = hapticsEnabled,
                onClick = onInfoClick
            )
        }

        // Optional Live Micro-Telemetry Header Strip when scrolled
        AnimatedVisibility(
            visible = showTelemetryStrip && collapsed && env.checked,
            enter = expandVertically(tween(170)) + fadeIn(tween(150)),
            exit = shrinkVertically(tween(150)) + fadeOut(tween(120))
        ) {
            val tempLabel = if (env.telemetry.batteryTempC > 0f) {
                String.format(Locale.US, "%.0f°C", env.telemetry.batteryTempC)
            } else env.telemetry.uptimeLabel

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surfaceElevated.copy(alpha = 0.72f))
                    .padding(horizontal = 16.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MicroStatChip(
                    icon = Icons.Rounded.Security,
                    text = env.rootManager,
                    tint = if (env.isRootGranted) palette.success else palette.danger
                )
                MicroStatChip(
                    icon = Icons.Rounded.Memory,
                    text = "K${env.kernelBranch.ifBlank { "?" }} • ${env.seLinuxMode.take(4)}",
                    tint = palette.accent
                )
                MicroStatChip(
                    icon = Icons.Rounded.Thermostat,
                    text = if (env.telemetry.batteryPercent >= 0) "${env.telemetry.batteryPercent}% • $tempLabel" else tempLabel,
                    tint = palette.textSecondary
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(LocalPrimeBorderWidth.current)
                .background(palette.border.copy(alpha = borderAlpha))
        )
    }
}

@Composable
private fun MicroStatChip(icon: ImageVector, text: String, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(12.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = text,
            color = LocalPrimePalette.current.textSecondary,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun PrimeNavBar(
    currentTab: NavTab,
    tabLabelFor: (NavTab) -> String,
    navBarStyle: NavBarStyle,
    visible: Boolean,
    hapticsEnabled: Boolean,
    onSelect: (NavTab) -> Unit,
    onReselect: (NavTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalPrimePalette.current
    val items: List<Pair<NavTab, ImageVector>> = remember {
        listOf(
            NavTab.HOME to Icons.Rounded.Home,
            NavTab.DEVICE to Icons.Rounded.PhoneAndroid,
            NavTab.MODULES to Icons.Rounded.GridView,
            NavTab.TOOLS to Icons.Rounded.Build,
            NavTab.SETTINGS to Icons.Rounded.Settings
        )
    }

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) { it + 56 } + fadeIn(tween(170)),
        exit = slideOutVertically(tween(180, easing = FastOutSlowInEasing)) { it + 56 } + fadeOut(tween(130)),
        modifier = modifier
    ) {
        if (navBarStyle == NavBarStyle.FLOATING_PILL) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(palette.surfaceGlass)
                        .border(LocalPrimeBorderWidth.current, palette.borderStrong, CircleShape)
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEach { (tab, icon) ->
                        MorphingNavItem(
                            label = tabLabelFor(tab),
                            icon = icon,
                            selected = tab == currentTab,
                            compact = true,
                            hapticsEnabled = hapticsEnabled,
                            onClick = { if (tab == currentTab) onReselect(tab) else onSelect(tab) }
                        )
                    }
                }
            }
        } else {
            // Docked Edge-to-Edge Executive Bottom Bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.surfaceGlass)
                    .navigationBarsPadding()
            ) {
                Box(modifier = Modifier.fillMaxWidth().height(LocalPrimeBorderWidth.current).background(palette.borderStrong))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEach { (tab, icon) ->
                        MorphingNavItem(
                            label = tabLabelFor(tab),
                            icon = icon,
                            selected = tab == currentTab,
                            compact = false,
                            hapticsEnabled = hapticsEnabled,
                            onClick = { if (tab == currentTab) onReselect(tab) else onSelect(tab) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MorphingNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    compact: Boolean,
    hapticsEnabled: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalPrimePalette.current
    val bg by animateColorAsState(
        targetValue = if (selected) palette.accentSoft else Color.Transparent,
        animationSpec = tween(180),
        label = "navItemBg"
    )
    val tint by animateColorAsState(
        targetValue = if (selected) palette.accent else palette.textMuted,
        animationSpec = tween(180),
        label = "navItemTint"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.12f else 0.96f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium),
        label = "navItemScale"
    )
    val shape = if (compact) CircleShape else RoundedCornerShape(14.dp)

    if (compact) {
        Row(
            modifier = Modifier
                .animateContentSize(spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMediumLow))
                .primeClickable(shape = shape, hapticsEnabled = hapticsEnabled, pressScale = 0.93f, onClick = onClick)
                .background(bg, shape)
                .border(
                    width = if (selected) 1.dp else 0.dp,
                    color = if (selected) palette.accent.copy(alpha = 0.32f) else Color.Transparent,
                    shape = shape
                )
                .padding(horizontal = if (selected) 12.dp else 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, label, tint = tint, modifier = Modifier.size(19.dp).scale(iconScale))
            AnimatedVisibility(visible = selected) {
                Text(
                    text = label,
                    color = tint,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(start = 5.dp)
                )
            }
        }
    } else {
        Column(
            modifier = Modifier
                .primeClickable(shape = shape, hapticsEnabled = hapticsEnabled, pressScale = 0.93f, onClick = onClick)
                .background(bg, shape)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, label, tint = tint, modifier = Modifier.size(20.dp).scale(iconScale))
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                color = tint,
                fontSize = 9.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
