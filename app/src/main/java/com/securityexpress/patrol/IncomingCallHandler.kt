package com.securityexpress.patrol

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log

internal object IncomingCallHandler {
    private const val TAG = "IncomingCallHandler"
    private val mainHandler = Handler(Looper.getMainLooper())

    fun handle(context: Context, rawNumber: String?) {
        val appContext = context.applicationContext
        val cleaned = CallNumberResolver.clean(rawNumber)
        if (!cleaned.isNullOrBlank()) {
            handleResolved(appContext, cleaned)
            return
        }

        val fromLog = CallNumberResolver.fromCallLog(appContext)
        if (!fromLog.isNullOrBlank()) {
            handleResolved(appContext, fromLog)
            return
        }

        Log.i(TAG, "Caller number missing; retrying from call log")
        mainHandler.postDelayed({
            val retry = CallNumberResolver.fromCallLog(appContext) ?: run {
                Log.i(TAG, "Still no caller number after retry")
                return@postDelayed
            }
            handleResolved(appContext, retry)
        }, 900L)
    }

    private fun handleResolved(context: Context, rawNumber: String) {
        val home = HomeDirectory.findByPhone(context, rawNumber)
        if (home == null) {
            Log.i(TAG, "No registered home for caller $rawNumber")
            return
        }
        val alertType = when (RingTracker.onRing(context, rawNumber)) {
            RingDecision.Tamper -> AlertTypes.TAMPER_CALL
            RingDecision.Panic -> AlertTypes.PANIC_CALL
            RingDecision.Duplicate, RingDecision.Ignored -> {
                Log.i(TAG, "Duplicate ring ignored for ${home.deviceId}")
                return
            }
        }
        Log.i(TAG, "$alertType for ${home.deviceId} from $rawNumber")
        AlertLauncher.launch(
            context = context,
            alertType = alertType,
            deviceId = home.deviceId,
            owner = home.ownerName,
            lat = home.lat,
            lon = home.lon,
            landmark = home.landmark
        )
    }
}
