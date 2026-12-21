package com.securityexpress.patrol

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.util.Log

/**
 * Starts a short foreground notification then opens the alert screen.
 * BroadcastReceivers alone often cannot start an activity while the app is closed.
 */
class AlertLaunchService : Service() {
    private val stopHandler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        val alertType = intent.getStringExtra(AlertLauncher.EXTRA_TYPE) ?: AlertTypes.PANIC_CALL
        val deviceId = intent.getStringExtra(AlertLauncher.EXTRA_DEVICE_ID).orEmpty()
        val owner = intent.getStringExtra(AlertLauncher.EXTRA_OWNER).orEmpty()
        val landmark = intent.getStringExtra(AlertLauncher.EXTRA_LANDMARK).orEmpty()
        val lat = intent.getDoubleExtra(AlertLauncher.EXTRA_LAT, 0.0)
        val lon = intent.getDoubleExtra(AlertLauncher.EXTRA_LON, 0.0)

        val notification = AlertLauncher.buildNotification(
            context = this,
            alertType = alertType,
            deviceId = deviceId,
            owner = owner,
            lat = lat,
            lon = lon,
            landmark = landmark
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    AlertLauncher.NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE
                )
            } else {
                startForeground(AlertLauncher.NOTIFICATION_ID, notification)
            }
        } catch (error: Exception) {
            Log.e(TAG, "Unable to start foreground alert service", error)
            AlertLauncher.postNotificationOnly(this, notification)
        }

        wakeCpuBriefly()
        AlertLauncher.openAlertActivity(this, alertType, deviceId, owner, landmark, lat, lon)
        if (!Settings.canDrawOverlays(this)) {
            AlertLauncher.fireFullScreenPendingIntent(
                this, alertType, deviceId, owner, landmark, lat, lon
            )
        }

        stopHandler.postDelayed({
            stopForeground(STOP_FOREGROUND_DETACH)
            stopSelf()
        }, 2_500L)

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        stopHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun wakeCpuBriefly() {
        val powerManager = getSystemService(PowerManager::class.java) ?: return
        val wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "patrol:alert"
        )
        wakeLock.acquire(3_000L)
    }

    companion object {
        private const val TAG = "AlertLaunchService"

        fun start(
            context: Context,
            alertType: String,
            deviceId: String,
            owner: String,
            lat: Double,
            lon: Double,
            landmark: String
        ) {
            val intent = Intent(context, AlertLaunchService::class.java).apply {
                putExtra(AlertLauncher.EXTRA_TYPE, alertType)
                putExtra(AlertLauncher.EXTRA_DEVICE_ID, deviceId)
                putExtra(AlertLauncher.EXTRA_OWNER, owner)
                putExtra(AlertLauncher.EXTRA_LAT, lat)
                putExtra(AlertLauncher.EXTRA_LON, lon)
                putExtra(AlertLauncher.EXTRA_LANDMARK, landmark)
            }
            androidx.core.content.ContextCompat.startForegroundService(context, intent)
        }
    }
}
