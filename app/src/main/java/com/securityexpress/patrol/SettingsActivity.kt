package com.securityexpress.patrol

import android.app.role.RoleManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.net.toUri

class SettingsActivity : PatrolActivity() {

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { renderStatus() }

    private val roleLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { renderStatus() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        findViewById<Button>(R.id.backButton).setOnClickListener { finish() }
        findViewById<Button>(R.id.permissionButton).setOnClickListener { requestMissingPermissions() }
        findViewById<Button>(R.id.screeningButton).setOnClickListener { requestCallScreeningRole() }
        findViewById<Button>(R.id.fullScreenButton).setOnClickListener { openFullScreenSettings() }
        findViewById<Button>(R.id.overlayButton).setOnClickListener { openOverlaySettings() }
        findViewById<Button>(R.id.batteryButton).setOnClickListener { openBatterySettings() }
        findViewById<Button>(R.id.languageButton).setOnClickListener {
            startActivity(
                Intent(this, LanguageActivity::class.java)
                    .putExtra(LanguageActivity.EXTRA_PICK, true)
            )
        }
        findViewById<Button>(R.id.testAlertButton).setOnClickListener { sendTestAlert() }
    }

    override fun onResume() {
        super.onResume()
        renderStatus()
    }

    private fun requestMissingPermissions() {
        val missing = PatrolPermissions.missingPermissions(this)
        if (missing.isEmpty()) {
            Toast.makeText(this, R.string.permissions_already_granted, Toast.LENGTH_SHORT).show()
        } else {
            requestPermissionLauncher.launch(missing)
        }
    }

    private fun requestCallScreeningRole() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val roleManager = getSystemService(RoleManager::class.java)
        if (!roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
            Toast.makeText(this, R.string.screening_unavailable, Toast.LENGTH_LONG).show()
            return
        }
        if (roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)) {
            renderStatus()
            return
        }
        roleLauncher.launch(roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING))
    }

    private fun openFullScreenSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        startActivity(
            Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                .setData("package:$packageName".toUri())
        )
    }

    private fun openOverlaySettings() {
        startActivity(
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                "package:$packageName".toUri()
            )
        )
    }

    private fun openBatterySettings() {
        val powerManager = getSystemService(PowerManager::class.java)
        if (powerManager.isIgnoringBatteryOptimizations(packageName)) {
            Toast.makeText(this, R.string.battery_already_unrestricted, Toast.LENGTH_SHORT).show()
            return
        }
        try {
            startActivity(
                Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    .setData("package:$packageName".toUri())
            )
        } catch (_: Exception) {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
    }

    private fun sendTestAlert() {
        val home = HomeDirectory.load(this).firstOrNull()
        AlertLauncher.launch(
            context = this,
            alertType = AlertTypes.PANIC_CALL,
            deviceId = home?.deviceId ?: "TEST",
            owner = home?.ownerName ?: getString(R.string.test_owner),
            lat = home?.lat ?: 0.0,
            lon = home?.lon ?: 0.0,
            landmark = home?.landmark ?: getString(R.string.test_landmark),
            openImmediately = true
        )
    }

    private fun renderStatus() {
        val lines = mutableListOf<String>()
        lines += getString(
            if (PatrolPermissions.missingPermissions(this).isEmpty()) R.string.status_permissions_ok
            else R.string.status_permissions_missing
        )
        lines += screeningStatus()
        lines += fullScreenStatus()
        lines += getString(
            if (PatrolPermissions.isOverlayAllowed(this)) R.string.status_overlay_ok
            else R.string.status_overlay_missing
        )
        lines += getString(
            if (PatrolPermissions.isBatteryUnrestricted(this)) R.string.status_battery_ok
            else R.string.status_battery_missing
        )
        findViewById<TextView>(R.id.settingsStatusText).text = lines.joinToString("\n")

        val screeningButton = findViewById<Button>(R.id.screeningButton)
        val screeningHeld = PatrolPermissions.isCallScreeningHeld(this)
        screeningButton.visibility = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            View.VISIBLE
        } else {
            View.GONE
        }
        screeningButton.isEnabled = !screeningHeld
        screeningButton.setText(
            if (screeningHeld) R.string.screening_button_active else R.string.screening_button
        )

        findViewById<Button>(R.id.fullScreenButton).visibility =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) View.VISIBLE else View.GONE
    }

    private fun screeningStatus(): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return getString(R.string.status_screening_legacy)
        }
        return getString(
            if (PatrolPermissions.isCallScreeningHeld(this)) R.string.status_screening_ok
            else R.string.status_screening_missing
        )
    }

    private fun fullScreenStatus(): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            return getString(R.string.status_fullscreen_legacy)
        }
        return getString(
            if (PatrolPermissions.isFullScreenAllowed(this)) R.string.status_fullscreen_ok
            else R.string.status_fullscreen_missing
        )
    }
}
