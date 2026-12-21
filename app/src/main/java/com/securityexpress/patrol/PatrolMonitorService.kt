package com.securityexpress.patrol

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

/**
 * Keeps patrol armed with a sticky foreground notification so call/SMS alerts
 * can open the emergency screen while the app UI is closed.
 */
class PatrolMonitorService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
        }
        AlertNotifications.ensureMonitorChannel(this)
        val notification = buildMonitorNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                MONITOR_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(MONITOR_NOTIFICATION_ID, notification)
        }
        prefs(this).edit().putBoolean(KEY_ARMED, true).apply()
        return START_STICKY
    }

    override fun onDestroy() {
        prefs(this).edit().putBoolean(KEY_ARMED, false).apply()
        super.onDestroy()
    }

    private fun buildMonitorNotification(): Notification {
        val localized = AppLanguage.wrap(this)
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, PatrolMonitorService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, MONITOR_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_alert)
            .setContentTitle(localized.getString(R.string.monitor_notification_title))
            .setContentText(localized.getString(R.string.monitor_notification_text))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openApp)
            .addAction(0, localized.getString(R.string.monitor_stop), stop)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    companion object {
        const val MONITOR_CHANNEL_ID = "patrol_monitor"
        const val MONITOR_NOTIFICATION_ID = 2002
        const val ACTION_STOP = "com.securityexpress.patrol.STOP_MONITOR"
        private const val PREFS = "patrol_monitor"
        private const val KEY_ARMED = "armed"

        fun isArmed(context: Context): Boolean =
            prefs(context).getBoolean(KEY_ARMED, false)

        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, PatrolMonitorService::class.java)
            )
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, PatrolMonitorService::class.java).setAction(ACTION_STOP)
            )
        }

        private fun prefs(context: Context) =
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }
}
