package com.primemonir.loader.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_LOCKED_BOOT_COMPLETED) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val prefs = PreferencesManager(appContext)
                val engine = KernelEngine(appContext)
                val safeChange = SafeChangeManager(SystemStateHistory(appContext))

                val hooks = object : BootAutoStartCoordinator.BootHooks {
                    override suspend fun readSettings() = prefs.current()
                    override suspend fun readCurrentBootId(): String = runCatching {
                        File("/proc/sys/kernel/random/boot_id").readText().trim()
                    }.getOrDefault("")
                    override suspend fun markBootAttemptStarted(bootId: String, nowMs: Long) =
                        prefs.markBootAttemptStarted(bootId, nowMs)
                    override suspend fun markBootAttemptFinished() = prefs.markBootAttemptFinished()
                    override suspend fun tripBootloopWatchdog() = prefs.tripBootloopWatchdog()
                    override suspend fun delayBoot(seconds: Int) = delay(seconds.coerceIn(5, 60) * 1000L)
                    override suspend fun probeEnvironment() = RootShellManager.probeEnvironment()
                    override suspend fun probeCapabilities(env: RootEnvironment) = CapabilityRegistry.probeCapabilities(env)

                    override suspend fun evaluateSelectedProfile(env: RootEnvironment, settings: UserSettings): Pair<DriverProfile, ProfileCompatibility> {
                        val profiles = engine.buildAvailableProfiles(settings)
                        val selected = profiles.firstOrNull { it.id == settings.lastActiveProfileId } ?: profiles.first()
                        val cachedKey = VerifiedProfileCache.getForProfile(settings.verifiedProfileKeysCache, selected.id, settings.verifiedProfileKey)
                        val compat = engine.evaluateCompatibility(env, selected, cachedKey)
                        return selected to compat
                    }

                    override suspend fun isDriverAlreadyActive(env: RootEnvironment, profile: DriverProfile, settings: UserSettings): Pair<Boolean, String> {
                        val pre = engine.runPreFlightCheck(env, profile, settings)
                        return pre.isAlreadyActive to pre.bootSessionId
                    }

                    override suspend fun executeVerifiedProfile(env: RootEnvironment, profile: DriverProfile, settings: UserSettings, bootSessionId: String): Boolean {
                        val (result, _) = engine.executeProfile(env, profile, settings) { _, _ -> }
                        if (result.success) {
                            val verKey = if (result.kernelVerified) engine.buildVerificationKeyForActiveProfile(env, profile) else ""
                            prefs.recordActiveSession(bootSessionId, profile.id, profile.name, verKey)
                        }
                        return result.success
                    }

                    override suspend fun isMemoryOptimizerAlreadyActive(): Boolean {
                        val cur = safeChange.readLiveValue("echo \"\$(cat /proc/sys/vm/swappiness 2>/dev/null):\$(cat /proc/sys/vm/vfs_cache_pressure 2>/dev/null)\"")
                        return cur == "30:60"
                    }

                    override suspend fun applyMemoryOptimizerWithRollback(): Boolean =
                        RootPowerTools.tuneMemoryOptimizer(true, safeChange).first

                    override suspend fun isIoBoostAlreadyActive(): Boolean {
                        val io = RootPowerTools.probeIoState()
                        return io.readAheadKb >= 512
                    }

                    override suspend fun applyIoBoostWithRollback(): Boolean =
                        RootPowerTools.applyIoBoost(true, safeChange = safeChange).first

                    override suspend fun applyThermalGuardWithRollback(thresholdC: Int): Boolean =
                        RootPowerTools.enforceThermalGuard(thresholdC, safeChange).first
                }

                BootAutoStartCoordinator.runBootSequence(hooks)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
