package com.securityexpress.patrol

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.util.Locale

class HouseDetailActivity : PatrolActivity() {
    private var phoneKey: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_house_detail)
        phoneKey = intent.getStringExtra(EXTRA_PHONE).orEmpty()
        findViewById<ImageView>(R.id.detailGatePhoto).clipToOutline = true
        findViewById<Button>(R.id.detailNavigateButton).setOnClickListener { openMap() }
        findViewById<Button>(R.id.detailTestAlertButton).setOnClickListener { testAlert() }
        findViewById<Button>(R.id.detailRemoveButton).visibility = View.GONE
        findViewById<Button>(R.id.detailBackButton).setOnClickListener { finish() }
        bind()
    }

    private fun currentHome(): Home? = HomeDirectory.findByPhone(this, phoneKey)

    private fun bind() {
        val home = currentHome()
        if (home == null) {
            Toast.makeText(this, R.string.home_not_found, Toast.LENGTH_LONG).show()
            finish()
            return
        }
        findViewById<TextView>(R.id.detailTitle).text = home.deviceId
        val stationLine = home.stationName.ifBlank { getString(R.string.unknown_station) }
        findViewById<TextView>(R.id.detailInfo).text = getString(
            R.string.house_detail_body,
            home.deviceId,
            home.ownerName.ifBlank { getString(R.string.unknown_owner) },
            home.phone,
            home.landmark.ifBlank { getString(R.string.unknown_landmark) },
            String.format(Locale.US, "%.6f", home.lat),
            String.format(Locale.US, "%.6f", home.lon)
        ) + "\n" + getString(R.string.house_detail_station, stationLine) +
            "\n" + getString(R.string.house_detail_synced_from_admin)
        val photo = findViewById<ImageView>(R.id.detailGatePhoto)
        when {
            GatePhotoStore.exists(home.gateImagePath) ->
                photo.setImageURI(Uri.fromFile(File(home.gateImagePath!!)))
            home.gateImageRes != 0 -> photo.setImageResource(home.gateImageRes)
            else -> photo.setImageResource(android.R.drawable.ic_menu_gallery)
        }
    }

    private fun openMap() {
        val home = currentHome() ?: return
        val label = Uri.encode(home.deviceId)
        val geoUri = Uri.parse("geo:${home.lat},${home.lon}?q=${home.lat},${home.lon}($label)")
        try {
            startActivity(Intent(Intent.ACTION_VIEW, geoUri))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, R.string.no_map_app, Toast.LENGTH_LONG).show()
        }
    }

    private fun testAlert() {
        val home = currentHome() ?: return
        AlertLauncher.launch(
            context = this,
            alertType = AlertTypes.PANIC_CALL,
            deviceId = home.deviceId,
            owner = home.ownerName,
            lat = home.lat,
            lon = home.lon,
            landmark = home.landmark,
            openImmediately = true
        )
    }

    companion object {
        const val EXTRA_PHONE = "phone"
    }
}
