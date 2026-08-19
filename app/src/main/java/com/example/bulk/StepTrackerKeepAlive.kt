package com.example.bulk

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.core.content.ContextCompat

internal object SessionStore {
    const val PREFS = "step_session_state"

    fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isRunning(ctx: Context) = prefs(ctx).getBoolean("isRunning", false)
}

object StepTrackerKeepAlive {
    private const val HEARTBEAT_REQ = 99
    private const val HEARTBEAT_MS = 10 * 60 * 1000L
    private const val QUICK_RESTART_MS = 1_200L

    fun restoreIfNeeded(ctx: Context) {
        if (!SessionStore.isRunning(ctx)) return
        if (StepTrackerService.isRunning.value) return
        startService(ctx)
    }

    fun startService(ctx: Context, action: String? = null) {
        val i = Intent(ctx, StepTrackerService::class.java)
        if (action != null) i.action = action
        try {
            ContextCompat.startForegroundService(ctx, i)
        } catch (_: Exception) {
            // Android 12+ may block background FGS starts. Sticky restart,
            // boot, package-replaced, or the next UI open will pick us up.
        }
    }

    fun scheduleHeartbeat(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.setAndAllowWhileIdle(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            SystemClock.elapsedRealtime() + HEARTBEAT_MS,
            heartbeatPi(ctx)
        )
    }

    fun cancelHeartbeat(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(heartbeatPi(ctx))
    }

    fun scheduleQuickRestart(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.setAndAllowWhileIdle(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            SystemClock.elapsedRealtime() + QUICK_RESTART_MS,
            heartbeatPi(ctx)
        )
    }

    private fun heartbeatPi(ctx: Context): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, HEARTBEAT_REQ,
            Intent(ctx, StepTrackerAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
}

class StepTrackerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        StepTrackerKeepAlive.restoreIfNeeded(context)
        if (SessionStore.isRunning(context)) {
            StepTrackerKeepAlive.scheduleHeartbeat(context)
        }
    }
}

class StepTrackerLifecycleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.intent.action.QUICKBOOT_POWERON" -> {
                StepTrackerKeepAlive.restoreIfNeeded(context)
                if (SessionStore.isRunning(context)) {
                    StepTrackerKeepAlive.scheduleHeartbeat(context)
                }
            }
            Intent.ACTION_SHUTDOWN,
            "android.intent.action.QUICKBOOT_POWEROFF" -> {
                SessionStore.prefs(context).edit().commit()
            }
        }
    }
}
