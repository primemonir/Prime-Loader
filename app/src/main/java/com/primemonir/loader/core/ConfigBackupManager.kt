package com.primemonir.loader.core

import android.content.Context
import com.primemonir.loader.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

object ConfigBackupManager {

    const val CURRENT_SCHEMA_VERSION = 2
    const val DEFAULT_BACKUP_PATH = "/sdcard/Download/prime_loader_config.json"

    fun serializeSettings(settings: UserSettings, appVersion: String = BuildConfig.VERSION_NAME): String =
        JSONObject().apply {
            put("schema", CURRENT_SCHEMA_VERSION)
            put("appVersion", appVersion)
            put("exportedAt", System.currentTimeMillis())
            put("themeMode", settings.themeMode.name)
            put("accent", settings.accent.name)
            put("cardStyle", settings.cardStyle.name)
            put("fontScale", settings.fontScale.name)
            put("borderStyle", settings.borderStyle.name)
            put("navBarStyle", settings.navBarStyle.name)
            put("navAutoHideOnScroll", settings.navAutoHideOnScroll)
            put("telemetryStripEnabled", settings.telemetryStripEnabled)
            put("compactDensity", settings.compactDensity)
            put("language", settings.language.name)
            put("animationSpeed", settings.animationSpeed.name)
            put("logTypingSpeed", settings.logTypingSpeed.name)
            put("hapticsEnabled", settings.hapticsEnabled)
            put("executionEngineMode", settings.executionEngineMode.name)
            put("autoVerifyPostLoad", settings.autoVerifyPostLoad)
            put("coreTempShredderEnabled", settings.coreTempShredderEnabled)
            put("sessionGuardEnabled", settings.sessionGuardEnabled)
            put("autoSelectMatchingProfile", settings.autoSelectMatchingProfile)
            put("thermalGuardEnabled", settings.thermalGuardEnabled)
            put("thermalThresholdC", settings.thermalThresholdC)
            put("memoryOptimizerEnabled", settings.memoryOptimizerEnabled)
            put("ioBoostEnabled", settings.ioBoostEnabled)
            put("aggressiveDozeEnabled", settings.aggressiveDozeEnabled)
            put("networkTunerEnabled", settings.networkTunerEnabled)
            put("panicWatcherEnabled", settings.panicWatcherEnabled)
            put("avcMonitorEnabled", settings.avcMonitorEnabled)
            put("autoStartWithBoot", settings.autoStartWithBoot)
            put("bootApplyKernelDriver", settings.bootApplyKernelDriver)
            put("bootApplyMemoryOptimizer", settings.bootApplyMemoryOptimizer)
            put("bootApplyIoBoost", settings.bootApplyIoBoost)
            put("bootApplyThermalGuard", settings.bootApplyThermalGuard)
            put("bootDelaySeconds", settings.bootDelaySeconds)
            put("bootloopWatchdogEnabled", settings.bootloopWatchdogEnabled)
            put("autoCheckUpdateOnLaunch", settings.autoCheckUpdateOnLaunch)
            put("autoUpdateWithRoot", settings.autoUpdateWithRoot)
            put("logBufferLimit", settings.logBufferLimit)
            put("showLogMilliseconds", settings.showLogMilliseconds)
            put("consoleFontSizeSp", settings.consoleFontSizeSp)
            put("autoClearLogsOnDeploy", settings.autoClearLogsOnDeploy)
            put("hideRecentsAndScreenshots", settings.hideRecentsAndScreenshots)
            put("cloakRecentsEnabled", settings.cloakRecentsEnabled)
            put("loadAndAutoExit", settings.loadAndAutoExit)
        }.toString(2)

    fun deserializeAndMigrate(rawJson: String, base: UserSettings): Pair<UserSettings?, String> = runCatching {
        val j = JSONObject(rawJson)
        val schema = j.optInt("schema", 1)
        if (schema < 1 || schema > CURRENT_SCHEMA_VERSION) {
            return null to "Unsupported config schema version ($schema)."
        }

        val rawAccent = j.optString("accent", base.accent.name).let {
            if (it.equals("PLATINUM", ignoreCase = true)) AppAccent.SLATE.name else it
        }

        val restored = base.copy(
            themeMode = enumOr(j.optString("themeMode"), base.themeMode),
            accent = enumOr(rawAccent, base.accent),
            cardStyle = enumOr(j.optString("cardStyle"), base.cardStyle),
            fontScale = enumOr(j.optString("fontScale"), base.fontScale),
            borderStyle = enumOr(j.optString("borderStyle"), base.borderStyle),
            navBarStyle = enumOr(j.optString("navBarStyle"), base.navBarStyle),
            navAutoHideOnScroll = j.optBoolean("navAutoHideOnScroll", base.navAutoHideOnScroll),
            telemetryStripEnabled = j.optBoolean("telemetryStripEnabled", base.telemetryStripEnabled),
            compactDensity = j.optBoolean("compactDensity", base.compactDensity),
            language = enumOr(j.optString("language"), base.language),
            animationSpeed = enumOr(j.optString("animationSpeed"), base.animationSpeed),
            logTypingSpeed = enumOr(j.optString("logTypingSpeed"), base.logTypingSpeed),
            hapticsEnabled = j.optBoolean("hapticsEnabled", base.hapticsEnabled),
            executionEngineMode = enumOr(j.optString("executionEngineMode"), base.executionEngineMode),
            autoVerifyPostLoad = j.optBoolean("autoVerifyPostLoad", base.autoVerifyPostLoad),
            coreTempShredderEnabled = j.optBoolean("coreTempShredderEnabled", base.coreTempShredderEnabled),
            sessionGuardEnabled = j.optBoolean("sessionGuardEnabled", base.sessionGuardEnabled),
            autoSelectMatchingProfile = j.optBoolean("autoSelectMatchingProfile", base.autoSelectMatchingProfile),
            thermalGuardEnabled = j.optBoolean("thermalGuardEnabled", base.thermalGuardEnabled),
            thermalThresholdC = j.optInt("thermalThresholdC", base.thermalThresholdC).coerceIn(36, 58),
            memoryOptimizerEnabled = j.optBoolean("memoryOptimizerEnabled", base.memoryOptimizerEnabled),
            ioBoostEnabled = j.optBoolean("ioBoostEnabled", base.ioBoostEnabled),
            aggressiveDozeEnabled = j.optBoolean("aggressiveDozeEnabled", base.aggressiveDozeEnabled),
            networkTunerEnabled = j.optBoolean("networkTunerEnabled", base.networkTunerEnabled),
            panicWatcherEnabled = j.optBoolean("panicWatcherEnabled", base.panicWatcherEnabled),
            avcMonitorEnabled = j.optBoolean("avcMonitorEnabled", base.avcMonitorEnabled),
            autoStartWithBoot = j.optBoolean("autoStartWithBoot", false),
            bootApplyKernelDriver = if (schema >= 2) j.optBoolean("bootApplyKernelDriver", false) else false,
            bootApplyMemoryOptimizer = if (schema >= 2) j.optBoolean("bootApplyMemoryOptimizer", false) else false,
            bootApplyIoBoost = if (schema >= 2) j.optBoolean("bootApplyIoBoost", false) else false,
            bootApplyThermalGuard = if (schema >= 2) j.optBoolean("bootApplyThermalGuard", false) else false,
            bootDelaySeconds = j.optInt("bootDelaySeconds", base.bootDelaySeconds).coerceIn(5, 60),
            bootloopWatchdogEnabled = j.optBoolean("bootloopWatchdogEnabled", base.bootloopWatchdogEnabled),
            autoCheckUpdateOnLaunch = j.optBoolean("autoCheckUpdateOnLaunch", base.autoCheckUpdateOnLaunch),
            autoUpdateWithRoot = j.optBoolean("autoUpdateWithRoot", base.autoUpdateWithRoot),
            logBufferLimit = j.optInt("logBufferLimit", base.logBufferLimit).coerceIn(100, 500),
            showLogMilliseconds = j.optBoolean("showLogMilliseconds", base.showLogMilliseconds),
            consoleFontSizeSp = j.optInt("consoleFontSizeSp", base.consoleFontSizeSp).coerceIn(10, 13),
            autoClearLogsOnDeploy = j.optBoolean("autoClearLogsOnDeploy", base.autoClearLogsOnDeploy),
            hideRecentsAndScreenshots = j.optBoolean("hideRecentsAndScreenshots", base.hideRecentsAndScreenshots),
            cloakRecentsEnabled = j.optBoolean("cloakRecentsEnabled", base.cloakRecentsEnabled),
            loadAndAutoExit = j.optBoolean("loadAndAutoExit", base.loadAndAutoExit)
        )
        restored to if (schema < CURRENT_SCHEMA_VERSION) "Migrated schema v$schema -> v$CURRENT_SCHEMA_VERSION safely." else "Parsed schema v$schema."
    }.getOrElse { null to "Invalid config JSON: ${it.localizedMessage ?: "Parse error"}" }

    suspend fun exportToDisk(context: Context, settings: UserSettings): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        runCatching {
            val json = serializeSettings(settings)
            val temp = File(context.cacheDir, "prime_config_export.json")
            temp.writeText(json, Charsets.UTF_8)
            val res = UniversalRootAdapter.exec(
                "mkdir -p /sdcard/Download && cat '${temp.absolutePath}' > '$DEFAULT_BACKUP_PATH' && chmod 644 '$DEFAULT_BACKUP_PATH'",
                timeoutMs = 6000L
            )
            temp.delete()
            if (res.succeeded) true to "Saved configuration (schema v$CURRENT_SCHEMA_VERSION) to $DEFAULT_BACKUP_PATH"
            else false to "Export failed: ${res.combinedOutput.joinToString(" ")}"
        }.getOrElse { false to "Export error: ${it.localizedMessage ?: "Unknown"}" }
    }

    suspend fun importFromDisk(prefs: PreferencesManager): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        runCatching {
            val res = UniversalRootAdapter.exec(
                "[ -f '$DEFAULT_BACKUP_PATH' ] && cat '$DEFAULT_BACKUP_PATH' || exit 4",
                timeoutMs = 6000L
            )
            if (!res.succeeded || res.stdout.isEmpty()) {
                return@withContext false to "No backup found at $DEFAULT_BACKUP_PATH"
            }
            val cur = prefs.current()
            val (restored, note) = deserializeAndMigrate(res.stdout.joinToString("\n"), cur)
            if (restored == null) return@withContext false to note
            prefs.applyImportedSettings(restored)
            true to "Configuration restored ($note)"
        }.getOrElse { false to "Import error: ${it.localizedMessage ?: "Unknown"}" }
    }

    private inline fun <reified T : Enum<T>> enumOr(raw: String, fallback: T): T =
        runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
}
