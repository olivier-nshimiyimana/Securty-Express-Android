package com.securityexpress.patrol

import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import java.util.Locale

object AlertLauncher {
    const val CHANNEL_ID = "emergency_alerts_v2"
    const val NOTIFICATION_ID = 1001

    const val EXTRA_TYPE = "ALERT_TYPE"
    const val EXTRA_DEVICE_ID = "DEVICE_ID"
    const val EXTRA_OWNER = "OWNER"
    const val EXTRA_LAT = "LAT"
    const val EXTRA_LON = "LON"
    const val EXTRA_LANDMARK = "LANDMARK"

    fun launch(
        context: Context,
        alertType: String,
        deviceId: String,
        owner: String,
        lat: Double,
        lon: Double,
        landmark: String,
        openImmediately: Boolean = false
    ) {
        val appContext = context.applicationContext
        AlertNotifications.ensureChannel(appContext)

        val notification = buildNotification(
            context = appContext,
            alertType = alertType,
            deviceId = deviceId,
            owner = owner,
            lat = lat,
            lon = lon,
            landmark = landmark
        )
        postNotificationOnly(appContext, notification)

        val canOverlay = Settings.canDrawOverlays(appContext)
        val monitorArmed = PatrolMonitorService.isArmed(appContext)

        if (openImmediately || canOverlay || monitorArmed) {
            openAlertActivity(appContext, alertType, deviceId, owner, landmark, lat, lon)
        }

        try {
            AlertLaunchService.start(
                context = appContext,
                alertType = alertType,
                deviceId = deviceId,
                owner = owner,
                lat = lat,
                lon = lon,
                landmark = landmark
            )
        } catch (error: Exception) {
            Log.e(TAG, "Foreground alert service failed", error)
            if (!openImmediately && !canOverlay) {
                fireFullScreenPendingIntent(appContext, alertType, deviceId, owner, landmark, lat, lon)
            }
        }
    }

    fun buildNotification(
        context: Context,
        alertType: String,
        deviceId: String,
        owner: String,
        lat: Double,
        lon: Double,
        landmark: String
    ): Notification {
        val localized = AppLanguage.wrap(context)
        val typeLabel = localized.alertTypeLabel(alertType)
        val ownerLabel = owner.ifBlank { localized.getString(R.string.unknown_owner) }
        val landmarkLabel = landmark.ifBlank { localized.getString(R.string.unknown_landmark) }
        val latText = String.format(Locale.US, "%.6f", lat)
        val lonText = String.format(Locale.US, "%.6f", lon)

        val pending = alertPendingIntent(context, alertType, deviceId, owner, landmark, lat, lon)

        val home = HomeDirectory.findByDeviceId(context, deviceId)
        val largeIcon = when {
            GatePhotoStore.exists(home?.gateImagePath) ->
                BitmapFactory.decodeFile(home?.gateImagePath)
            home != null && home.gateImageRes != 0 ->
                BitmapFactory.decodeResource(context.resources, home.gateImageRes)
            else ->
                BitmapFactory.decodeResource(context.resources, R.mipmap.ic_launcher_foreground)
        }

        val bigText = localized.getString(
            R.string.alert_notification_big,
            deviceId,
            ownerLabel,
            landmarkLabel,
            latText,
            lonText
        )

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_alert)
            .setLargeIcon(largeIcon)
            .setColor(ContextCompat.getColor(context, R.color.patrol_red))
            .setColorized(true)
            .setContentTitle(localized.getString(R.string.alert_notification_title, typeLabel))
            .setContentText(localized.getString(R.string.alert_notification_text, deviceId, landmarkLabel))
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(localized.getString(R.string.alert_notification_title, typeLabel))
                    .bigText(bigText)
            )
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setOnlyAlertOnce(false)
            .setContentIntent(pending)
            .setFullScreenIntent(pending, true)
            .addAction(
                R.drawable.ic_stat_alert,
                localized.getString(R.string.alert_notification_action_open),
                pending
            )
            .setVibrate(longArrayOf(0, 700, 180, 700, 180, 900))
            .setLights(ContextCompat.getColor(context, R.color.patrol_yellow), 600, 400)
            .build()
    }

    fun postNotificationOnly(context: Context, notification: Notification) {
        context.getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, notification)
    }

    fun cancel(context: Context) {
        context.applicationContext
            .getSystemService(NotificationManager::class.java)
            .cancel(NOTIFICATION_ID)
    }

    fun fireFullScreenPendingIntent(
        context: Context,
        alertType: String,
        deviceId: String,
        owner: String,
        landmark: String,
        lat: Double,
        lon: Double
    ) {
        try {
            val pending = alertPendingIntent(context, alertType, deviceId, owner, landmark, lat, lon)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val options = ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                )
                pending.send(context, 0, null, null, null, null, options.toBundle())
            } else {
                pending.send()
            }
        } catch (error: Exception) {
            Log.e(TAG, "Unable to fire full-screen pending intent", error)
        }
    }

    fun openAlertActivity(
        context: Context,
        alertType: String,
        deviceId: String,
        owner: String,
        landmark: String,
        lat: Double,
        lon: Double
    ) {
        try {
            context.startActivity(
                alertIntent(context, alertType, deviceId, owner, landmark, lat, lon)
            )
        } catch (error: Exception) {
            Log.e(TAG, "Unable to open alert activity", error)
            fireFullScreenPendingIntent(context, alertType, deviceId, owner, landmark, lat, lon)
        }
    }

    fun alertPendingIntent(
        context: Context,
        alertType: String,
        deviceId: String,
        owner: String,
        landmark: String,
        lat: Double,
        lon: Double
    ): PendingIntent {
        return PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            alertIntent(context, alertType, deviceId, owner, landmark, lat, lon),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun alertIntent(
        context: Context,
        alertType: String,
        deviceId: String,
        owner: String,
        landmark: String,
        lat: Double,
        lon: Double
    ): Intent {
        return Intent(context, EmergencyAlertActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            putExtra(EXTRA_TYPE, alertType)
            putExtra(EXTRA_DEVICE_ID, deviceId)
            putExtra(EXTRA_OWNER, owner)
            putExtra(EXTRA_LAT, lat)
            putExtra(EXTRA_LON, lon)
            putExtra(EXTRA_LANDMARK, landmark)
        }
    }

    private const val TAG = "AlertLauncher"
}
