package com.securityexpress.patrol

import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class OfficerHomesResponse(
    val homes: List<Home>,
    val count: Int,
    val stationCount: Int = 0
)

class OfficerApiException(message: String) : IOException(message)

object OfficerApiClient {
    fun fetchHomes(
        baseUrl: String,
        apiKey: String,
        patrolPhone: String
    ): OfficerHomesResponse {
        val root = baseUrl.trim().trimEnd('/')
        if (root.isBlank()) {
            throw OfficerApiException("Missing OFFICER_API_BASE_URL")
        }
        if (apiKey.isBlank()) {
            throw OfficerApiException("Missing OFFICER_API_KEY")
        }
        if (PhoneNumbers.normalize(patrolPhone) == null) {
            throw OfficerApiException("Missing OFFICER_PATROL_PHONE (must match station P1/P2)")
        }

        val encodedPhone = URLEncoder.encode(patrolPhone.trim(), StandardCharsets.UTF_8.name())
        val url = URL("$root/api/officer/homes?phone=$encodedPhone")
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 20_000
            readTimeout = 30_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("x-officer-api-key", apiKey)
        }

        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream ?: connection.inputStream
            }
            val body = stream?.use { input ->
                BufferedReader(InputStreamReader(input, StandardCharsets.UTF_8)).readText()
            }.orEmpty()

            if (code == 401) throw OfficerApiException("Unauthorized (check OFFICER_API_KEY)")
            if (code == 400) throw OfficerApiException("Patrol phone rejected — set OFFICER_PATROL_PHONE")
            if (code == 429) throw OfficerApiException("Too many requests — try again shortly")
            if (code !in 200..299) {
                throw OfficerApiException("Sync failed (HTTP $code)")
            }

            val json = JSONObject(body)
            val array = json.optJSONArray("homes")
                ?: throw OfficerApiException("Invalid sync response")
            val homes = buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val deviceId = obj.optString("deviceId").trim()
                    val phone = obj.optString("phone").trim()
                    if (deviceId.isBlank() || phone.isBlank()) continue
                    val station = obj.optJSONObject("station")
                    add(
                        Home(
                            deviceId = deviceId,
                            ownerName = obj.optString("ownerName"),
                            phone = phone,
                            lat = obj.optDouble("lat", 0.0),
                            lon = obj.optDouble("lon", 0.0),
                            landmark = obj.optString("landmark"),
                            stationName = station?.optString("name").orEmpty(),
                            configVersion = obj.optInt("configVersion", 0),
                            gatePhotoUrl = obj.optString("gatePhotoUrl").ifBlank { null }
                        )
                    )
                }
            }
            return OfficerHomesResponse(
                homes = homes,
                count = json.optInt("count", homes.size),
                stationCount = json.optInt("stationCount", 0)
            )
        } finally {
            connection.disconnect()
        }
    }
}
