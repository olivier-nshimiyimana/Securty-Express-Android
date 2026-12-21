package com.securityexpress.patrol

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CallLog
import androidx.core.content.ContextCompat

internal object CallNumberResolver {
    fun clean(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        var value = raw.trim()
        if (value.startsWith("tel:", ignoreCase = true)) {
            value = value.substring(4)
        }
        return value.takeIf { it.isNotBlank() }
    }

    fun fromCallLog(context: Context, maxAgeMs: Long = 8_000L): String? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CALL_LOG)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return null
        }
        return try {
            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.TYPE, CallLog.Calls.DATE),
                null,
                null,
                "${CallLog.Calls.DATE} DESC"
            )?.use { cursor ->
                val now = System.currentTimeMillis()
                while (cursor.moveToNext()) {
                    val number = cursor.getString(0)
                    val type = cursor.getInt(1)
                    val date = cursor.getLong(2)
                    if (now - date > maxAgeMs) break
                    if (type == CallLog.Calls.INCOMING_TYPE ||
                        type == CallLog.Calls.MISSED_TYPE ||
                        type == CallLog.Calls.REJECTED_TYPE
                    ) {
                        val cleaned = clean(number)
                        if (!cleaned.isNullOrBlank()) return cleaned
                    }
                }
                null
            }
        } catch (_: SecurityException) {
            null
        } catch (_: Exception) {
            null
        }
    }
}
