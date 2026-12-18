package com.primemonir.loader.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.primemonir.loader.BuildConfig
import com.primemonir.loader.core.AppAccent
import com.primemonir.loader.core.AppLanguage
import com.primemonir.loader.core.AppThemeMode
import com.primemonir.loader.core.BorderStylePreset
import com.primemonir.loader.core.CardStylePreset
import com.primemonir.loader.core.ConfigBackupManager
import com.primemonir.loader.core.ExecutionEngineMode
import com.primemonir.loader.core.FontScalePreset
import com.primemonir.loader.core.HideProbeStatus
import com.primemonir.loader.core.HideSyncAuditReport
import com.primemonir.loader.core.LogEntry
import com.primemonir.loader.core.NavBarStyle
import com.primemonir.loader.core.SettingsSubPage
import com.primemonir.loader.core.SpeedPreset
import com.primemonir.loader.core.UpdateStatus
import com.primemonir.loader.core.UserSettings
import com.primemonir.loader.ui.components.PrimeCard
import com.primemonir.loader.ui.components.PrimeCircleIconButton
import com.primemonir.loader.ui.components.PrimeHaptic
import com.primemonir.loader.ui.components.PrimeLogoMark
import com.primemonir.loader.ui.components.PrimeWordmarkLockup
import com.primemonir.loader.ui.components.PrimeSwitch
import com.primemonir.loader.ui.components.SlideToConfirmBar
import com.primemonir.loader.ui.components.StatusPillBadge
import com.primemonir.loader.ui.components.openExternalUrl
import com.primemonir.loader.ui.components.openGitHubDirect
import com.primemonir.loader.ui.components.openTelegramDirect
import com.primemonir.loader.ui.components.openWhatsAppUsername
import com.primemonir.loader.ui.components.primeClickable
import com.primemonir.loader.ui.strings.PrimeStrings
import com.primemonir.loader.ui.theme.LocalPrimePalette
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    subPage: SettingsSubPage,
    settings: UserSettings,
    strings: PrimeStrings,
    logs: List<LogEntry>,
    updateStatus: UpdateStatus,
    configBackupMsg: String,
    listState: LazyListState,
    onOpenSubPage: (SettingsSubPage) -> Unit,
    onBackToHub: () -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetTheme: (AppThemeMode) -> Unit,
    onSetAccent: (AppAccent) -> Unit,
    onSetCardStyle: (CardStylePreset) -> Unit,
    onSetBorderStyle: (BorderStylePreset) -> Unit,
    onSetFontScale: (FontScalePreset) -> Unit,
    onSetNavBarStyle: (NavBarStyle) -> Unit,
    onSetNavAutoHide: (Boolean) -> Unit,
    onSetTelemetryStrip: (Boolean) -> Unit,
    onSetCompactDensity: (Boolean) -> Unit,
    onSetAnimSpeed: (SpeedPreset) -> Unit,
    onSetLogSpeed: (SpeedPreset) -> Unit,
    onSetHaptics: (Boolean) -> Unit,
    onSetExecutionMode: (ExecutionEngineMode) -> Unit,
    onSetAutoVerify: (Boolean) -> Unit,
    onSetCoreShredder: (Boolean) -> Unit,
    onSetSessionGuard: (Boolean) -> Unit,
    onSetAutoSelectProfile: (Boolean) -> Unit,
    onSetAutoBoot: (Boolean) -> Unit,
    onSetBootApplyKernel: (Boolean) -> Unit,
    onSetBootApplyMem: (Boolean) -> Unit,
    onSetBootApplyIo: (Boolean) -> Unit,
    onSetBootApplyThermal: (Boolean) -> Unit,
    onSetBootDelay: (Int) -> Unit,
    onSetWatchdog: (Boolean) -> Unit,
    onSetAutoCheckUpdate: (Boolean) -> Unit,
    onSetAutoUpdateRoot: (Boolean) -> Unit,
    onSetLogBuffer: (Int) -> Unit,
    onSetShowLogMs: (Boolean) -> Unit,
    onSetConsoleFontSize: (Int) -> Unit,
    onSetAutoClearLogs: (Boolean) -> Unit,
    onClearLogs: () -> Unit,
    onExportLogsFile: () -> Unit,
    onSetFlagSecure: (Boolean) -> Unit,
    onSetAppLock: (Boolean) -> Unit,
    onSetStealthDisguise: (Boolean) -> Unit,
    onExportConfigJson: () -> Unit,
    onImportConfigJson: () -> Unit,
    onPanicReset: () -> Unit,
    onRemoveCustomPayload: () -> Unit,
    onResetAllSettings: () -> Unit,
    onCheckUpdatesWithModal: () -> Unit,
    onInstallUpdateRoot: () -> Unit,
    onCancelUpdate: () -> Unit,
    hideAuditReport: HideSyncAuditReport = HideSyncAuditReport(),
    auditingHide: Boolean = false,
    onRunHideAudit: () -> Unit = {},
    onSetCloakRecents: (Boolean) -> Unit = {},
    onSetLoadAndAutoExit: (Boolean) -> Unit = {},
    onClearPanicQuarantine: () -> Unit = {}
) {
    val animMs = (160 * settings.animationSpeed.factor).toInt().coerceAtLeast(1)

    AnimatedContent(
        targetState = subPage,
        transitionSpec = {
            val entering = targetState != SettingsSubPage.HUB
            val inSlide = slideInHorizontally(tween(animMs, easing = FastOutSlowInEasing)) { if (entering) it / 4 else -it / 4 }
            val outSlide = slideOutHorizontally(tween(animMs, easing = FastOutSlowInEasing)) { if (entering) -it / 5 else it / 5 }
            (inSlide + fadeIn(tween(animMs))).togetherWith(outSlide + fadeOut(tween(animMs)))
        },
        label = "settingsSubNav",
        modifier = Modifier.fillMaxSize()
    ) { page ->
        when (page) {
            SettingsSubPage.HUB -> SettingsHubView(settings, strings, updateStatus, listState, onOpenSubPage)
            SettingsSubPage.APPEARANCE -> AppearanceSubScreen(
                settings = settings, onBack = onBackToHub,
                onSetTheme = onSetTheme, onSetAccent = onSetAccent,
                onSetCardStyle = onSetCardStyle, onSetBorderStyle = onSetBorderStyle,
                onSetFontScale = onSetFontScale, onSetNavBarStyle = onSetNavBarStyle,
                onSetNavAutoHide = onSetNavAutoHide,
                onSetTelemetryStrip = onSetTelemetryStrip, onSetCompact = onSetCompactDensity,
                onSetAnimSpeed = onSetAnimSpeed, onSetHaptics = onSetHaptics
            )
            SettingsSubPage.LANGUAGE -> LanguageSubScreen(settings, onBackToHub, onSetLanguage)
            SettingsSubPage.KERNEL_ENGINE -> KernelEngineSubScreen(settings, onBackToHub, onSetExecutionMode, onSetAutoVerify, onSetCoreShredder, onSetSessionGuard, onSetAutoSelectProfile, onSetLoadAndAutoExit, onClearPanicQuarantine)
            SettingsSubPage.BOOT_AUTOMATION -> BootAutomationSubScreen(settings, onBackToHub, onSetAutoBoot, onSetBootApplyKernel, onSetBootApplyMem, onSetBootApplyIo, onSetBootApplyThermal, onSetBootDelay, onSetWatchdog)
            SettingsSubPage.AUTO_UPDATES -> AutoUpdatesSubScreen(settings, strings, updateStatus, onBackToHub, onSetAutoCheckUpdate, onSetAutoUpdateRoot, onCheckUpdatesWithModal, onInstallUpdateRoot, onCancelUpdate)
            SettingsSubPage.CONSOLE_LOGGING -> ConsoleLoggingSubScreen(settings, logs, onBackToHub, onSetLogSpeed, onSetLogBuffer, onSetShowLogMs, onSetConsoleFontSize, onSetAutoClearLogs, onClearLogs, onExportLogsFile)
            SettingsSubPage.PRIVACY_SECURITY -> PrivacySecuritySubScreen(settings, hideAuditReport, auditingHide, onBackToHub, onSetFlagSecure, onSetCloakRecents, onSetLoadAndAutoExit, onSetAppLock, onSetStealthDisguise, onRunHideAudit)
            SettingsSubPage.MAINTENANCE -> MaintenanceSubScreen(settings, configBackupMsg, onBackToHub, onExportConfigJson, onImportConfigJson, onPanicReset, onRemoveCustomPayload, onResetAllSettings)
            SettingsSubPage.USER_MANUAL -> UserManualSubScreen(settings, onBackToHub)
            SettingsSubPage.ABOUT_APP -> AboutAppSubScreen(settings, onBackToHub) { onOpenSubPage(SettingsSubPage.AUTO_UPDATES) }
            SettingsSubPage.DEVELOPER_PROFILE -> DeveloperProfileSubScreen(settings, strings, onBackToHub)
        }
    }
}

@Composable
private fun SettingsHubView(
    settings: UserSettings,
    strings: PrimeStrings,
    updateStatus: UpdateStatus,
    listState: LazyListState,
    onOpen: (SettingsSubPage) -> Unit
) {
    val palette = LocalPrimePalette.current
    val bn = settings.language == AppLanguage.BN

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 132.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(bottom = 4.dp)) {
                Text(strings.settingsTitle, color = palette.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Text(strings.settingsSubtitle, color = palette.textSecondary, fontSize = 11.5.sp)
            }
        }

        item { CategoryGroupLabel(if (bn) "ডিজাইন ও ভাষা" else "INTERFACE & PERSONALIZATION") }
        item {
            SettingsHubRow(
                icon = Icons.Rounded.Palette, iconTint = palette.accent,
                title = if (bn) "অ্যাপিয়ারেন্স ও ডিসপ্লে" else "Appearance & Display",
                subtitle = if (bn) "থিম, ৬টি কালার, ফন্ট, বর্ডার, নেভ বার ও হ্যাপটিক" else "4 themes, 6 accents, font scale, borders, nav bar & haptics",
                badge = settings.themeMode.name, hapticsEnabled = settings.hapticsEnabled
            ) { onOpen(SettingsSubPage.APPEARANCE) }
        }
        item {
            SettingsHubRow(
                icon = Icons.Rounded.Language, iconTint = Color(0xFF0284C7),
                title = if (bn) "ভাষা (৬টি ভাষা)" else "Language (6 Languages)",
                subtitle = "English, বাংলা, हिन्दी, العربية, Indonesia, Русский",
                badge = settings.language.code.uppercase(), hapticsEnabled = settings.hapticsEnabled
            ) { onOpen(SettingsSubPage.LANGUAGE) }
        }

        item { CategoryGroupLabel(if (bn) "কার্নেল ইঞ্জিন ও আপডেট" else "KERNEL ENGINE & UPDATES") }
        item {
            SettingsHubRow(
                icon = Icons.Rounded.Memory, iconTint = palette.success,
                title = if (bn) "কার্নেল ইঞ্জিন ও এক্সিকিউশন" else "Kernel Engine & Execution",
                subtitle = if (bn) "ELF বনাম sh মোড, স্মার্ট ম্যাচার, সেশন গার্ড ও শ্রেডার" else "ELF vs sh mode, Smart Matcher v2, session guard & shredder",
                badge = "MT-FAST", hapticsEnabled = settings.hapticsEnabled
            ) { onOpen(SettingsSubPage.KERNEL_ENGINE) }
        }
        item {
            SettingsHubRow(
                icon = Icons.Rounded.AutoMode, iconTint = palette.accent,
                title = if (bn) "বুট অটোমেশন" else "Boot Automation",
                subtitle = if (bn) "অটো-স্টার্ট উইথ বুট, ডিলে টাইমার ও ওয়াচডগ" else "Auto-start on boot, boot delay & Bootloop Watchdog",
                badge = if (settings.autoStartWithBoot) "${settings.bootDelaySeconds}s" else "OFF", hapticsEnabled = settings.hapticsEnabled
            ) { onOpen(SettingsSubPage.BOOT_AUTOMATION) }
        }
        item {
            SettingsHubRow(
                icon = Icons.Rounded.SystemUpdate, iconTint = Color(0xFF059669),
                title = if (bn) "আপডেট ও রিলিজ সেন্টার" else "Updates & Releases Center",
                subtitle = if (bn) "রুট সাইলেন্ট অটো-আপডেট, SHA-256 ও চেক নাউ" else "Unified GitHub updater, SHA-256 check & silent Root install",
                badge = if (updateStatus.hasUpdate) "NEW" else if (settings.autoUpdateWithRoot) "AUTO ON" else "MANUAL",
                hapticsEnabled = settings.hapticsEnabled
            ) { onOpen(SettingsSubPage.AUTO_UPDATES) }
        }

        item { CategoryGroupLabel(if (bn) "কনসোল, প্রাইভেসি ও ব্যাকআপ" else "CONSOLE, PRIVACY & BACKUP") }
        item {
            SettingsHubRow(
                icon = Icons.Rounded.Terminal, iconTint = Color(0xFF6366F1),
                title = if (bn) "কনসোল ও লগিং" else "Console & Logging",
                subtitle = if (bn) "রেন্ডার স্পিড, বাফার লিমিট, মিলিসেকেন্ড ও এক্সপোর্ট" else "Render speed, buffer capacity, timestamps & export",
                badge = "${settings.logBufferLimit}", hapticsEnabled = settings.hapticsEnabled
            ) { onOpen(SettingsSubPage.CONSOLE_LOGGING) }
        }
        item {
            SettingsHubRow(
                icon = Icons.Rounded.Lock, iconTint = palette.warning,
                title = if (bn) "প্রাইভেসি ও সিকিউরিটি" else "Privacy & Security",
                subtitle = if (bn) "স্ক্রিনশট/রিসেন্টস টগল, বায়োমেট্রিক লক ও ডিসগাইজ" else "Screenshots/Recents, Biometric Lock & Disguise Icon",
                badge = if (settings.hideRecentsAndScreenshots) "SHIELD" else "NORMAL", hapticsEnabled = settings.hapticsEnabled
            ) { onOpen(SettingsSubPage.PRIVACY_SECURITY) }
        }
        item {
            SettingsHubRow(
                icon = Icons.Rounded.CleaningServices, iconTint = palette.danger,
                title = if (bn) "ব্যাকআপ, মেইনটেন্যান্স ও রিসেট" else "Backup, Maintenance & Reset",
                subtitle = if (bn) "JSON কনফিগ ব্যাকআপ/রিস্টোর, সেশন ক্লিন ও রিসেট" else "JSON config backup/restore, temp vault & factory defaults",
                badge = "JSON", hapticsEnabled = settings.hapticsEnabled
            ) { onOpen(SettingsSubPage.MAINTENANCE) }
        }

        item { CategoryGroupLabel(if (bn) "ডকুমেন্টেশন ও ব্র্যান্ড" else "DOCUMENTATION & BRAND") }
        item {
            SettingsHubRow(
                icon = Icons.Rounded.MenuBook, iconTint = Color(0xFF6366F1),
                title = if (bn) "ইউজার ম্যানুয়াল" else "User Manual",
                subtitle = if (bn) "বুটলোপ গার্ডিয়ান, ডিভাইস অডিট ও সব টুলের গাইড" else "Complete step-by-step guide for every Prime Loader system",
                badge = "GUIDE", hapticsEnabled = settings.hapticsEnabled
            ) { onOpen(SettingsSubPage.USER_MANUAL) }
        }
        item {
            SettingsHubRow(
                icon = Icons.Rounded.Info, iconTint = palette.accent,
                title = if (bn) "অ্যাবাউট প্রাইম লোডার" else "About Prime Loader",
                subtitle = if (bn) "ভার্সন v${BuildConfig.VERSION_NAME}, আর্কিটেকচার ও বিল্ড তথ্য" else "Version v${BuildConfig.VERSION_NAME}, architecture & build info",
                badge = "v${BuildConfig.VERSION_NAME}", hapticsEnabled = settings.hapticsEnabled
            ) { onOpen(SettingsSubPage.ABOUT_APP) }
        }
        item {
            SettingsHubRow(
                icon = Icons.Rounded.Person, iconTint = palette.success,
                title = if (bn) "ডেভেলপার প্রোফাইল" else "Developer Profile",
                subtitle = "PRIME MÔNÎR — Telegram, WhatsApp, Web & GitHub",
                badge = "PRIME", hapticsEnabled = settings.hapticsEnabled
            ) { onOpen(SettingsSubPage.DEVELOPER_PROFILE) }
        }
    }
}

@Composable
private fun SubPageScaffold(
    title: String,
    subtitle: String,
    hapticsEnabled: Boolean,
    onBack: () -> Unit,
    content: LazyListScope.() -> Unit
) {
    val palette = LocalPrimePalette.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                PrimeCircleIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = palette.textPrimary,
                    containerColor = palette.surface,
                    borderColor = palette.borderStrong,
                    size = 38.dp,
                    iconSize = 19.dp,
                    hapticsEnabled = hapticsEnabled,
                    onClick = onBack
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(title, color = palette.textPrimary, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                    Text(subtitle, color = palette.textSecondary, fontSize = 11.sp)
                }
            }
        }
        content()
    }
}

@Composable
private fun AppearanceSubScreen(
    settings: UserSettings,
    onBack: () -> Unit,
    onSetTheme: (AppThemeMode) -> Unit,
    onSetAccent: (AppAccent) -> Unit,
    onSetCardStyle: (CardStylePreset) -> Unit,
    onSetBorderStyle: (BorderStylePreset) -> Unit,
    onSetFontScale: (FontScalePreset) -> Unit,
    onSetNavBarStyle: (NavBarStyle) -> Unit,
    onSetNavAutoHide: (Boolean) -> Unit,
    onSetTelemetryStrip: (Boolean) -> Unit,
    onSetCompact: (Boolean) -> Unit,
    onSetAnimSpeed: (SpeedPreset) -> Unit,
    onSetHaptics: (Boolean) -> Unit
) {
    val palette = LocalPrimePalette.current
    SubPageScaffold("Appearance & Display", "Full visual customization, geometry, typography & chrome", settings.hapticsEnabled, onBack) {
        item {
            PrimeCard(borderColor = palette.accent.copy(alpha = 0.55f), containerColor = palette.accentSoft) {
                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    PrimeLogoMark(size = 40.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Live Theme Preview", color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                        Text("${settings.themeMode.name} • ${settings.accent.name} • ${settings.cardStyle.name} • ${settings.fontScale.name}", color = palette.textSecondary, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                    }
                    StatusPillBadge("ACTIVE", palette.accent, palette.surface)
                }
            }
        }
        item {
            PrimeCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column {
                        Text("Color Theme (Day Mode Default)", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(8.dp))
                        SegmentedRow(
                            options = listOf(AppThemeMode.DAY to "Day", AppThemeMode.NIGHT to "Night", AppThemeMode.AMOLED to "AMOLED", AppThemeMode.SYSTEM to "Auto"),
                            selected = settings.themeMode, hapticsEnabled = settings.hapticsEnabled, onSelect = onSetTheme
                        )
                    }
                    Column {
                        Text("Accent Color Palette (Electric Blue Default)", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(8.dp))
                        val accents = listOf(
                            Triple(AppAccent.ELECTRIC_BLUE, "Electric", Color(0xFF2563EB)),
                            Triple(AppAccent.SLATE, "Titanium", Color(0xFF475569)),
                            Triple(AppAccent.EMERALD, "Emerald", Color(0xFF059669)),
                            Triple(AppAccent.INDIGO, "Indigo", Color(0xFF4F46E5)),
                            Triple(AppAccent.AMBER, "Amber", Color(0xFFD97706)),
                            Triple(AppAccent.CRIMSON, "Crimson", Color(0xFFDC2626)),
                            Triple(AppAccent.TEAL, "Teal", Color(0xFF0D9488))
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            accents.chunked(3).forEach { rowItems ->
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    rowItems.forEach { (acc, name, swatch) ->
                                        val isSel = settings.accent == acc
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .primeClickable(RoundedCornerShape(10.dp), hapticsEnabled = settings.hapticsEnabled) { onSetAccent(acc) }
                                                .background(if (isSel) swatch.copy(alpha = 0.15f) else palette.surfaceElevated, RoundedCornerShape(10.dp))
                                                .border(1.dp, if (isSel) swatch else palette.border, RoundedCornerShape(10.dp))
                                                .padding(vertical = 9.dp),
                                            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(swatch))
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(name, color = if (isSel) swatch else palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            PrimeCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column {
                        Text("Card Corner Radius", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(8.dp))
                        SegmentedRow(listOf(CardStylePreset.SHARP to "Sharp (12)", CardStylePreset.BALANCED to "Balanced", CardStylePreset.SOFT to "Soft (24)"), settings.cardStyle, settings.hapticsEnabled, onSetCardStyle)
                    }
                    Column {
                        Text("Card Border Weight", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(8.dp))
                        SegmentedRow(listOf(BorderStylePreset.SUBTLE to "Subtle", BorderStylePreset.STANDARD to "Standard", BorderStylePreset.CRISP to "Crisp"), settings.borderStyle, settings.hapticsEnabled, onSetBorderStyle)
                    }
                    Column {
                        Text("Typography Scale", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(8.dp))
                        SegmentedRow(listOf(FontScalePreset.SMALL to "Compact", FontScalePreset.STANDARD to "Standard", FontScalePreset.LARGE to "Large"), settings.fontScale, settings.hapticsEnabled, onSetFontScale)
                    }
                }
            }
        }

        item {
            PrimeCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column {
                        Text("Bottom Navigation Style", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(8.dp))
                        SegmentedRow(listOf(NavBarStyle.FLOATING_PILL to "Floating Pill", NavBarStyle.DOCKED_BAR to "Docked Bar"), settings.navBarStyle, settings.hapticsEnabled, onSetNavBarStyle)
                    }
                    Column {
                        Text("UI Animation Speed", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(8.dp))
                        SegmentedRow(listOf(SpeedPreset.INSTANT to "Instant", SpeedPreset.FAST to "Snappy", SpeedPreset.NORMAL to "Smooth"), settings.animationSpeed, settings.hapticsEnabled, onSetAnimSpeed)
                    }
                    ToggleSettingRow("Auto-Hide Nav Bar on Scroll", "Hides bottom navigation while scrolling down for full reading space", settings.navAutoHideOnScroll, settings.hapticsEnabled, onSetNavAutoHide)
                    ToggleSettingRow("Live Header Telemetry Strip", "Shows Root, Kernel, Battery & Temp under header when scrolled", settings.telemetryStripEnabled, settings.hapticsEnabled, onSetTelemetryStrip)
                    ToggleSettingRow("Compact Card Density", "Tightens vertical spacing across all tabs to show more data", settings.compactDensity, settings.hapticsEnabled, onSetCompact)
                    ToggleSettingRow("Tactile Haptic Feedback", "Crisp vibration on taps, switches, sliders & verification modals", settings.hapticsEnabled, settings.hapticsEnabled, onSetHaptics)
                }
            }
        }
    }
}

@Composable
private fun LanguageSubScreen(settings: UserSettings, onBack: () -> Unit, onSetLanguage: (AppLanguage) -> Unit) {
    val palette = LocalPrimePalette.current
    SubPageScaffold("Language (6 Languages)", "Instant localization across all 5 tabs (Arabic supports RTL)", settings.hapticsEnabled, onBack) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                AppLanguage.entries.forEach { lang ->
                    val sel = settings.language == lang
                    PrimeCard(
                        containerColor = if (sel) palette.accentSoft else palette.surface,
                        borderColor = if (sel) palette.accent else palette.border,
                        hapticsEnabled = settings.hapticsEnabled,
                        onClick = { onSetLanguage(lang) }
                    ) {
                        Row(modifier = Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(11.dp))
                                    .background(if (sel) palette.accent else palette.surfaceElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(lang.code.uppercase(), color = if (sel) palette.onAccent else palette.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace)
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(lang.nativeName, color = if (sel) palette.accent else palette.textPrimary, fontSize = 15.5.sp, fontWeight = FontWeight.Bold)
                                Text(if (lang.isRtl) "${lang.englishName} • RTL Layout" else lang.englishName, color = palette.textSecondary, fontSize = 11.5.sp)
                            }
                            if (sel) StatusPillBadge("ACTIVE", palette.accent, palette.accentSoft)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KernelEngineSubScreen(
    settings: UserSettings,
    onBack: () -> Unit,
    onSetMode: (ExecutionEngineMode) -> Unit,
    onSetAutoVerify: (Boolean) -> Unit,
    onSetShredder: (Boolean) -> Unit,
    onSetSessionGuard: (Boolean) -> Unit,
    onSetAutoSelect: (Boolean) -> Unit,
    onSetLoadAndAutoExit: (Boolean) -> Unit,
    onClearPanicQuarantine: () -> Unit
) {
    val palette = LocalPrimePalette.current
    SubPageScaffold("Kernel Engine & Execution", "Atomic tmpfs lock, RAM staging & anti-panic controls", settings.hapticsEnabled, onBack) {
        if (settings.quarantinedProfileId.isNotBlank() || settings.quarantinedPayloadSha.isNotBlank()) {
            item {
                PrimeCard(borderColor = palette.danger.copy(alpha = 0.7f)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("PANIC CIRCUIT BREAKER — QUARANTINE ACTIVE", color = palette.danger, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
                        Text(
                            settings.quarantinedReason.ifBlank { "Profile '${settings.quarantinedProfileId}' was quarantined after a suspected mid-load kernel panic." },
                            color = palette.textPrimary, fontSize = 12.sp, lineHeight = 16.sp
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(38.dp)
                                .primeClickable(RoundedCornerShape(10.dp), hapticsEnabled = settings.hapticsEnabled, hapticType = PrimeHaptic.CONFIRM, onClick = onClearPanicQuarantine)
                                .background(palette.dangerSoft, RoundedCornerShape(10.dp))
                                .border(1.dp, palette.danger.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text("Clear Panic Quarantine", color = palette.danger, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        item {
            PrimeCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column {
                        Text("Injection Engine Strategy", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(8.dp))
                        SegmentedRow(
                            listOf(ExecutionEngineMode.AUTO_ELF_FIRST to "Auto ELF", ExecutionEngineMode.DIRECT_SH_SCRIPT to "MT Script", ExecutionEngineMode.STRICT_ELF_ONLY to "Strict ELF"),
                            settings.executionEngineMode, settings.hapticsEnabled, onSetMode
                        )
                    }
                    ToggleSettingRow("Smart Auto-Profile Matcher v2", "Auto-selects the bundled driver matching kernel branch, ABI & ELF vermagic", settings.autoSelectMatchingProfile, settings.hapticsEnabled, onSetAutoSelect)
                    ToggleSettingRow("Instant Post-Load Verification", "Runs sub-100ms dmesg + boot_id proof check right after insmod", settings.autoVerifyPostLoad, settings.hapticsEnabled, onSetAutoVerify)
                    ToggleSettingRow("Atomic Session Lock (Double-Run Blocker)", "Uses atomic /dev tmpfs lock (boot_id + SHA-256) to block duplicate insmod panics", settings.sessionGuardEnabled, settings.hapticsEnabled, onSetSessionGuard)
                    ToggleSettingRow("RAM tmpfs Staging & Auto-Shredder", "Stages .ko in /dev tmpfs (chmod 700) and zero-shreds private temp immediately after load", settings.coreTempShredderEnabled, settings.hapticsEnabled, onSetShredder)
                    ToggleSettingRow("Load & Auto-Exit Mode", "Closes root shell & exits Prime Loader automatically right after verified load & cleanup", settings.loadAndAutoExit, settings.hapticsEnabled, onSetLoadAndAutoExit)
                }
            }
        }
    }
}

@Composable
private fun BootAutomationSubScreen(
    settings: UserSettings,
    onBack: () -> Unit,
    onSetAutoBoot: (Boolean) -> Unit,
    onSetBootApplyKernel: (Boolean) -> Unit,
    onSetBootApplyMem: (Boolean) -> Unit,
    onSetBootApplyIo: (Boolean) -> Unit,
    onSetBootApplyThermal: (Boolean) -> Unit,
    onSetBootDelay: (Int) -> Unit,
    onSetWatchdog: (Boolean) -> Unit
) {
    val palette = LocalPrimePalette.current
    SubPageScaffold("Boot Automation", "Explicit per-operation opt-in & bootloop watchdog policy", settings.hapticsEnabled, onBack) {
        item {
            PrimeCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    ToggleSettingRow("Enable Boot Automation Master Switch", "OFF by default. Each boot action below also requires explicit opt-in.", settings.autoStartWithBoot, settings.hapticsEnabled, onSetAutoBoot)
                    ToggleSettingRow("Opt-In: Load Verified Kernel Driver at Boot", "Runs ONLY if payload is EXACT_RELEASE_VERIFIED on the current kernel", settings.bootApplyKernelDriver, settings.hapticsEnabled, onSetBootApplyKernel)
                    ToggleSettingRow("Opt-In: VM Memory Optimizer at Boot", "Capability-gated & reversible via SafeChangeManager", settings.bootApplyMemoryOptimizer, settings.hapticsEnabled, onSetBootApplyMem)
                    ToggleSettingRow("Opt-In: I/O Read-Ahead Booster at Boot", "Capability-gated & reversible via SafeChangeManager", settings.bootApplyIoBoost, settings.hapticsEnabled, onSetBootApplyIo)
                    ToggleSettingRow("Opt-In: Thermal Step-Down Guard at Boot", "Only steps down CPU governor when above threshold (never disables thermal protection)", settings.bootApplyThermalGuard, settings.hapticsEnabled, onSetBootApplyThermal)
                    Column {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Boot Delay Timer", color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text("${settings.bootDelaySeconds}s", color = palette.accent, fontSize = 13.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                        }
                        Slider(
                            value = settings.bootDelaySeconds.toFloat(),
                            onValueChange = { onSetBootDelay(it.roundToInt()) },
                            valueRange = 5f..60f,
                            steps = 10,
                            colors = SliderDefaults.colors(thumbColor = palette.accent, activeTrackColor = palette.accent)
                        )
                    }
                    ToggleSettingRow("App Auto-Boot Watchdog", "Automatically pauses Auto-Start if interrupted boots are detected (also arm 6-Layer Guardian in Modules)", settings.bootloopWatchdogEnabled, settings.hapticsEnabled, onSetWatchdog)
                }
            }
        }
    }
}

@Composable
private fun AutoUpdatesSubScreen(
    settings: UserSettings,
    strings: PrimeStrings,
    updateStatus: UpdateStatus,
    onBack: () -> Unit,
    onSetAutoCheck: (Boolean) -> Unit,
    onSetAutoInstallRoot: (Boolean) -> Unit,
    onCheckUpdatesWithModal: () -> Unit,
    onInstallUpdateRoot: () -> Unit,
    onCancelUpdate: () -> Unit
) {
    val palette = LocalPrimePalette.current
    val context = LocalContext.current
    SubPageScaffold("Updates & Releases Center", "Verified GitHub updater (HTTPS, SHA-256 & signing continuity — no silent install)", settings.hapticsEnabled, onBack) {
        item {
            PrimeCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    ToggleSettingRow("Auto-Check Releases on Launch", "Silently queries GitHub Releases in the background every time you open Prime Loader", settings.autoCheckUpdateOnLaunch, settings.hapticsEnabled, onSetAutoCheck)
                    ToggleSettingRow("Enable Root Installer Option", "Permits explicit 1-tap Root installation after SHA-256, version & signing verification (never installs silently)", settings.autoUpdateWithRoot, settings.hapticsEnabled, onSetAutoInstallRoot)
                }
            }
        }
        item {
            PrimeCard(borderColor = if (updateStatus.hasUpdate) palette.success else palette.border) {
                Column(modifier = Modifier.padding(15.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.SystemUpdate, null, tint = palette.accent, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Installed: v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = if (updateStatus.checked || updateStatus.downloading || updateStatus.installing) updateStatus.message
                                else "Channel: ${BuildConfig.GITHUB_REPO}",
                                color = if (updateStatus.hasUpdate) palette.success else palette.textSecondary, fontSize = 12.sp
                            )
                        }
                    }
                    if (updateStatus.downloading || updateStatus.installing) {
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { updateStatus.downloadProgress / 100f },
                            color = palette.accent, trackColor = palette.surfaceElevated,
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .primeClickable(RoundedCornerShape(12.dp), enabled = !updateStatus.checking, hapticsEnabled = settings.hapticsEnabled, hapticType = PrimeHaptic.CONFIRM, onClick = onCheckUpdatesWithModal)
                                .background(palette.accent, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) { Text(if (updateStatus.checking) "Checking..." else strings.checkUpdates, color = palette.onAccent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold) }

                        if (updateStatus.downloading) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .primeClickable(RoundedCornerShape(12.dp), hapticsEnabled = settings.hapticsEnabled, onClick = onCancelUpdate)
                                    .background(palette.dangerSoft, RoundedCornerShape(12.dp))
                                    .border(1.dp, palette.danger, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) { Text("Cancel", color = palette.danger, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold) }
                        } else if (updateStatus.hasUpdate && updateStatus.apkDownloadUrl.isNotBlank() && settings.autoUpdateWithRoot) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .primeClickable(RoundedCornerShape(12.dp), hapticsEnabled = settings.hapticsEnabled, hapticType = PrimeHaptic.CONFIRM, onClick = onInstallUpdateRoot)
                                    .background(palette.success, RoundedCornerShape(12.dp)),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Rounded.Download, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(strings.installUpdateRoot, color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        } else {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .primeClickable(RoundedCornerShape(12.dp), hapticsEnabled = settings.hapticsEnabled) { openGitHubDirect(context, updateStatus.releaseUrl) }
                                    .background(palette.surfaceElevated, RoundedCornerShape(12.dp))
                                    .border(1.dp, palette.borderStrong, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) { Text("GitHub Releases", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsoleLoggingSubScreen(
    settings: UserSettings,
    logs: List<LogEntry>,
    onBack: () -> Unit,
    onSetLogSpeed: (SpeedPreset) -> Unit,
    onSetBuffer: (Int) -> Unit,
    onSetShowMs: (Boolean) -> Unit,
    onSetFontSize: (Int) -> Unit,
    onSetAutoClear: (Boolean) -> Unit,
    onClearLogs: () -> Unit,
    onExportLogsFile: () -> Unit
) {
    val palette = LocalPrimePalette.current
    val context = LocalContext.current
    SubPageScaffold("Console & Logging", "Output speed, buffer capacity & log export", settings.hapticsEnabled, onBack) {
        item {
            PrimeCard {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column {
                        Text("Log Render Speed", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(8.dp))
                        SegmentedRow(listOf(SpeedPreset.INSTANT to "Instant", SpeedPreset.FAST to "Fast", SpeedPreset.NORMAL to "Typewriter"), settings.logTypingSpeed, settings.hapticsEnabled, onSetLogSpeed)
                    }
                    Column {
                        Text("Max Log Buffer Capacity", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(8.dp))
                        SegmentedRow(listOf(100 to "100 lines", 250 to "250 lines", 500 to "500 lines"), settings.logBufferLimit, settings.hapticsEnabled, onSetBuffer)
                    }
                    Column {
                        Text("Console Font Size", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(8.dp))
                        SegmentedRow(listOf(10 to "10sp", 11 to "11sp", 12 to "12sp", 13 to "13sp"), settings.consoleFontSizeSp, settings.hapticsEnabled, onSetFontSize)
                    }
                    ToggleSettingRow("Show Millisecond Timestamps", "Displays HH:mm:ss.SSS precision on every runtime log line", settings.showLogMilliseconds, settings.hapticsEnabled, onSetShowMs)
                    ToggleSettingRow("Auto-Clear Console on Deploy", "Starts with a clean log buffer before each driver deployment", settings.autoClearLogsOnDeploy, settings.hapticsEnabled, onSetAutoClear)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                PrimeCard(modifier = Modifier.weight(1f), hapticsEnabled = settings.hapticsEnabled, onClick = {
                    val txt = logs.joinToString("\n") { "[${it.timestamp}] [${it.level.name}] ${it.message}" }
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("PrimeLogs", txt))
                    Toast.makeText(context, "Copied ${logs.size} log lines", Toast.LENGTH_SHORT).show()
                }) {
                    Box(modifier = Modifier.fillMaxWidth().padding(14.dp), contentAlignment = Alignment.Center) {
                        Text("Copy All Logs (${logs.size})", color = palette.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                PrimeCard(modifier = Modifier.weight(1f), hapticsEnabled = settings.hapticsEnabled, onClick = {
                    onClearLogs()
                    Toast.makeText(context, "Console cleared", Toast.LENGTH_SHORT).show()
                }) {
                    Box(modifier = Modifier.fillMaxWidth().padding(14.dp), contentAlignment = Alignment.Center) {
                        Text("Clear Console", color = palette.danger, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item {
            PrimeCard(borderColor = palette.accent.copy(alpha = 0.4f), hapticsEnabled = settings.hapticsEnabled, onClick = {
                onExportLogsFile()
                Toast.makeText(context, "Saving PrimeLoader_Runtime.log to Download...", Toast.LENGTH_SHORT).show()
            }) {
                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    Icon(Icons.Rounded.Save, null, tint = palette.accent, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Export Full .log File to /sdcard/Download/", color = palette.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun PrivacySecuritySubScreen(
    settings: UserSettings,
    hideAudit: HideSyncAuditReport,
    auditingHide: Boolean,
    onBack: () -> Unit,
    onSetFlagSecure: (Boolean) -> Unit,
    onSetCloakRecents: (Boolean) -> Unit,
    onSetLoadAndAutoExit: (Boolean) -> Unit,
    onSetAppLock: (Boolean) -> Unit,
    onSetStealthDisguise: (Boolean) -> Unit,
    onRunHideAudit: () -> Unit
) {
    val palette = LocalPrimePalette.current
    SubPageScaffold("Privacy, Stealth & Hardening", "FLAG_SECURE, recents cloak, auto-exit & read-only Hide Sync Auditor", settings.hapticsEnabled, onBack) {
        item {
            PrimeCard(borderColor = if (settings.hideRecentsAndScreenshots || settings.cloakRecentsEnabled) palette.warning else palette.border) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    ToggleSettingRow("Block Screenshots (FLAG_SECURE)", "Prevents screenshots and screen recording of Prime Loader windows", settings.hideRecentsAndScreenshots, settings.hapticsEnabled, onSetFlagSecure)
                    ToggleSettingRow("Cloak in Recents Overview", "Excludes Prime Loader from Android Recents switcher independently of FLAG_SECURE", settings.cloakRecentsEnabled, settings.hapticsEnabled, onSetCloakRecents)
                    ToggleSettingRow("Load & Auto-Exit Mode", "Terminates root shell & app process immediately after verified driver load & temp wipe", settings.loadAndAutoExit, settings.hapticsEnabled, onSetLoadAndAutoExit)
                    ToggleSettingRow("Biometric / PIN App Lock", "Require fingerprint or screen PIN when opening Prime Loader", settings.appLockEnabled, settings.hapticsEnabled, onSetAppLock)
                    ToggleSettingRow("Launcher Icon Disguise", "Swaps launcher icon, app label & task title to 'System Notes'", settings.stealthDisguiseEnabled, settings.hapticsEnabled, onSetStealthDisguise)
                }
            }
        }
        item {
            val scoreColor = when {
                !hideAudit.audited -> palette.accent
                hideAudit.score >= 80 -> palette.success
                hideAudit.score >= 55 -> palette.warning
                else -> palette.danger
            }
            PrimeCard(borderColor = scoreColor.copy(alpha = 0.45f)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("HIDE SYNC AUDITOR (READ-ONLY)", color = scoreColor, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.9.sp)
                            Text(
                                if (hideAudit.audited) "Stealth Readiness: ${hideAudit.score}/100 (${hideAudit.gradeLabel})" else "Capability-Driven Environment Audit",
                                color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(scoreColor.copy(alpha = 0.14f))
                                .border(1.dp, scoreColor.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (hideAudit.audited) "${hideAudit.score}%" else "READY",
                                color = scoreColor, fontSize = 11.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                    Text(hideAudit.summary, color = palette.textSecondary, fontSize = 11.5.sp, lineHeight = 16.sp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                            .primeClickable(RoundedCornerShape(11.dp), hapticsEnabled = settings.hapticsEnabled, hapticType = PrimeHaptic.CONFIRM, onClick = onRunHideAudit)
                            .background(palette.accent, RoundedCornerShape(11.dp)),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(if (auditingHide) "Scanning Read-Only Probes..." else "Run Hide Sync Audit", color = palette.onAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    if (hideAudit.items.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            hideAudit.items.forEach { item ->
                                val stColor = when (item.status) {
                                    HideProbeStatus.ACTIVE -> palette.success
                                    HideProbeStatus.PARTIAL -> palette.warning
                                    HideProbeStatus.NOT_DETECTED -> palette.textMuted
                                    HideProbeStatus.UNAVAILABLE -> palette.danger
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(palette.surfaceElevated)
                                        .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(item.component, color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                        Text(item.status.name, color = stColor, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace)
                                    }
                                    Text(item.detail, color = palette.textSecondary, fontSize = 11.sp, lineHeight = 15.sp)
                                    if (item.recommendation.isNotBlank()) {
                                        Text(item.recommendation, color = palette.accent, fontSize = 10.5.sp, lineHeight = 14.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MaintenanceSubScreen(
    settings: UserSettings,
    configBackupMsg: String,
    onBack: () -> Unit,
    onExportConfigJson: () -> Unit,
    onImportConfigJson: () -> Unit,
    onPanicReset: () -> Unit,
    onRemoveCustomPayload: () -> Unit,
    onResetAllSettings: () -> Unit
) {
    val palette = LocalPrimePalette.current
    val context = LocalContext.current
    SubPageScaffold("Backup, Maintenance & Reset", "JSON settings export/import, session cleanup & reset", settings.hapticsEnabled, onBack) {
        // JSON Config Backup & Restore Card
        item {
            PrimeCard(borderColor = palette.accent.copy(alpha = 0.45f)) {
                Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Settings JSON Backup & Restore", color = palette.textPrimary, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                    Text("Save or restore all 35+ visual, language & engine settings to ${ConfigBackupManager.DEFAULT_BACKUP_PATH}.", color = palette.textSecondary, fontSize = 11.5.sp, lineHeight = 16.sp)
                    if (configBackupMsg.isNotBlank()) {
                        Text(configBackupMsg, color = palette.accent, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .primeClickable(RoundedCornerShape(11.dp), hapticsEnabled = settings.hapticsEnabled, hapticType = PrimeHaptic.CONFIRM, onClick = onExportConfigJson)
                                .background(palette.accent, RoundedCornerShape(11.dp)),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.Backup, null, tint = palette.onAccent, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export JSON", color = palette.onAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .primeClickable(RoundedCornerShape(11.dp), hapticsEnabled = settings.hapticsEnabled, hapticType = PrimeHaptic.CONFIRM, onClick = onImportConfigJson)
                                .background(palette.surfaceElevated, RoundedCornerShape(11.dp))
                                .border(1.dp, palette.borderStrong, RoundedCornerShape(11.dp)),
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(Icons.Rounded.Restore, null, tint = palette.accent, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Restore JSON", color = palette.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        item {
            PrimeCard {
                Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Clear Session Seal & Temp Sandbox", color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("Removes /dev session seal & temp directories without affecting your loaded kernel.", color = palette.textSecondary, fontSize = 12.sp)
                    SlideToConfirmBar("SLIDE TO CLEAN SESSION", palette.warning, settings.hapticsEnabled, onConfirmed = {
                        onPanicReset(); Toast.makeText(context, "Session seal & temp cleaned", Toast.LENGTH_SHORT).show()
                    })
                }
            }
        }
        item {
            PrimeCard(hapticsEnabled = settings.hapticsEnabled, onClick = {
                onRemoveCustomPayload(); Toast.makeText(context, "Custom payload vault cleared", Toast.LENGTH_SHORT).show()
            }) {
                Row(modifier = Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Clear Custom Driver Vault", color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Deletes any manually imported .ko / .ko.sh file from private storage", color = palette.textMuted, fontSize = 11.sp)
                    }
                    Text("Clear", color = palette.warning, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        item {
            PrimeCard(borderColor = palette.danger.copy(alpha = 0.45f)) {
                Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Restore Default Settings", color = palette.danger, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Text("Resets theme to Day Mode, Auto-Update ON, and restores all engine defaults.", color = palette.textSecondary, fontSize = 12.sp)
                    SlideToConfirmBar("SLIDE TO RESET ALL SETTINGS", palette.danger, settings.hapticsEnabled, onConfirmed = {
                        onResetAllSettings(); Toast.makeText(context, "Settings restored to defaults", Toast.LENGTH_SHORT).show()
                    })
                }
            }
        }
    }
}

@Composable
private fun UserManualSubScreen(settings: UserSettings, onBack: () -> Unit) {
    val palette = LocalPrimePalette.current
    val isBn = settings.language == AppLanguage.BN
    val chapters = if (isBn) {
        listOf(
            "১. মিলিসেকেন্ড স্পিডে ড্রাইভার লোড" to "হোম স্ক্রিনে 'Smart Auto-Match' সিলেক্ট রাখলে আপনার ফোনের কার্নেল (5.10 / 5.15 / 6.1 / 6.6 / 6.12) ও ELF vermagic মিলিয়ে অটোমেটিক ড্রাইভার বেছে নেয়। DEPLOY DRIVER চাপলেই মিলিসেকেন্ড স্পিডে ইনজেক্ট ও ভেরিফাই হয়ে যায়।",
            "২. নতুন Device অডিট ট্যাব" to "নিচের Device ট্যাবে বুটলোডার লক/আনলক, Green/Orange/Red Verified Boot State, Permanent বনাম Temporary/Jailbreak রুট, Ramdisk কোন পার্টিশনে আছে ও কোন পার্টিশন ফ্ল্যাশ করলে রুট পাওয়া যাবে এবং সব স্টক পার্টিশনের SHA-256 ব্যাকআপ দেখা যাবে।",
            "৩. ৬-লেয়ার Bootloop Guardian ও ১২টি মডিউল" to "Modules ট্যাবে Prime Bootloop Guardian আর্ম করলে /data/adb/post-fs-data.d ও service.d-তে আর্লি ও লেট বুট গার্ড বসে যায়। নতুন মডিউলে বুটলোপ হলে LKG Diff দিয়ে আগে নতুন মডিউল কোয়ারেন্টাইন করে নিরাপদে ফোন চালু করে।",
            "৪. ১১+ রুট পাওয়ার টুলস" to "Tools ট্যাবে CPU গভর্নর, RAM ক্যাশ ড্রপ, OS-প্রোটেক্টেড Process Killer, Speed Benchmark, App Freezer, Safe Rollback, getprop, SELinux ও ইনস্ট্যান্ট Soft Reboot রয়েছে।",
            "৫. ইউনিফাইড আপডেট ও JSON ব্যাকআপ" to "Settings → Updates & Releases-এ Check Now চাপলে পপআপ রেজাল্ট দেখাবে এবং নতুন গিটহাব রিলিজ এলে SHA-256 যাচাই করে রুট দিয়ে সাইলেন্টলি আপডেট হয়ে অটো রিলঞ্চ হবে।"
        )
    } else {
        listOf(
            "1. Sub-Second Driver Injection (Smart Matcher v2)" to "Keep 'Smart Auto-Match Kernel Driver' active on Home to score kernel branch, ABI & ELF vermagic automatically. Tap DEPLOY DRIVER for instant MT-speed ELF insmod + verification.",
            "2. Deep Device Audit & Stock Partition Explorer" to "Open the Device tab to inspect Bootloader Lock, Green/Yellow/Orange/Red Verified Boot State, Permanent vs Temporary/Jailbreak Root, exact Ramdisk & Root Flash target partition, battery health, and read-only SHA-256 backups for all stock partitions.",
            "3. 6-Layer Prime Bootloop Guardian & 12 Engine Modules" to "Arm Bootloop Guardian inside Modules to deploy /data/adb/post-fs-data.d and service.d watchdogs with Smart LKG Diff Quarantine, Module Whitelisting, and optional Vol-Down panic safe-boot.",
            "4. 11+ Root Powerhouse Utilities" to "Use Tools for instant Kernel Checks, CPU/Thermal tuning, RAM Drop Caches, OS-Protected Process Killer, Latency Benchmark, App Freezer, Safe Change Rollback, getprop, SELinux & instant Direct-SU Soft Reboot.",
            "5. Unified Auto-Updater & JSON Settings Backup" to "Manage automatic SHA-256 verified silent Root updates in Settings → Updates & Releases (with popup status on Check Now), and export/restore all 35+ preferences as JSON in Maintenance."
        )
    }
    SubPageScaffold("User Manual", "Complete guide to Prime Loader v${BuildConfig.VERSION_NAME}", settings.hapticsEnabled, onBack) {
        items(chapters.size) { idx ->
            val (head, body) = chapters[idx]
            PrimeCard {
                Column(modifier = Modifier.padding(15.dp)) {
                    Text(head, color = palette.accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(body, color = palette.textSecondary, fontSize = 12.sp, lineHeight = 19.sp)
                }
            }
        }
    }
}

/**
 * Clean About Prime Loader screen — duplicate updater removed; links cleanly to Unified Updates Center!
 */
@Composable
private fun AboutAppSubScreen(
    settings: UserSettings,
    onBack: () -> Unit,
    onOpenUpdatesCenter: () -> Unit
) {
    val palette = LocalPrimePalette.current
    SubPageScaffold("About Prime Loader", "Version, engineering architecture & build metadata", settings.hapticsEnabled, onBack) {
        item {
            PrimeCard {
                Column(modifier = Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    PrimeWordmarkLockup(emblemSize = 92.dp, subtitle = "ANDROID ROOT & KERNEL SUITE")
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPillBadge("v${BuildConfig.VERSION_NAME}", palette.accent, palette.accentSoft)
                        StatusPillBadge("R8 Full Mode", palette.success, palette.successSoft)
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Flagship Android Kernel Driver Loader, 6-Layer Bootloop Guardian, Deep Device Auditor & Root Powerhouse Suite engineered by PRIME MÔNÎR.",
                        color = palette.textSecondary, fontSize = 12.sp, lineHeight = 18.sp
                    )
                }
            }
        }
        item {
            PrimeCard {
                Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AboutMetaLine("Version Name", "v${BuildConfig.VERSION_NAME}")
                    AboutMetaLine("Version Code", "${BuildConfig.VERSION_CODE}")
                    AboutMetaLine("Build Channel", BuildConfig.BUILD_CHANNEL)
                    AboutMetaLine("Repository", BuildConfig.GITHUB_REPO)
                    AboutMetaLine("UI Engine", "Jetpack Compose Material 3")
                    AboutMetaLine("Root Transport", "Direct Independent su -c + libsu")
                }
            }
        }
        item {
            PrimeCard(borderColor = palette.accent.copy(alpha = 0.45f), hapticsEnabled = settings.hapticsEnabled, onClick = onOpenUpdatesCenter) {
                Row(modifier = Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.SystemUpdate, null, tint = palette.accent, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Updates & Releases Center", color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("Check for updates, view release notes & configure silent Root auto-updates", color = palette.textMuted, fontSize = 11.sp)
                    }
                    Icon(Icons.Rounded.ChevronRight, null, tint = palette.accent, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun AboutMetaLine(k: String, v: String) {
    val palette = LocalPrimePalette.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(k, color = palette.textMuted, fontSize = 11.5.sp)
        Text(v, color = palette.textPrimary, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun DeveloperProfileSubScreen(settings: UserSettings, strings: PrimeStrings, onBack: () -> Unit) {
    val palette = LocalPrimePalette.current
    val context = LocalContext.current
    SubPageScaffold("Developer Profile", "Direct official channels & support", settings.hapticsEnabled, onBack) {
        item {
            PrimeCard(borderColor = palette.accent.copy(alpha = 0.45f)) {
                Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier.size(66.dp).clip(CircleShape).background(palette.accentSoft).border(2.dp, palette.accent, CircleShape),
                            contentAlignment = Alignment.Center
                        ) { PrimeLogoMark(size = 46.dp) }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("PRIME MÔNÎR", color = palette.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(Icons.Rounded.Verified, null, tint = palette.accent, modifier = Modifier.size(19.dp))
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            StatusPillBadge(strings.verifiedDev, palette.accent, palette.accentSoft)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Founder & Owner — Bangladesh Prime Company of Industry", color = palette.accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(strings.developerBio, color = palette.textSecondary, fontSize = 12.sp, lineHeight = 18.sp)
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Web Dev", "Ethical Hacking", "Root & Kernel").forEach { tag ->
                            Box(
                                modifier = Modifier.clip(CircleShape).background(palette.surfaceElevated)
                                    .border(1.dp, palette.border, CircleShape).padding(horizontal = 10.dp, vertical = 4.dp)
                            ) { Text(tag, color = palette.textPrimary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold) }
                        }
                    }
                }
            }
        }
        item { CategoryGroupLabel("OFFICIAL PORTALS & DIRECT CONNECT") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DirectLinkRow(Icons.Rounded.Send, Color(0xFF0284C7), strings.telegramSupport, "@Primemonir", "Open App", settings.hapticsEnabled) { openTelegramDirect(context, "Primemonir") }
                DirectLinkRow(Icons.Rounded.Chat, palette.success, strings.whatsappUser, "@primemonir2.0", "Open App", settings.hapticsEnabled) { openWhatsAppUsername(context, strings.whatsappCopiedHint) }
                DirectLinkRow(Icons.Rounded.Language, palette.accent, strings.officialWebsite, "prime-web.netlify.app", "Visit", settings.hapticsEnabled) { openExternalUrl(context, "https://prime-web.netlify.app/") }
                DirectLinkRow(Icons.Rounded.Language, Color(0xFF0D9488), "Portfolio Portal", "prime-monir.netlify.app", "Visit", settings.hapticsEnabled) { openExternalUrl(context, "https://prime-monir.netlify.app/") }
                DirectLinkRow(Icons.Rounded.Code, palette.textPrimary, strings.githubRepo, "primemonir/Prime-Loader", "Open Repo", settings.hapticsEnabled) { openGitHubDirect(context, "https://github.com/primemonir/Prime-Loader") }
                DirectLinkRow(Icons.Rounded.PlayCircle, Color(0xFFDC2626), "YouTube Tech Channel", "@pm-tech01", "Watch", settings.hapticsEnabled) { openExternalUrl(context, "https://www.youtube.com/@pm-tech01") }
            }
        }
    }
}

@Composable
private fun DirectLinkRow(icon: ImageVector, tint: Color, title: String, handle: String, actionLabel: String, hapticsEnabled: Boolean, onClick: () -> Unit) {
    val palette = LocalPrimePalette.current
    PrimeCard(hapticsEnabled = hapticsEnabled, onClick = onClick) {
        Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(tint.copy(alpha = 0.14f))
                    .border(1.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center
            ) { Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp)) }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(handle, color = palette.textMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            }
            Row(
                modifier = Modifier.clip(CircleShape).background(palette.surfaceElevated).border(1.dp, palette.border, CircleShape).padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(actionLabel, color = tint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Icon(Icons.Rounded.ChevronRight, null, tint = tint, modifier = Modifier.size(15.dp))
            }
        }
    }
}

@Composable
private fun CategoryGroupLabel(text: String) {
    Text(text, color = LocalPrimePalette.current.textMuted, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.1.sp, modifier = Modifier.padding(start = 4.dp, top = 4.dp))
}

@Composable
private fun SettingsHubRow(icon: ImageVector, iconTint: Color, title: String, subtitle: String, badge: String, hapticsEnabled: Boolean, onClick: () -> Unit) {
    val palette = LocalPrimePalette.current
    PrimeCard(hapticsEnabled = hapticsEnabled, onClick = onClick) {
        Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(iconTint.copy(alpha = 0.14f))
                    .border(1.dp, iconTint.copy(alpha = 0.3f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) { Icon(icon, null, tint = iconTint, modifier = Modifier.size(20.dp)) }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = palette.textMuted, fontSize = 11.sp, maxLines = 1)
            }
            Spacer(modifier = Modifier.width(6.dp))
            Box(modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(palette.surfaceElevated).padding(horizontal = 7.dp, vertical = 3.dp)) {
                Text(badge, color = iconTint, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace)
            }
            Spacer(modifier = Modifier.width(4.dp))
            Icon(Icons.Rounded.ChevronRight, null, tint = palette.textMuted, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun <T> SegmentedRow(options: List<Pair<T, String>>, selected: T, hapticsEnabled: Boolean, onSelect: (T) -> Unit) {
    val palette = LocalPrimePalette.current
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(palette.surfaceElevated)
            .border(1.dp, palette.border, RoundedCornerShape(12.dp)).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        options.forEach { (value, label) ->
            val isSel = value == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .primeClickable(RoundedCornerShape(9.dp), hapticsEnabled = hapticsEnabled) { if (!isSel) onSelect(value) }
                    .background(if (isSel) palette.accent else Color.Transparent, RoundedCornerShape(9.dp))
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) { Text(label, color = if (isSel) palette.onAccent else palette.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
        }
    }
}

@Composable
private fun ToggleSettingRow(title: String, subtitle: String, checked: Boolean, hapticsEnabled: Boolean, onToggle: (Boolean) -> Unit) {
    val palette = LocalPrimePalette.current
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = palette.textMuted, fontSize = 11.sp, lineHeight = 15.sp)
        }
        Spacer(modifier = Modifier.width(12.dp))
        PrimeSwitch(checked, onToggle, hapticsEnabled)
    }
}
