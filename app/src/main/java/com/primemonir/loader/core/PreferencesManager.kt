package com.primemonir.loader.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.primeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "prime_loader_v101_prefs",
    corruptionHandler = ReplaceFileCorruptionHandler(
        produceNewData = { emptyPreferences() }
    )
)

class PreferencesManager(private val context: Context) {

    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val ACCENT = stringPreferencesKey("accent_color")
        val CARD_STYLE = stringPreferencesKey("card_style")
        val FONT_SCALE = stringPreferencesKey("font_scale")
        val BORDER_STYLE = stringPreferencesKey("border_style")
        val NAV_STYLE = stringPreferencesKey("nav_bar_style")
        val NAV_AUTOHIDE = booleanPreferencesKey("nav_autohide")
        val TELEMETRY_STRIP = booleanPreferencesKey("telemetry_strip")
        val COMPACT = booleanPreferencesKey("compact_density")
        val LANGUAGE = stringPreferencesKey("language")
        val ANIM_SPEED = stringPreferencesKey("anim_speed")
        val LOG_SPEED = stringPreferencesKey("log_speed")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")

        val EXEC_MODE = stringPreferencesKey("exec_engine_mode")
        val AUTO_VERIFY = booleanPreferencesKey("auto_verify_post_load")
        val CORE_SHREDDER = booleanPreferencesKey("core_temp_shredder")
        val SESSION_GUARD = booleanPreferencesKey("session_guard")
        val AUTO_MATCH_PROF = booleanPreferencesKey("auto_select_matching_profile")
        val THERMAL_GUARD = booleanPreferencesKey("thermal_guard")
        val THERMAL_THRESH = intPreferencesKey("thermal_threshold_c")
        val MEM_OPT = booleanPreferencesKey("memory_optimizer")
        val IO_BOOST = booleanPreferencesKey("io_boost")
        val AGG_DOZE = booleanPreferencesKey("aggressive_doze")
        val NET_TUNER = booleanPreferencesKey("network_tuner")
        val PANIC_WATCH = booleanPreferencesKey("panic_watcher")
        val AVC_MON = booleanPreferencesKey("avc_monitor")

        val AUTO_BOOT = booleanPreferencesKey("auto_start_boot")
        val BOOT_OPT_KERNEL = booleanPreferencesKey("boot_opt_kernel")
        val BOOT_OPT_MEM = booleanPreferencesKey("boot_opt_mem")
        val BOOT_OPT_IO = booleanPreferencesKey("boot_opt_io")
        val BOOT_OPT_THERMAL = booleanPreferencesKey("boot_opt_thermal")
        val BOOT_DELAY = intPreferencesKey("boot_delay_sec")
        val WATCHDOG = booleanPreferencesKey("bootloop_watchdog")

        val AUTO_CHECK_UPD = booleanPreferencesKey("auto_check_update")
        val AUTO_UPDATE_ROOT = booleanPreferencesKey("auto_update_root")

        val LOG_BUFFER = intPreferencesKey("log_buffer_limit")
        val LOG_MS = booleanPreferencesKey("show_log_ms")
        val CONSOLE_FONT_SP = intPreferencesKey("console_font_sp")
        val LOG_AUTOCLEAR = booleanPreferencesKey("auto_clear_logs_deploy")

        val FLAG_SECURE = booleanPreferencesKey("hide_recents_secure")
        val CLOAK_RECENTS = booleanPreferencesKey("cloak_recents_enabled")
        val LOAD_AUTO_EXIT = booleanPreferencesKey("load_and_auto_exit")
        val APP_LOCK = booleanPreferencesKey("app_lock_enabled")
        val STEALTH_DISGUISE = booleanPreferencesKey("stealth_disguise")

        val LAST_BOOT_ID = stringPreferencesKey("last_active_boot_id")
        val LAST_ACTIVE_TS = longPreferencesKey("last_active_ts")
        val LAST_PROFILE_ID = stringPreferencesKey("last_profile_id")
        val LAST_PROFILE_NAME = stringPreferencesKey("last_profile_name")
        val VERIFIED_PROFILE_KEY = stringPreferencesKey("verified_profile_key")
        val VERIFIED_PROFILE_KEYS_CACHE = stringPreferencesKey("verified_profile_keys_cache")
        val ALLOW_UNVERIFIED_MOD_REVIEW = booleanPreferencesKey("allow_unverified_mod_review")
        val CUSTOM_PAYLOAD_PATH = stringPreferencesKey("custom_payload_path")
        val CUSTOM_PAYLOAD_NAME = stringPreferencesKey("custom_payload_name")

        val BOOT_PENDING = booleanPreferencesKey("boot_pending_attempt")
        val BOOT_ATTEMPT_TS = longPreferencesKey("boot_attempt_ts")
        val BOOT_ATTEMPT_BID = stringPreferencesKey("boot_attempt_bid")
        val BOOT_FAILURES = intPreferencesKey("consecutive_boot_failures")
        val WATCHDOG_TRIPPED = booleanPreferencesKey("watchdog_tripped")
        val PENDING_LOAD_ACTIVE = booleanPreferencesKey("pending_load_active")
        val PENDING_LOAD_PROFILE = stringPreferencesKey("pending_load_profile_id")
        val PENDING_LOAD_BOOT_ID = stringPreferencesKey("pending_load_boot_id")
        val PENDING_LOAD_SHA = stringPreferencesKey("pending_load_payload_sha")
        val PENDING_LOAD_TS = longPreferencesKey("pending_load_ts")
        val QUARANTINED_PROFILE = stringPreferencesKey("quarantined_profile_id")
        val QUARANTINED_SHA = stringPreferencesKey("quarantined_payload_sha")
        val QUARANTINED_REASON = stringPreferencesKey("quarantined_reason")
    }

    val settingsFlow: Flow<UserSettings> = context.primeDataStore.data.map { p ->
        UserSettings(
            themeMode = runCatching { AppThemeMode.valueOf(p[Keys.THEME] ?: "DAY") }.getOrDefault(AppThemeMode.DAY),
            accent = runCatching { AppAccent.valueOf(p[Keys.ACCENT] ?: "ELECTRIC_BLUE") }.getOrDefault(AppAccent.ELECTRIC_BLUE),
            cardStyle = runCatching { CardStylePreset.valueOf(p[Keys.CARD_STYLE] ?: "BALANCED") }.getOrDefault(CardStylePreset.BALANCED),
            fontScale = runCatching { FontScalePreset.valueOf(p[Keys.FONT_SCALE] ?: "STANDARD") }.getOrDefault(FontScalePreset.STANDARD),
            borderStyle = runCatching { BorderStylePreset.valueOf(p[Keys.BORDER_STYLE] ?: "STANDARD") }.getOrDefault(BorderStylePreset.STANDARD),
            navBarStyle = runCatching { NavBarStyle.valueOf(p[Keys.NAV_STYLE] ?: "FLOATING_PILL") }.getOrDefault(NavBarStyle.FLOATING_PILL),
            navAutoHideOnScroll = p[Keys.NAV_AUTOHIDE] ?: true,
            telemetryStripEnabled = p[Keys.TELEMETRY_STRIP] ?: true,
            compactDensity = p[Keys.COMPACT] ?: false,
            language = runCatching { AppLanguage.valueOf(p[Keys.LANGUAGE] ?: "EN") }.getOrDefault(AppLanguage.EN),
            animationSpeed = runCatching { SpeedPreset.valueOf(p[Keys.ANIM_SPEED] ?: "FAST") }.getOrDefault(SpeedPreset.FAST),
            logTypingSpeed = runCatching { SpeedPreset.valueOf(p[Keys.LOG_SPEED] ?: "INSTANT") }.getOrDefault(SpeedPreset.INSTANT),
            hapticsEnabled = p[Keys.HAPTICS] ?: true,

            executionEngineMode = runCatching { ExecutionEngineMode.valueOf(p[Keys.EXEC_MODE] ?: "AUTO_ELF_FIRST") }.getOrDefault(ExecutionEngineMode.AUTO_ELF_FIRST),
            autoVerifyPostLoad = p[Keys.AUTO_VERIFY] ?: true,
            coreTempShredderEnabled = p[Keys.CORE_SHREDDER] ?: true,
            sessionGuardEnabled = p[Keys.SESSION_GUARD] ?: true,
            autoSelectMatchingProfile = p[Keys.AUTO_MATCH_PROF] ?: true,
            thermalGuardEnabled = p[Keys.THERMAL_GUARD] ?: false,
            thermalThresholdC = (p[Keys.THERMAL_THRESH] ?: 44).coerceIn(36, 58),
            memoryOptimizerEnabled = p[Keys.MEM_OPT] ?: false,
            ioBoostEnabled = p[Keys.IO_BOOST] ?: false,
            aggressiveDozeEnabled = p[Keys.AGG_DOZE] ?: false,
            networkTunerEnabled = p[Keys.NET_TUNER] ?: false,
            panicWatcherEnabled = p[Keys.PANIC_WATCH] ?: true,
            avcMonitorEnabled = p[Keys.AVC_MON] ?: false,

            autoStartWithBoot = p[Keys.AUTO_BOOT] ?: false,
            bootApplyKernelDriver = p[Keys.BOOT_OPT_KERNEL] ?: false,
            bootApplyMemoryOptimizer = p[Keys.BOOT_OPT_MEM] ?: false,
            bootApplyIoBoost = p[Keys.BOOT_OPT_IO] ?: false,
            bootApplyThermalGuard = p[Keys.BOOT_OPT_THERMAL] ?: false,
            bootDelaySeconds = (p[Keys.BOOT_DELAY] ?: 15).coerceIn(5, 60),
            bootloopWatchdogEnabled = p[Keys.WATCHDOG] ?: true,
            autoCheckUpdateOnLaunch = p[Keys.AUTO_CHECK_UPD] ?: true,
            autoUpdateWithRoot = p[Keys.AUTO_UPDATE_ROOT] ?: false,

            logBufferLimit = (p[Keys.LOG_BUFFER] ?: 250).coerceIn(100, 500),
            showLogMilliseconds = p[Keys.LOG_MS] ?: true,
            consoleFontSizeSp = (p[Keys.CONSOLE_FONT_SP] ?: 11).coerceIn(10, 13),
            autoClearLogsOnDeploy = p[Keys.LOG_AUTOCLEAR] ?: false,

            hideRecentsAndScreenshots = p[Keys.FLAG_SECURE] ?: false,
            cloakRecentsEnabled = p[Keys.CLOAK_RECENTS] ?: (p[Keys.FLAG_SECURE] ?: false),
            loadAndAutoExit = p[Keys.LOAD_AUTO_EXIT] ?: false,
            appLockEnabled = p[Keys.APP_LOCK] ?: false,
            stealthDisguiseEnabled = p[Keys.STEALTH_DISGUISE] ?: false,

            lastActiveBootId = p[Keys.LAST_BOOT_ID] ?: "",
            lastActiveTimestamp = p[Keys.LAST_ACTIVE_TS] ?: 0L,
            lastActiveProfileId = p[Keys.LAST_PROFILE_ID] ?: "auto_adaptive",
            lastActiveProfileName = p[Keys.LAST_PROFILE_NAME] ?: "",
            verifiedProfileKey = p[Keys.VERIFIED_PROFILE_KEY] ?: "",
            verifiedProfileKeysCache = p[Keys.VERIFIED_PROFILE_KEYS_CACHE] ?: "",
            allowUnverifiedModuleReviewOnly = p[Keys.ALLOW_UNVERIFIED_MOD_REVIEW] ?: false,
            customPayloadPath = p[Keys.CUSTOM_PAYLOAD_PATH] ?: "",
            customPayloadName = p[Keys.CUSTOM_PAYLOAD_NAME] ?: "",
            bootPendingAttempt = p[Keys.BOOT_PENDING] ?: false,
            bootAttemptStartedAtMs = p[Keys.BOOT_ATTEMPT_TS] ?: 0L,
            bootAttemptBootId = p[Keys.BOOT_ATTEMPT_BID] ?: "",
            consecutiveBootFailures = p[Keys.BOOT_FAILURES] ?: 0,
            watchdogTripped = p[Keys.WATCHDOG_TRIPPED] ?: false,
            pendingLoadActive = p[Keys.PENDING_LOAD_ACTIVE] ?: false,
            pendingLoadProfileId = p[Keys.PENDING_LOAD_PROFILE] ?: "",
            pendingLoadBootId = p[Keys.PENDING_LOAD_BOOT_ID] ?: "",
            pendingLoadPayloadSha = p[Keys.PENDING_LOAD_SHA] ?: "",
            pendingLoadTimestamp = p[Keys.PENDING_LOAD_TS] ?: 0L,
            quarantinedProfileId = p[Keys.QUARANTINED_PROFILE] ?: "",
            quarantinedPayloadSha = p[Keys.QUARANTINED_SHA] ?: "",
            quarantinedReason = p[Keys.QUARANTINED_REASON] ?: ""
        )
    }

    suspend fun current(): UserSettings = settingsFlow.first()

    suspend fun setTheme(mode: AppThemeMode) = edit { it[Keys.THEME] = mode.name }
    suspend fun setAccent(accent: AppAccent) = edit { it[Keys.ACCENT] = accent.name }
    suspend fun setCardStyle(style: CardStylePreset) = edit { it[Keys.CARD_STYLE] = style.name }
    suspend fun setFontScale(scale: FontScalePreset) = edit { it[Keys.FONT_SCALE] = scale.name }
    suspend fun setBorderStyle(style: BorderStylePreset) = edit { it[Keys.BORDER_STYLE] = style.name }
    suspend fun setNavBarStyle(style: NavBarStyle) = edit { it[Keys.NAV_STYLE] = style.name }
    suspend fun setNavAutoHide(enabled: Boolean) = edit { it[Keys.NAV_AUTOHIDE] = enabled }
    suspend fun setTelemetryStrip(enabled: Boolean) = edit { it[Keys.TELEMETRY_STRIP] = enabled }
    suspend fun setCompactDensity(enabled: Boolean) = edit { it[Keys.COMPACT] = enabled }
    suspend fun setLanguage(lang: AppLanguage) = edit { it[Keys.LANGUAGE] = lang.name }
    suspend fun setAnimationSpeed(speed: SpeedPreset) = edit { it[Keys.ANIM_SPEED] = speed.name }
    suspend fun setLogTypingSpeed(speed: SpeedPreset) = edit { it[Keys.LOG_SPEED] = speed.name }
    suspend fun setHaptics(enabled: Boolean) = edit { it[Keys.HAPTICS] = enabled }

    suspend fun setExecutionMode(mode: ExecutionEngineMode) = edit { it[Keys.EXEC_MODE] = mode.name }
    suspend fun setAutoVerifyPostLoad(enabled: Boolean) = edit { it[Keys.AUTO_VERIFY] = enabled }
    suspend fun setCoreTempShredder(enabled: Boolean) = edit { it[Keys.CORE_SHREDDER] = enabled }
    suspend fun setSessionGuard(enabled: Boolean) = edit { it[Keys.SESSION_GUARD] = enabled }
    suspend fun setAutoSelectMatchingProfile(enabled: Boolean) = edit { it[Keys.AUTO_MATCH_PROF] = enabled }
    suspend fun setThermalGuard(enabled: Boolean) = edit { it[Keys.THERMAL_GUARD] = enabled }
    suspend fun setThermalThreshold(tempC: Int) = edit { it[Keys.THERMAL_THRESH] = tempC.coerceIn(36, 58) }
    suspend fun setMemoryOptimizer(enabled: Boolean) = edit { it[Keys.MEM_OPT] = enabled }
    suspend fun setIoBoost(enabled: Boolean) = edit { it[Keys.IO_BOOST] = enabled }
    suspend fun setAggressiveDoze(enabled: Boolean) = edit { it[Keys.AGG_DOZE] = enabled }
    suspend fun setNetworkTuner(enabled: Boolean) = edit { it[Keys.NET_TUNER] = enabled }
    suspend fun setPanicWatcher(enabled: Boolean) = edit { it[Keys.PANIC_WATCH] = enabled }
    suspend fun setAvcMonitor(enabled: Boolean) = edit { it[Keys.AVC_MON] = enabled }

    suspend fun setAutoStartBoot(enabled: Boolean) = edit {
        it[Keys.AUTO_BOOT] = enabled
        if (enabled) { it[Keys.WATCHDOG_TRIPPED] = false; it[Keys.BOOT_FAILURES] = 0 }
    }
    suspend fun setBootApplyKernelDriver(enabled: Boolean) = edit { it[Keys.BOOT_OPT_KERNEL] = enabled }
    suspend fun setBootApplyMemoryOptimizer(enabled: Boolean) = edit { it[Keys.BOOT_OPT_MEM] = enabled }
    suspend fun setBootApplyIoBoost(enabled: Boolean) = edit { it[Keys.BOOT_OPT_IO] = enabled }
    suspend fun setBootApplyThermalGuard(enabled: Boolean) = edit { it[Keys.BOOT_OPT_THERMAL] = enabled }
    suspend fun setBootDelay(seconds: Int) = edit { it[Keys.BOOT_DELAY] = seconds.coerceIn(5, 60) }
    suspend fun setBootloopWatchdog(enabled: Boolean) = edit { it[Keys.WATCHDOG] = enabled }

    suspend fun setAutoCheckUpdate(enabled: Boolean) = edit { it[Keys.AUTO_CHECK_UPD] = enabled }
    suspend fun setAutoUpdateWithRoot(enabled: Boolean) = edit { it[Keys.AUTO_UPDATE_ROOT] = enabled }

    suspend fun setLogBufferLimit(limit: Int) = edit { it[Keys.LOG_BUFFER] = limit.coerceIn(100, 500) }
    suspend fun setShowLogMilliseconds(enabled: Boolean) = edit { it[Keys.LOG_MS] = enabled }
    suspend fun setConsoleFontSizeSp(sp: Int) = edit { it[Keys.CONSOLE_FONT_SP] = sp.coerceIn(10, 13) }
    suspend fun setAllowUnverifiedModuleReviewOnly(enabled: Boolean) = edit { it[Keys.ALLOW_UNVERIFIED_MOD_REVIEW] = enabled }
    suspend fun setAutoClearLogsOnDeploy(enabled: Boolean) = edit { it[Keys.LOG_AUTOCLEAR] = enabled }

    suspend fun setHideRecentsSecure(enabled: Boolean) = edit { it[Keys.FLAG_SECURE] = enabled }
    suspend fun setCloakRecents(enabled: Boolean) = edit { it[Keys.CLOAK_RECENTS] = enabled }
    suspend fun setLoadAndAutoExit(enabled: Boolean) = edit { it[Keys.LOAD_AUTO_EXIT] = enabled }
    suspend fun setAppLock(enabled: Boolean) = edit { it[Keys.APP_LOCK] = enabled }
    suspend fun setStealthDisguise(enabled: Boolean) = edit { it[Keys.STEALTH_DISGUISE] = enabled }

    suspend fun setSelectedProfile(profileId: String) = edit { it[Keys.LAST_PROFILE_ID] = profileId }

    suspend fun saveCustomPayload(path: String, displayName: String) = edit {
        it[Keys.CUSTOM_PAYLOAD_PATH] = path
        it[Keys.CUSTOM_PAYLOAD_NAME] = displayName
        it[Keys.LAST_PROFILE_ID] = "custom_payload"
    }

    suspend fun clearCustomPayload() = edit {
        it[Keys.CUSTOM_PAYLOAD_PATH] = ""
        it[Keys.CUSTOM_PAYLOAD_NAME] = ""
        val existingCache = it[Keys.VERIFIED_PROFILE_KEYS_CACHE] ?: ""
        it[Keys.VERIFIED_PROFILE_KEYS_CACHE] = VerifiedProfileCache.remove(existingCache, "custom_payload")
        if (it[Keys.LAST_PROFILE_ID] == "custom_payload") it[Keys.LAST_PROFILE_ID] = "auto_adaptive"
    }

    suspend fun recordActiveSession(bootId: String, profileId: String, profileName: String, verifiedKey: String = "") = edit {
        it[Keys.LAST_BOOT_ID] = bootId
        it[Keys.LAST_ACTIVE_TS] = System.currentTimeMillis()
        it[Keys.LAST_PROFILE_ID] = profileId
        it[Keys.LAST_PROFILE_NAME] = profileName
        if (verifiedKey.isNotBlank()) {
            it[Keys.VERIFIED_PROFILE_KEY] = verifiedKey
            val existingCache = it[Keys.VERIFIED_PROFILE_KEYS_CACHE] ?: ""
            it[Keys.VERIFIED_PROFILE_KEYS_CACHE] = VerifiedProfileCache.put(existingCache, profileId, verifiedKey)
        }
    }

    suspend fun clearSessionState() = edit {
        it[Keys.LAST_BOOT_ID] = ""
        it[Keys.LAST_ACTIVE_TS] = 0L
        it[Keys.LAST_PROFILE_NAME] = ""
        it[Keys.BOOT_PENDING] = false
        it[Keys.BOOT_FAILURES] = 0
        it[Keys.WATCHDOG_TRIPPED] = false
    }

    suspend fun applyImportedSettings(s: UserSettings) = edit {
        it[Keys.THEME] = s.themeMode.name
        it[Keys.ACCENT] = s.accent.name
        it[Keys.CARD_STYLE] = s.cardStyle.name
        it[Keys.FONT_SCALE] = s.fontScale.name
        it[Keys.BORDER_STYLE] = s.borderStyle.name
        it[Keys.NAV_STYLE] = s.navBarStyle.name
        it[Keys.NAV_AUTOHIDE] = s.navAutoHideOnScroll
        it[Keys.TELEMETRY_STRIP] = s.telemetryStripEnabled
        it[Keys.COMPACT] = s.compactDensity
        it[Keys.LANGUAGE] = s.language.name
        it[Keys.ANIM_SPEED] = s.animationSpeed.name
        it[Keys.LOG_SPEED] = s.logTypingSpeed.name
        it[Keys.HAPTICS] = s.hapticsEnabled
        it[Keys.EXEC_MODE] = s.executionEngineMode.name
        it[Keys.AUTO_VERIFY] = s.autoVerifyPostLoad
        it[Keys.CORE_SHREDDER] = s.coreTempShredderEnabled
        it[Keys.SESSION_GUARD] = s.sessionGuardEnabled
        it[Keys.AUTO_MATCH_PROF] = s.autoSelectMatchingProfile
        it[Keys.THERMAL_GUARD] = s.thermalGuardEnabled
        it[Keys.THERMAL_THRESH] = s.thermalThresholdC
        it[Keys.MEM_OPT] = s.memoryOptimizerEnabled
        it[Keys.IO_BOOST] = s.ioBoostEnabled
        it[Keys.AGG_DOZE] = s.aggressiveDozeEnabled
        it[Keys.NET_TUNER] = s.networkTunerEnabled
        it[Keys.PANIC_WATCH] = s.panicWatcherEnabled
        it[Keys.AVC_MON] = s.avcMonitorEnabled
        it[Keys.AUTO_BOOT] = s.autoStartWithBoot
        it[Keys.BOOT_OPT_KERNEL] = s.bootApplyKernelDriver
        it[Keys.BOOT_OPT_MEM] = s.bootApplyMemoryOptimizer
        it[Keys.BOOT_OPT_IO] = s.bootApplyIoBoost
        it[Keys.BOOT_OPT_THERMAL] = s.bootApplyThermalGuard
        it[Keys.BOOT_DELAY] = s.bootDelaySeconds
        it[Keys.WATCHDOG] = s.bootloopWatchdogEnabled
        it[Keys.AUTO_CHECK_UPD] = s.autoCheckUpdateOnLaunch
        it[Keys.AUTO_UPDATE_ROOT] = s.autoUpdateWithRoot
        it[Keys.LOG_BUFFER] = s.logBufferLimit
        it[Keys.LOG_MS] = s.showLogMilliseconds
        it[Keys.CONSOLE_FONT_SP] = s.consoleFontSizeSp
        it[Keys.LOG_AUTOCLEAR] = s.autoClearLogsOnDeploy
        it[Keys.FLAG_SECURE] = s.hideRecentsAndScreenshots
        it[Keys.CLOAK_RECENTS] = s.cloakRecentsEnabled
        it[Keys.LOAD_AUTO_EXIT] = s.loadAndAutoExit
    }

    suspend fun resetAllPreferences() = edit { it.clear() }

    suspend fun markBootAttemptStarted(currentBootId: String = "", nowMs: Long = System.currentTimeMillis()) = edit {
        val prevPending = it[Keys.BOOT_PENDING] ?: false
        val prevBid = it[Keys.BOOT_ATTEMPT_BID] ?: ""
        val currentFailures = it[Keys.BOOT_FAILURES] ?: 0
        val differentBootInterrupted = prevPending && (prevBid.isBlank() || currentBootId.isBlank() || prevBid != currentBootId)
        it[Keys.BOOT_FAILURES] = if (differentBootInterrupted) currentFailures + 1 else currentFailures
        it[Keys.BOOT_PENDING] = true
        it[Keys.BOOT_ATTEMPT_TS] = nowMs
        if (currentBootId.isNotBlank()) it[Keys.BOOT_ATTEMPT_BID] = currentBootId
    }

    suspend fun markBootAttemptFinished() = edit {
        it[Keys.BOOT_PENDING] = false
        it[Keys.BOOT_ATTEMPT_TS] = 0L
        it[Keys.BOOT_FAILURES] = 0
    }

    suspend fun tripBootloopWatchdog() = edit {
        it[Keys.AUTO_BOOT] = false
        it[Keys.BOOT_PENDING] = false
        it[Keys.WATCHDOG_TRIPPED] = true
    }


    suspend fun markPendingKernelLoad(profileId: String, bootId: String, payloadSha: String, nowMs: Long = System.currentTimeMillis()) = edit {
        it[Keys.PENDING_LOAD_ACTIVE] = true
        it[Keys.PENDING_LOAD_PROFILE] = profileId
        it[Keys.PENDING_LOAD_BOOT_ID] = bootId
        it[Keys.PENDING_LOAD_SHA] = payloadSha.lowercase()
        it[Keys.PENDING_LOAD_TS] = nowMs
    }

    suspend fun clearPendingKernelLoad() = edit {
        it[Keys.PENDING_LOAD_ACTIVE] = false
        it[Keys.PENDING_LOAD_PROFILE] = ""
        it[Keys.PENDING_LOAD_BOOT_ID] = ""
        it[Keys.PENDING_LOAD_SHA] = ""
        it[Keys.PENDING_LOAD_TS] = 0L
    }

    suspend fun quarantineSuspectedPanic(profileId: String, payloadSha: String, reason: String) = edit {
        it[Keys.PENDING_LOAD_ACTIVE] = false
        it[Keys.PENDING_LOAD_PROFILE] = ""
        it[Keys.PENDING_LOAD_BOOT_ID] = ""
        it[Keys.PENDING_LOAD_SHA] = ""
        it[Keys.PENDING_LOAD_TS] = 0L
        it[Keys.QUARANTINED_PROFILE] = profileId
        it[Keys.QUARANTINED_SHA] = payloadSha.lowercase()
        it[Keys.QUARANTINED_REASON] = reason
        it[Keys.BOOT_OPT_KERNEL] = false
    }

    suspend fun clearPanicQuarantine() = edit {
        it[Keys.QUARANTINED_PROFILE] = ""
        it[Keys.QUARANTINED_SHA] = ""
        it[Keys.QUARANTINED_REASON] = ""
    }

    private suspend fun edit(block: (MutablePreferences) -> Unit) {
        context.primeDataStore.edit { block(it) }
    }
}
