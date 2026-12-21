package com.securityexpress.patrol

import android.content.Context
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class Home(
    val deviceId: String,
    val ownerName: String,
    val phone: String,
    val lat: Double,
    val lon: Double,
    val landmark: String,
    val gateImageRes: Int = 0,
    val gateImagePath: String? = null,
    val stationName: String = "",
    val configVersion: Int = 0,
    val gatePhotoUrl: String? = null
)

object HomeDirectory {
    private const val PREFS = "home_directory"
    private const val KEY_HOMES = "homes"
    private const val KEY_LAST_SYNC_AT = "last_sync_at"
    private const val KEY_LAST_SYNC_ERROR = "last_sync_error"

    /** Optional bundled offline photos (legacy demo assets), keyed by house id. */
    private val gatePhotosByDeviceId = mapOf(
        "LUB-HOME-0042" to R.drawable.gate_lub_0042,
        "TEST-BOX-01" to R.drawable.gate_test_01
    )

    fun load(context: Context): List<Home> = readHomes(context)

    fun findByPhone(context: Context, raw: String?): Home? {
        if (raw.isNullOrBlank()) return null
        return load(context).firstOrNull { PhoneNumbers.matches(it.phone, raw) }
    }

    fun findByDeviceId(context: Context, deviceId: String?): Home? {
        if (deviceId.isNullOrBlank()) return null
        return load(context).firstOrNull { it.deviceId.equals(deviceId, ignoreCase = true) }
    }

    fun getGatePhotoById(deviceId: String): Int {
        return gatePhotosByDeviceId.entries.firstOrNull {
            it.key.equals(deviceId, ignoreCase = true)
        }?.value ?: 0
    }

    /** Replace the full officer cache with homes from central admin sync. */
    fun replaceAll(context: Context, homes: List<Home>) {
        synchronized(this) {
            val previous = readHomes(context)
            val keepPaths = homes.mapNotNull { it.gateImagePath }.toSet()
            previous.forEach { old ->
                val path = old.gateImagePath ?: return@forEach
                if (path !in keepPaths) {
                    GatePhotoStore.delete(path)
                }
            }
            writeHomes(context, homes)
        }
    }

    fun setLastSyncSuccess(context: Context, atMillis: Long) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_SYNC_AT, atMillis)
            .remove(KEY_LAST_SYNC_ERROR)
            .apply()
    }

    fun setLastSyncError(context: Context, message: String) {
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_SYNC_ERROR, message)
            .apply()
    }

    fun lastSyncAt(context: Context): Long =
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_SYNC_AT, 0L)

    fun lastSyncError(context: Context): String? =
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LAST_SYNC_ERROR, null)

    private fun readHomes(context: Context): List<Home> {
        val raw = context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_HOMES, null)
            ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val obj = array.optJSONObject(index) ?: continue
                    val phone = obj.optString("phone")
                    val deviceId = obj.optString("deviceId")
                    if (phone.isBlank() || deviceId.isBlank()) continue
                    val gatePath = obj.optString("gateImagePath").ifBlank { null }
                    add(
                        Home(
                            deviceId = deviceId,
                            ownerName = obj.optString("ownerName"),
                            phone = phone,
                            lat = obj.optDouble("lat", 0.0),
                            lon = obj.optDouble("lon", 0.0),
                            landmark = obj.optString("landmark"),
                            gateImageRes = getGatePhotoById(deviceId),
                            gateImagePath = gatePath,
                            stationName = obj.optString("stationName"),
                            configVersion = obj.optInt("configVersion", 0),
                            gatePhotoUrl = obj.optString("gatePhotoUrl").ifBlank { null }
                        )
                    )
                }
            }
        } catch (_: JSONException) {
            emptyList()
        }
    }

    private fun writeHomes(context: Context, homes: List<Home>) {
        val array = JSONArray()
        homes.forEach { home ->
            array.put(
                JSONObject()
                    .put("deviceId", home.deviceId)
                    .put("ownerName", home.ownerName)
                    .put("phone", home.phone)
                    .put("lat", home.lat)
                    .put("lon", home.lon)
                    .put("landmark", home.landmark)
                    .put("gateImagePath", home.gateImagePath.orEmpty())
                    .put("stationName", home.stationName)
                    .put("configVersion", home.configVersion)
                    .put("gatePhotoUrl", home.gatePhotoUrl.orEmpty())
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_HOMES, array.toString())
            .commit()
    }
}
