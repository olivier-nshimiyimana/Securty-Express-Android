package com.securityexpress.patrol

import java.util.Locale

internal object AlertTypes {
    const val PANIC_CALL = "PANIC CALL (OFFLINE)"
    const val TAMPER_CALL = "TAMPER BREACH (CALL)"
    const val PANIC_SMS = "PANIC SMS"
    const val TAMPER_SMS = "TAMPER BREACH (SMS)"

    private val tamperKeywords = listOf("TAMPER", "SABOTAGE", "EFFRACTION", "BREACH")

    fun forSms(body: String): String {
        val upper = body.uppercase(Locale.ROOT)
        return if (tamperKeywords.any { upper.contains(it) }) TAMPER_SMS else PANIC_SMS
    }
}
