package com.primemonir.loader.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primemonir.loader.core.AppThemeMode
import com.primemonir.loader.core.HardwareTelemetry
import com.primemonir.loader.core.LoaderPhase
import com.primemonir.loader.core.NavBarStyle
import com.primemonir.loader.core.NavTab
import com.primemonir.loader.core.RootEnvironment
import com.primemonir.loader.ui.theme.LocalPrimeBorderWidth
import com.primemonir.loader.ui.theme.LocalPrimePalette
import java.util.Locale

/**
 * v1.0.3 Fixed 56.dp Clean Executive Sticky Header:
 *  - Constant 56.dp height across all scroll positions (zero layout jumping).
 *  - Clean brand mark + title only (version badge & subtitle moved to Settings -> About & Updates).
 *  - Separate [liveTelemetry] parameter avoids full-tree recomposition on hot telemetry ticks.
 */
@Composable
fun PrimeStickyHeader(
    appName: String,
    phaseLabel: String,
    phase: LoaderPhase,
    themeMode: AppThemeMode,
    env: RootEnvironment,
    showTelemetryStrip: Boolean,
    collapsed: Boolean,
    hapticsEnabled: Boolean,
    onBrandHomeClick: () -> Unit,
    onInfoClick: () -> Unit,
    liveTelemetry: HardwareTelemetry = env.telemetry
) {
    val palette = LocalPrimePalette.current
    val borderAlpha by animateFloatAsState(
        targetValue = if (collapsed) 1f else 0.48f,
        animationSpec = tween(160, easing = FastOutSlowInEasing),
        label = "hdrBorder"
    )

    val (pillColor, pillBg, isPulsing) = when (phase) {
        LoaderPhase.ACTIVE -> Triple(palette.success, palette.successSoft, true)
        LoaderPhase.SCANNING -> Triple(palette.warning, palette.warningSoft, true)
        LoaderPhase.DEPLOYING -> Triple(palette.accent, palette.accentSoft, true)
        LoaderPhase.ERROR -> Triple(palette.danger, palette.dangerSoft, false)
        LoaderPhase.STANDBY -> Triple(palette.textMuted, palette.surfaceElevated, false)
    }

    val headerGradient = remember(palette.surfaceGlass, palette.surface) {
        Brush.verticalGradient(
            colors = listOf(palette.surfaceGlass, palette.surface.copy(alpha = 0.96f))
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(headerGradient)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Fixed-height Brand Cluster — never wraps or overflows on compact screens
            Row(
                modifier = Modifier
                    .weight(1f)
                    .primeClickable(
                        shape = RoundedCornerShape(14.dp),
                        hapticsEnabled = hapticsEnabled,
                        pressScale = 0.96f,
                        onClick = onBrandHomeClick
                    )
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PrimeLogoMark(size = 30.dp)
                Spacer(modifier = Modifier.width(9.dp))
                Text(
                    text = appName.uppercase(),
                    color = palette.textPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            StatusPillBadge(text = phaseLabel, color = pillColor, softBg = pillBg, pulsing = isPulsing)
            Spacer(modifier = Modifier.width(7.dp))

            PrimeCircleIconButton(
                icon = Icons.Rounded.Info,
                contentDescription = "Quick Info",
                tint = palette.accent,
                containerColor = palette.accentSoft,
                borderColor = palette.accent.copy(alpha = 0.35f),
                size = 34.dp,
                iconSize = 16.dp,
                hapticsEnabled = hapticsEnabled,
                onClick = onInfoClick
            )
        }

        // Optional Live Micro-Telemetry Header Strip when scrolled
        AnimatedVisibility(
            visible = showTelemetryStrip && collapsed && env.checked,
            enter = expandVertically(tween(160, easing = FastOutSlowInEasing)) + fadeIn(tween(140)),
            exit = shrinkVertically(tween(140, easing = FastOutSlowInEasing)) + fadeOut(tween(110))
        ) {
            val liveTemp = if (liveTelemetry.cpuTempC > 0f) liveTelemetry.cpuTempC else liveTelemetry.batteryTempC
            val tempLabel = if (liveTemp > 0f) String.format(Locale.US, "%.0f°C", liveTemp) else liveTelemetry.uptimeLabel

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
                    text = if (liveTelemetry.batteryPercent >= 0) "${liveTelemetry.batteryPercent}% • $tempLabel" else tempLabel,
                    tint = palette.textSecondary
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(LocalPrimeBorderWidth.current)
                .graphicsLayer { alpha = borderAlpha }
                .background(palette.border)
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

/**
 * v1.0.3 Wobble-Free Bottom Navigation Bar:
 *  - Uses `RowScope.weight` animation (`tween(190ms, FastOutSlowInEasing)`) instead of fighting
 *    `animateContentSize` + `AnimatedVisibility` + bouncy springs.
 *  - Uses `Spring.DampingRatioNoBouncy` and `graphicsLayer` GPU scaling for silky 60/90/120Hz motion.
 */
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
        enter = slideInVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)) { it + 56 } + fadeIn(tween(150)),
        exit = slideOutVertically(tween(160, easing = FastOutSlowInEasing)) { it + 56 } + fadeOut(tween(120)),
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
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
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
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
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
private fun RowScope.MorphingNavItem(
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
        animationSpec = tween(190, easing = FastOutSlowInEasing),
        label = "navItemBg"
    )
    val tint by animateColorAsState(
        targetValue = if (selected) palette.accent else palette.textMuted,
        animationSpec = tween(190, easing = FastOutSlowInEasing),
        label = "navItemTint"
    )
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 0.96f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "navItemScale"
    )
    val shape = if (compact) CircleShape else RoundedCornerShape(14.dp)

    if (compact) {
        val itemWeight by animateFloatAsState(
            targetValue = if (selected) 2.05f else 1f,
            animationSpec = tween(190, easing = FastOutSlowInEasing),
            label = "navItemWeight"
        )
        val labelAlpha by animateFloatAsState(
            targetValue = if (selected) 1f else 0f,
            animationSpec = tween(150, easing = FastOutSlowInEasing),
            label = "navLabelAlpha"
        )

        Row(
            modifier = Modifier
                .weight(itemWeight)
                .height(42.dp)
                .primeClickable(shape = shape, hapticsEnabled = hapticsEnabled, pressScale = 0.95f, onClick = onClick)
                .background(bg, shape)
                .border(
                    width = if (selected) 1.dp else 0.dp,
                    color = if (selected) palette.accent.copy(alpha = 0.34f) else Color.Transparent,
                    shape = shape
                )
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier
                    .size(19.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
            )
            if (selected || labelAlpha > 0.05f) {
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = label,
                    color = tint,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    modifier = Modifier.graphicsLayer { alpha = labelAlpha }
                )
            }
        }
    } else {
        Column(
            modifier = Modifier
                .weight(1f)
                .primeClickable(shape = shape, hapticsEnabled = hapticsEnabled, pressScale = 0.95f, onClick = onClick)
                .background(bg, shape)
                .padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer {
                        scaleX = iconScale
                        scaleY = iconScale
                    }
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                color = tint,
                fontSize = 9.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
