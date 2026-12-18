package com.primemonir.loader.core

import android.app.Activity
import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.view.WindowManager

data class StealthWindowState(
    val flagSecureApplied: Boolean = false,
    val recentsCloaked: Boolean = false,
    val launcherDisguised: Boolean = false
)

/**
 * Upgraded Stealth & Privacy Controller (v1.0.3).
 *
 * Independently controls:
 *  - Screenshot & screen-recording protection (`FLAG_SECURE`)
 *  - Recents task cloaking (`setExcludeFromRecents` + disguised `TaskDescription`)
 *  - Launcher alias swap (`PrimeLauncherAlias` <-> `DisguiseLauncherAlias`) with state inspection
 */
object StealthManager {
    private const val PRIMARY_ALIAS = "com.primemonir.loader.PrimeLauncherAlias"
    private const val DISGUISE_ALIAS = "com.primemonir.loader.DisguiseLauncherAlias"
    private const val DISGUISE_TASK_LABEL = "System Notes"
    private const val PRIMARY_TASK_LABEL = "Prime Loader"

    fun applyLauncherDisguise(context: Context, enableDisguise: Boolean): Boolean = runCatching {
        val pm = context.packageManager
        val primary = ComponentName(context.packageName, PRIMARY_ALIAS)
        val disguise = ComponentName(context.packageName, DISGUISE_ALIAS)
        if (enableDisguise) {
            pm.setComponentEnabledSetting(disguise, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
            pm.setComponentEnabledSetting(primary, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        } else {
            pm.setComponentEnabledSetting(primary, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
            pm.setComponentEnabledSetting(disguise, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
        }
        true
    }.getOrDefault(false)

    fun isLauncherDisguiseActive(context: Context): Boolean = runCatching {
        val pm = context.packageManager
        val disguise = ComponentName(context.packageName, DISGUISE_ALIAS)
        pm.getComponentEnabledSetting(disguise) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    }.getOrDefault(false)

    fun applyWindowPrivacy(
        activity: Activity,
        blockScreenshots: Boolean,
        cloakRecents: Boolean = blockScreenshots,
        disguiseTaskLabel: Boolean = false
    ): StealthWindowState {
        if (blockScreenshots) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }

        val recentsApplied = runCatching {
            val am = activity.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.appTasks?.forEach { task -> task.setExcludeFromRecents(cloakRecents) }
            true
        }.getOrDefault(false)

        runCatching {
            val label = if (disguiseTaskLabel) DISGUISE_TASK_LABEL else PRIMARY_TASK_LABEL
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                activity.setTaskDescription(ActivityManager.TaskDescription.Builder().setLabel(label).build())
            } else {
                @Suppress("DEPRECATION")
                activity.setTaskDescription(ActivityManager.TaskDescription(label))
            }
        }

        return StealthWindowState(
            flagSecureApplied = blockScreenshots,
            recentsCloaked = cloakRecents && recentsApplied,
            launcherDisguised = disguiseTaskLabel || isLauncherDisguiseActive(activity)
        )
    }
}
