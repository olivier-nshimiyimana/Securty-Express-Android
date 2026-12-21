package com.securityexpress.patrol

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : PatrolActivity() {

    private val syncInFlight = AtomicBoolean(false)

    companion object {
        private val syncExecutor = Executors.newSingleThreadExecutor()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!AppLanguage.isChosen(this)) {
            startActivity(Intent(this, LanguageActivity::class.java))
            finish()
            return
        }
        setContentView(R.layout.activity_main)
        findViewById<Button>(R.id.settingsButton).setOnClickListener { openSettings() }
        findViewById<Button>(R.id.permissionsWarningButton).setOnClickListener { openSettings() }
        findViewById<Button>(R.id.monitorButton).setOnClickListener { toggleMonitor() }
        findViewById<EditText>(R.id.patrolPhoneInput).setText(OfficerSettings.getPatrolPhone(this))
        findViewById<Button>(R.id.savePatrolPhoneButton).setOnClickListener { savePatrolPhone() }
        findViewById<Button>(R.id.syncButton).setOnClickListener { syncHomes(manual = true) }
        findViewById<EditText>(R.id.homeSearchInput).addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                renderHomes()
            }
        })
    }

    override fun onResume() {
        super.onResume()
        if (isFinishing || !AppLanguage.isChosen(this)) return
        renderStatus()
        renderSyncStatus()
        renderHomes()
        syncHomes(manual = false)
    }

    private fun openSettings() {
        startActivity(Intent(this, SettingsActivity::class.java))
    }

    private fun toggleMonitor() {
        if (PatrolMonitorService.isArmed(this)) {
            PatrolMonitorService.stop(this)
            Toast.makeText(this, R.string.monitor_disarmed, Toast.LENGTH_SHORT).show()
        } else {
            if (!PatrolPermissions.isOverlayAllowed(this)) {
                Toast.makeText(this, R.string.monitor_needs_overlay, Toast.LENGTH_LONG).show()
            }
            PatrolMonitorService.start(this)
            Toast.makeText(this, R.string.monitor_armed, Toast.LENGTH_LONG).show()
        }
        renderStatus()
    }

    private fun savePatrolPhone() {
        val phone = findViewById<EditText>(R.id.patrolPhoneInput).text?.toString()?.trim().orEmpty()
        if (PhoneNumbers.normalize(phone) == null) {
            Toast.makeText(this, R.string.patrol_phone_invalid, Toast.LENGTH_LONG).show()
            return
        }
        OfficerSettings.setPatrolPhone(this, phone)
        renderSyncStatus()
        Toast.makeText(this, R.string.patrol_phone_saved, Toast.LENGTH_SHORT).show()
    }

    private fun syncHomes(manual: Boolean) {
        val phone = findViewById<EditText>(R.id.patrolPhoneInput).text?.toString()?.trim().orEmpty()
        if (PhoneNumbers.normalize(phone) != null) {
            OfficerSettings.setPatrolPhone(this, phone)
        }
        if (PhoneNumbers.normalize(OfficerSettings.getPatrolPhone(this)) == null) {
            if (manual) {
                Toast.makeText(this, R.string.patrol_phone_invalid, Toast.LENGTH_LONG).show()
            }
            renderSyncStatus()
            return
        }
        if (!syncInFlight.compareAndSet(false, true)) {
            if (manual) {
                Toast.makeText(this, R.string.sync_in_progress, Toast.LENGTH_SHORT).show()
            }
            return
        }
        findViewById<Button>(R.id.syncButton).isEnabled = false
        findViewById<TextView>(R.id.syncStatusText).setText(R.string.sync_in_progress)
        syncExecutor.execute {
            val result = OfficerSync.syncNow(this)
            runOnUiThread {
                syncInFlight.set(false)
                if (!isFinishing) {
                    findViewById<Button>(R.id.syncButton).isEnabled = true
                    renderSyncStatus()
                    renderStatus()
                    renderHomes()
                    if (manual) {
                        result.fold(
                            onSuccess = { count ->
                                Toast.makeText(
                                    this,
                                    getString(R.string.sync_success, count),
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            onFailure = {
                                Toast.makeText(
                                    this,
                                    getString(
                                        R.string.sync_failed,
                                        it.message ?: getString(R.string.sync_failed_generic)
                                    ),
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        )
                    }
                }
            }
        }
    }

    private fun renderSyncStatus() {
        val view = findViewById<TextView>(R.id.syncStatusText)
        val error = HomeDirectory.lastSyncError(this)
        val at = HomeDirectory.lastSyncAt(this)
        val patrolPhone = OfficerSettings.getPatrolPhone(this)
            .ifBlank { getString(R.string.patrol_phone_missing) }
        val base = when {
            error != null -> getString(R.string.sync_status_error, error)
            at > 0L -> getString(
                R.string.sync_status_ok,
                DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(at))
            )
            else -> getString(R.string.sync_status_never)
        }
        view.text = base + "\n" + getString(R.string.sync_status_patrol_phone, patrolPhone)
    }

    private fun renderStatus() {
        val warningButton = findViewById<Button>(R.id.permissionsWarningButton)
        warningButton.visibility =
            if (PatrolPermissions.hasMissingSetup(this)) View.VISIBLE else View.GONE

        val lines = mutableListOf<String>()
        lines += getString(
            if (PatrolMonitorService.isArmed(this)) R.string.status_monitor_armed
            else R.string.status_monitor_disarmed
        )
        val count = HomeDirectory.load(this).size
        lines += getString(R.string.status_home_count, count)
        if (count == 0) {
            lines += getString(R.string.status_no_homes_warning)
        }
        findViewById<TextView>(R.id.statusText).text = lines.joinToString("\n")

        findViewById<Button>(R.id.monitorButton).setText(
            if (PatrolMonitorService.isArmed(this)) R.string.monitor_disarm else R.string.monitor_arm
        )
    }

    private fun renderHomes() {
        val container = findViewById<LinearLayout>(R.id.homesContainer)
        container.removeAllViews()
        val query = findViewById<EditText>(R.id.homeSearchInput).text?.toString()?.trim().orEmpty()
        val homes = HomeDirectory.load(this).filter { home ->
            if (query.isEmpty()) return@filter true
            val haystack = listOf(
                home.deviceId,
                home.ownerName,
                home.phone,
                home.landmark,
                home.stationName
            ).joinToString(" ").lowercase()
            haystack.contains(query.lowercase())
        }
        if (homes.isEmpty()) {
            container.addView(TextView(this).apply {
                setText(if (query.isEmpty()) R.string.no_homes else R.string.no_homes_match)
                setTextAppearance(R.style.TextAppearance_Patrol_Body)
                setPadding(8, 16, 8, 8)
            })
            return
        }
        homes.forEach { home ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_home_row)
                setPadding(28, 28, 28, 28)
                val params = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
                params.topMargin = 16
                layoutParams = params
                gravity = android.view.Gravity.CENTER_VERTICAL
                isClickable = true
                isFocusable = true
                setOnClickListener { openHouseDetail(home.phone) }
            }
            val thumb = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(120, 120).apply { marginEnd = 20 }
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = ContextCompat.getDrawable(this@MainActivity, R.drawable.bg_gate_photo)
                clipToOutline = true
                when {
                    GatePhotoStore.exists(home.gateImagePath) ->
                        setImageURI(Uri.fromFile(java.io.File(home.gateImagePath!!)))
                    home.gateImageRes != 0 -> setImageResource(home.gateImageRes)
                    else -> setImageResource(android.R.drawable.ic_menu_gallery)
                }
            }
            row.addView(thumb)
            row.addView(TextView(this).apply {
                text = getString(
                    R.string.home_row,
                    home.deviceId,
                    home.phone,
                    home.ownerName.ifBlank { getString(R.string.unknown_owner) },
                    home.landmark.ifBlank { getString(R.string.unknown_landmark) }
                )
                setTextAppearance(R.style.TextAppearance_Patrol_Body)
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.patrol_text))
                textSize = 15f
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            row.addView(Button(this, null, 0).apply {
                setText(R.string.view_home)
                setBackgroundResource(R.drawable.bg_button_secondary)
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.patrol_text))
                setPadding(28, 18, 28, 18)
                setOnClickListener { openHouseDetail(home.phone) }
            })
            container.addView(row)
        }
    }

    private fun openHouseDetail(phone: String) {
        startActivity(
            Intent(this, HouseDetailActivity::class.java)
                .putExtra(HouseDetailActivity.EXTRA_PHONE, phone)
        )
    }
}
