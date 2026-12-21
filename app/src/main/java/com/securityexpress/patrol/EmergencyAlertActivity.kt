package com.securityexpress.patrol

import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class EmergencyAlertActivity : PatrolActivity() {
    private var player: MediaPlayer? = null
    private lateinit var rootScroll: ScrollView
    private lateinit var alertHeadline: TextView
    private lateinit var alertTime: TextView
    private lateinit var alertDeviceId: TextView
    private lateinit var alertOwner: TextView
    private lateinit var alertLandmark: TextView
    private lateinit var alertGps: TextView
    private lateinit var gatePhoto: ImageView

    private val flashHandler = Handler(Looper.getMainLooper())
    private var isRedPhase = true

    private val flashRunnable = object : Runnable {
        override fun run() {
            rootScroll.setBackgroundColor(
                if (isRedPhase) Color.parseColor("#991B1B") else Color.parseColor("#450A0A")
            )
            isRedPhase = !isRedPhase
            flashHandler.postDelayed(this, 450)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        @Suppress("DEPRECATION")
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
                WindowManager.LayoutParams.FLAG_ALLOW_LOCK_WHILE_SCREEN_ON
        )

        setContentView(R.layout.activity_alert)
        rootScroll = findViewById(R.id.alertRoot)
        alertHeadline = findViewById(R.id.alertHeadline)
        alertTime = findViewById(R.id.alertTime)
        alertDeviceId = findViewById(R.id.alertDeviceId)
        alertOwner = findViewById(R.id.alertOwner)
        alertLandmark = findViewById(R.id.alertLandmark)
        alertGps = findViewById(R.id.alertGps)
        gatePhoto = findViewById(R.id.gatePhoto)
        gatePhoto.clipToOutline = true

        findViewById<Button>(R.id.navigateButton).setOnClickListener { openMap() }
        findViewById<Button>(R.id.stopSirenButton).setOnClickListener { stopAlarmAndFlash() }
        findViewById<Button>(R.id.closeAlertButton).setOnClickListener {
            stopAlarmAndFlash()
            AlertLauncher.cancel(this)
            finish()
        }

        bind(intent)
        startLoudAlarm()
        flashHandler.post(flashRunnable)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        bind(intent)
    }

    override fun onDestroy() {
        stopAlarmAndFlash()
        super.onDestroy()
    }

    private fun bind(source: Intent) {
        val type = source.getStringExtra(AlertLauncher.EXTRA_TYPE) ?: AlertTypes.PANIC_CALL
        val id = source.getStringExtra(AlertLauncher.EXTRA_DEVICE_ID).orEmpty()
        val owner = source.getStringExtra(AlertLauncher.EXTRA_OWNER).orEmpty()
        val landmark = source.getStringExtra(AlertLauncher.EXTRA_LANDMARK).orEmpty()
        val lat = source.getDoubleExtra(AlertLauncher.EXTRA_LAT, 0.0)
        val lon = source.getDoubleExtra(AlertLauncher.EXTRA_LON, 0.0)
        val timestamp = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())

        alertHeadline.text = alertTypeLabel(type).uppercase(Locale.getDefault())
        alertTime.text = getString(R.string.alert_received_at, timestamp)
        alertDeviceId.text = getString(
            R.string.alert_house_id,
            id.ifBlank { getString(R.string.unknown_owner) }
        )
        alertOwner.text = owner.ifBlank { getString(R.string.unknown_owner) }
        alertLandmark.text = getString(
            R.string.alert_landmark_line,
            landmark.ifBlank { getString(R.string.unknown_landmark) }
        )
        alertGps.text = getString(
            R.string.alert_gps_line,
            String.format(Locale.US, "%.6f", lat),
            String.format(Locale.US, "%.6f", lon)
        )
        bindGatePhoto(id)
    }

    private fun bindGatePhoto(deviceId: String) {
        val home = HomeDirectory.findByDeviceId(this, deviceId)
        when {
            GatePhotoStore.exists(home?.gateImagePath) ->
                gatePhoto.setImageURI(Uri.fromFile(File(home!!.gateImagePath!!)))
            home != null && home.gateImageRes != 0 ->
                gatePhoto.setImageResource(home.gateImageRes)
            else -> {
                val fallback = HomeDirectory.getGatePhotoById(deviceId)
                if (fallback != 0) {
                    gatePhoto.setImageResource(fallback)
                } else {
                    gatePhoto.setImageResource(android.R.drawable.ic_menu_gallery)
                }
            }
        }
    }

    private fun openMap() {
        stopAlarmAndFlash()
        val lat = intent.getDoubleExtra(AlertLauncher.EXTRA_LAT, 0.0)
        val lon = intent.getDoubleExtra(AlertLauncher.EXTRA_LON, 0.0)
        val id = intent.getStringExtra(AlertLauncher.EXTRA_DEVICE_ID).orEmpty()
        val label = Uri.encode(id)
        val geoUri = Uri.parse("geo:$lat,$lon?q=$lat,$lon($label)")
        try {
            startActivity(Intent(Intent.ACTION_VIEW, geoUri))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.no_map_app, Toast.LENGTH_LONG).show()
        }
    }

    private fun startLoudAlarm() {
        if (player != null) return
        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        val mediaPlayer = MediaPlayer()
        try {
            mediaPlayer.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            mediaPlayer.setDataSource(this, alarmUri)
            mediaPlayer.isLooping = true
            mediaPlayer.setOnPreparedListener { prepared ->
                if (player === prepared) prepared.start()
            }
            mediaPlayer.prepareAsync()
            player = mediaPlayer
        } catch (error: IOException) {
            Log.e(TAG, "Unable to start the alarm tone", error)
            mediaPlayer.release()
        } catch (error: IllegalArgumentException) {
            Log.e(TAG, "Unable to start the alarm tone", error)
            mediaPlayer.release()
        } catch (error: SecurityException) {
            Log.e(TAG, "Unable to start the alarm tone", error)
            mediaPlayer.release()
        }
    }

    private fun stopAlarmAndFlash() {
        flashHandler.removeCallbacks(flashRunnable)
        if (::rootScroll.isInitialized) {
            rootScroll.setBackgroundColor(Color.parseColor("#7F1D1D"))
        }
        val current = player ?: return
        player = null
        current.setOnPreparedListener(null)
        try {
            if (current.isPlaying) current.stop()
        } catch (_: IllegalStateException) {
            // Released before playback started.
        }
        current.release()
    }

    private companion object {
        const val TAG = "EmergencyAlertActivity"
    }
}
