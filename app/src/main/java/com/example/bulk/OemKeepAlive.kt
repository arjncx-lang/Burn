package com.example.bulk

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

/**
 * Opens the closest OEM "autostart / run in background" screen.
 * Transsion (Infinix / Tecno / itel) first, then other common killers.
 */
fun openOemKeepAlive(ctx: Context) {
    val pkg = ctx.packageName
    val tries = buildList {
        add(component("com.transsion.phonemanager", "com.transsion.phonemanager.startup.StartupAppListActivity"))
        add(component("com.transsion.phonemanager", "com.transsion.phonemanager.autoStart.AutoStartActivity"))
        add(component("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"))
        add(component("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"))
        add(component("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"))
        add(component("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"))
        add(component("com.huawei.systemmanager", "com.huawei.systemmanager.appcontrol.activity.StartupAppControlActivity"))
        add(component("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"))
        add(component("com.oplus.safecenter", "com.oplus.safecenter.startupapp.StartupAppListActivity"))
        add(component("com.samsung.android.lool", "com.samsung.android.sm.ui.battery.BatteryActivity"))
        add(component("com.evenwell.powersaving.g3", "com.evenwell.powersaving.g3.exception.PowerSaverExceptionActivity"))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            add(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
        add(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(Uri.parse("package:$pkg")))
    }
    for (intent in tries) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent.resolveActivity(ctx.packageManager) == null) continue
        try {
            ctx.startActivity(intent)
            return
        } catch (_: Exception) { }
    }
}

private fun component(pkg: String, cls: String): Intent =
    Intent().setClassName(pkg, cls)
