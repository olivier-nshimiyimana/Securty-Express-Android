package com.securityexpress.patrol

import android.os.Build
import android.telecom.Call
import android.telecom.CallScreeningService
import android.util.Log

class PatrolCallScreeningService : CallScreeningService() {
    override fun onScreenCall(callDetails: Call.Details) {
        try {
            if (isIncoming(callDetails)) {
                val number = CallNumberResolver.clean(callDetails.handle?.schemeSpecificPart)
                Log.i(TAG, "Screening incoming call: $number")
                IncomingCallHandler.handle(applicationContext, number)
            }
        } finally {
            // Allow the call to continue while the alert opens.
            respondToCall(callDetails, CallResponse.Builder().build())
        }
    }

    private fun isIncoming(callDetails: Call.Details): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return true
        return callDetails.callDirection == Call.Details.DIRECTION_INCOMING
    }

    private companion object {
        const val TAG = "PatrolCallScreening"
    }
}
