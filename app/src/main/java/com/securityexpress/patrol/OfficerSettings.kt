package com.securityexpress.patrol

import android.content.Context

/**
 * Per-device officer settings. One APK for all rugged phones;
 * each phone stores its own station patrol number locally.
 */
object OfficerSettings {
    private const val PREFS = "officer_settings"
    private const val KEY_PATROL_PHONE = "patrol_phone"

    fun getPatrolPhone(context: Context): String {
        val stored = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_PATROL_PHONE, null)
            ?.trim()
            .orEmpty()
        if (stored.isNotEmpty()) return stored
        // Optional build default for first launch / lab installs only.
        return BuildConfig.OFFICER_PATROL_PHONE.trim()
    }

    fun setPatrolPhone(context: Context, phone: String) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PATROL_PHONE, phone.trim())
            .apply()
    }
}
