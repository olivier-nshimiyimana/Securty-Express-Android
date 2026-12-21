package com.securityexpress.patrol

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object GatePhotoStore {
    private const val DIR = "gates"

    fun saveFromUri(context: Context, deviceId: String, uri: Uri): String? {
        return try {
            val target = targetFile(context, deviceId)
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            target.absolutePath
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    /** Download a remote gate photo into app-private storage for offline alerts. */
    fun saveFromUrl(context: Context, deviceId: String, rawUrl: String): String? {
        val absolute = resolveUrl(rawUrl) ?: return null
        return try {
            val connection = (URL(absolute).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 20_000
                readTimeout = 30_000
                instanceFollowRedirects = true
            }
            try {
                if (connection.responseCode !in 200..299) return null
                val target = targetFile(context, deviceId)
                connection.inputStream.use { input ->
                    target.outputStream().use { output -> input.copyTo(output) }
                }
                target.absolutePath
            } finally {
                connection.disconnect()
            }
        } catch (_: Exception) {
            null
        }
    }

    fun delete(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).takeIf { it.exists() }?.delete() }
    }

    fun exists(path: String?): Boolean =
        !path.isNullOrBlank() && File(path).isFile

    private fun targetFile(context: Context, deviceId: String): File {
        val dir = File(context.filesDir, DIR).apply { mkdirs() }
        return File(dir, "${sanitize(deviceId)}.jpg")
    }

    private fun resolveUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return trimmed
        val base = BuildConfig.OFFICER_API_BASE_URL.trim().trimEnd('/')
        if (base.isEmpty()) return null
        return if (trimmed.startsWith("/")) "$base$trimmed" else "$base/$trimmed"
    }

    private fun sanitize(deviceId: String): String =
        deviceId.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "gate" }
}
