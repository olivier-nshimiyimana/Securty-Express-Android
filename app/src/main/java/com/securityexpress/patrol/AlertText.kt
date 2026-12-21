package com.securityexpress.patrol

import android.content.Context

internal fun Context.alertTypeLabel(code: String): String {
    val resId = when (code) {
        AlertTypes.TAMPER_CALL -> R.string.alert_tamper_call
        AlertTypes.PANIC_CALL -> R.string.alert_panic_call
        AlertTypes.TAMPER_SMS -> R.string.alert_tamper_sms
        AlertTypes.PANIC_SMS -> R.string.alert_panic_sms
        else -> return code
    }
    return getString(resId)
}
