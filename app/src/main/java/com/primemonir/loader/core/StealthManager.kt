package com.primemonir.loader.core

import android.app.Activity
import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.view.WindowManager

object StealthManager {
    private const val PRIMARY_ALIAS = "com.primemonir.loader.PrimeLauncherAlias"
    private const val DISGUISE_ALIAS = "com.primemonir.loader.DisguiseLauncherAlias"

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

    fun applyWindowPrivacy(activity: Activity, secureEnabled: Boolean) {
        if (secureEnabled) activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        runCatching {
            val am = activity.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.appTasks?.forEach { task -> task.setExcludeFromRecents(secureEnabled) }
        }
    }
}
