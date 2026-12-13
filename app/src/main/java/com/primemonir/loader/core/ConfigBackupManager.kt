package com.primemonir.loader.core

import android.content.Context
import com.primemonir.loader.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File

/**
 * Exports & restores all Prime Loader customization and engine settings
 * cleanly via JSON in /sdcard/Download/prime_loader_config.json.
 */
object ConfigBackupManager {

    const val DEFAULT_BACKUP_PATH = "/sdcard/Download/prime_loader_config.json"

    suspend fun exportToDisk(context: Context, settings: UserSettings): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        runCatching {
            val json = JSONObject().apply {
                put("schema", 1)
                put("appVersion", BuildConfig.VERSION_NAME)
                put("exportedAt", System.currentTimeMillis())
                put("themeMode", settings.themeMode.name)
                put("accent", settings.accent.name)
                put("cardStyle", settings.cardStyle.name)
                put("fontScale", settings.fontScale.name)
                put("borderStyle", settings.borderStyle.name)
                put("navBarStyle", settings.navBarStyle.name)
                put("navAutoHideOnScroll", settings.navAutoHideOnScroll)
                put("compactHeaderMode", settings.compactHeaderMode)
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
                put("bootDelaySeconds", settings.bootDelaySeconds)
                put("bootloopWatchdogEnabled", settings.bootloopWatchdogEnabled)
                put("autoCheckUpdateOnLaunch", settings.autoCheckUpdateOnLaunch)
                put("autoUpdateWithRoot", settings.autoUpdateWithRoot)
                put("logBufferLimit", settings.logBufferLimit)
                put("showLogMilliseconds", settings.showLogMilliseconds)
                put("autoClearLogsOnDeploy", settings.autoClearLogsOnDeploy)
                put("hideRecentsAndScreenshots", settings.hideRecentsAndScreenshots)
            }.toString(2)

            val temp = File(context.cacheDir, "prime_config_export.json")
            temp.writeText(json, Charsets.UTF_8)
            val (code, out) = RootShellManager.runDirectSuCommand(
                "mkdir -p /sdcard/Download && cat '${temp.absolutePath}' > '$DEFAULT_BACKUP_PATH' && chmod 644 '$DEFAULT_BACKUP_PATH'"
            )
            temp.delete()
            if (code == 0) true to "Saved configuration to $DEFAULT_BACKUP_PATH"
            else false to "Export failed: ${out.joinToString(" ")}"
        }.getOrElse { false to "Export error: ${it.localizedMessage ?: "Unknown"}" }
    }

    suspend fun importFromDisk(prefs: PreferencesManager): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        runCatching {
            val (code, lines) = RootShellManager.runDirectSuCommand(
                "[ -f '$DEFAULT_BACKUP_PATH' ] && cat '$DEFAULT_BACKUP_PATH' || exit 4"
            )
            if (code != 0 || lines.isEmpty()) {
                return@withContext false to "No backup found at $DEFAULT_BACKUP_PATH"
            }
            val j = JSONObject(lines.joinToString("\n"))
            val cur = prefs.current()
            val restored = cur.copy(
                themeMode = enumOr(j.optString("themeMode"), cur.themeMode),
                accent = enumOr(j.optString("accent"), cur.accent),
                cardStyle = enumOr(j.optString("cardStyle"), cur.cardStyle),
                fontScale = enumOr(j.optString("fontScale"), cur.fontScale),
                borderStyle = enumOr(j.optString("borderStyle"), cur.borderStyle),
                navBarStyle = enumOr(j.optString("navBarStyle"), cur.navBarStyle),
                navAutoHideOnScroll = j.optBoolean("navAutoHideOnScroll", cur.navAutoHideOnScroll),
                compactHeaderMode = j.optBoolean("compactHeaderMode", cur.compactHeaderMode),
                telemetryStripEnabled = j.optBoolean("telemetryStripEnabled", cur.telemetryStripEnabled),
                compactDensity = j.optBoolean("compactDensity", cur.compactDensity),
                language = enumOr(j.optString("language"), cur.language),
                animationSpeed = enumOr(j.optString("animationSpeed"), cur.animationSpeed),
                logTypingSpeed = enumOr(j.optString("logTypingSpeed"), cur.logTypingSpeed),
                hapticsEnabled = j.optBoolean("hapticsEnabled", cur.hapticsEnabled),
                executionEngineMode = enumOr(j.optString("executionEngineMode"), cur.executionEngineMode),
                autoVerifyPostLoad = j.optBoolean("autoVerifyPostLoad", cur.autoVerifyPostLoad),
                coreTempShredderEnabled = j.optBoolean("coreTempShredderEnabled", cur.coreTempShredderEnabled),
                sessionGuardEnabled = j.optBoolean("sessionGuardEnabled", cur.sessionGuardEnabled),
                autoSelectMatchingProfile = j.optBoolean("autoSelectMatchingProfile", cur.autoSelectMatchingProfile),
                thermalGuardEnabled = j.optBoolean("thermalGuardEnabled", cur.thermalGuardEnabled),
                thermalThresholdC = j.optInt("thermalThresholdC", cur.thermalThresholdC).coerceIn(36, 58),
                memoryOptimizerEnabled = j.optBoolean("memoryOptimizerEnabled", cur.memoryOptimizerEnabled),
                ioBoostEnabled = j.optBoolean("ioBoostEnabled", cur.ioBoostEnabled),
                aggressiveDozeEnabled = j.optBoolean("aggressiveDozeEnabled", cur.aggressiveDozeEnabled),
                networkTunerEnabled = j.optBoolean("networkTunerEnabled", cur.networkTunerEnabled),
                panicWatcherEnabled = j.optBoolean("panicWatcherEnabled", cur.panicWatcherEnabled),
                avcMonitorEnabled = j.optBoolean("avcMonitorEnabled", cur.avcMonitorEnabled),
                autoStartWithBoot = j.optBoolean("autoStartWithBoot", cur.autoStartWithBoot),
                bootDelaySeconds = j.optInt("bootDelaySeconds", cur.bootDelaySeconds).coerceIn(5, 60),
                bootloopWatchdogEnabled = j.optBoolean("bootloopWatchdogEnabled", cur.bootloopWatchdogEnabled),
                autoCheckUpdateOnLaunch = j.optBoolean("autoCheckUpdateOnLaunch", cur.autoCheckUpdateOnLaunch),
                autoUpdateWithRoot = j.optBoolean("autoUpdateWithRoot", cur.autoUpdateWithRoot),
                logBufferLimit = j.optInt("logBufferLimit", cur.logBufferLimit).coerceIn(100, 500),
                showLogMilliseconds = j.optBoolean("showLogMilliseconds", cur.showLogMilliseconds),
                autoClearLogsOnDeploy = j.optBoolean("autoClearLogsOnDeploy", cur.autoClearLogsOnDeploy),
                hideRecentsAndScreenshots = j.optBoolean("hideRecentsAndScreenshots", cur.hideRecentsAndScreenshots)
            )
            prefs.applyImportedSettings(restored)
            true to "Configuration restored from $DEFAULT_BACKUP_PATH"
        }.getOrElse { false to "Invalid config JSON: ${it.localizedMessage ?: "Parse error"}" }
    }

    private inline fun <reified T : Enum<T>> enumOr(raw: String, fallback: T): T =
        runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
}
