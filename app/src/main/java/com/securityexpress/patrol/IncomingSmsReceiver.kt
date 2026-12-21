package com.securityexpress.patrol

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.SmsMessage
import android.util.Log

class IncomingSmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != SMS_RECEIVED) return
        val pending = goAsync()
        try {
            val messages = readMessages(intent)
            val sender = messages.firstOrNull()?.displayOriginatingAddress
            val body = messages.joinToString(separator = "") { it.messageBody.orEmpty() }
            if (body.isBlank() && sender.isNullOrBlank()) return

            val deviceIdFromSms = AlertSmsParser.extractDeviceId(body)
            val home = HomeDirectory.findByDeviceId(context, deviceIdFromSms)
                ?: HomeDirectory.findByPhone(context, sender)
            if (home == null) {
                Log.i(TAG, "No registered home for SMS sender/device")
                return
            }

            val alertType = AlertSmsParser.alertType(body)
            Log.i(TAG, "$alertType for ${home.deviceId}")
            AlertLauncher.launch(
                context = context.applicationContext,
                alertType = alertType,
                deviceId = home.deviceId,
                owner = home.ownerName,
                lat = home.lat,
                lon = home.lon,
                landmark = home.landmark
            )
        } finally {
            pending.finish()
        }
    }

    private fun readMessages(intent: Intent): List<SmsMessage> {
        val bundle = intent.extras ?: return emptyList()
        @Suppress("DEPRECATION")
        val pdus = bundle.get("pdus") as? Array<*> ?: return emptyList()
        val format = bundle.getString("format")
        if (format == null) return emptyList()
        return pdus.mapNotNull { pdu ->
            val bytes = pdu as? ByteArray ?: return@mapNotNull null
            SmsMessage.createFromPdu(bytes, format)
        }
    }

    private companion object {
        const val TAG = "IncomingSmsReceiver"
        const val SMS_RECEIVED = "android.provider.Telephony.SMS_RECEIVED"
    }
}
