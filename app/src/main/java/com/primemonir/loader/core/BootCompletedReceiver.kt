package com.primemonir.loader.core

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_LOCKED_BOOT_COMPLETED) return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val prefs = PreferencesManager(appContext)
                val settings = prefs.current()
                if (!settings.autoStartWithBoot) return@launch

                if (settings.bootloopWatchdogEnabled && settings.bootPendingAttempt && settings.consecutiveBootFailures >= 1) {
                    prefs.tripBootloopWatchdog()
                    return@launch
                }

                prefs.markBootAttemptStarted()
                delay(settings.bootDelaySeconds * 1000L)

                val env = RootShellManager.probeEnvironment()
                if (!env.isRootGranted) { prefs.markBootAttemptFinished(); return@launch }

                val engine = KernelEngine(appContext)
                val profiles = engine.buildAvailableProfiles(settings)
                val targetId = if (settings.autoSelectMatchingProfile && settings.lastActiveProfileId == "auto_adaptive") {
                    engine.findBestProfileId(env, profiles, settings.lastActiveProfileId)
                } else settings.lastActiveProfileId
                val selected = profiles.firstOrNull { it.id == targetId } ?: profiles.first()

                val preFlight = engine.runPreFlightCheck(env, selected, settings)
                if (!preFlight.isAlreadyActive) {
                    val (result, _) = engine.executeProfile(env, selected, settings) { _, _ -> }
                    if (result.success) prefs.recordActiveSession(preFlight.bootSessionId, selected.id, selected.name)
                }

                if (settings.memoryOptimizerEnabled) RootPowerTools.tuneMemoryOptimizer(true)
                if (settings.ioBoostEnabled) RootPowerTools.applyIoBoost(true)
                if (settings.thermalGuardEnabled) RootPowerTools.enforceThermalGuard(settings.thermalThresholdC)

                prefs.markBootAttemptFinished()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
