package com.securityexpress.patrol

import java.util.Locale
import java.util.regex.Pattern

internal object AlertSmsParser {
    private val alertPattern = Pattern.compile(
        """ALERT[#:\s_-]*([A-Za-z0-9][A-Za-z0-9_-]*)""",
        Pattern.CASE_INSENSITIVE
    )

    fun extractDeviceId(body: String): String? {
        val matcher = alertPattern.matcher(body)
        if (!matcher.find()) return null
        return matcher.group(1)?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun alertType(body: String): String {
        val upper = body.uppercase(Locale.ROOT)
        val isTamper = listOf("TAMPER", "SABOTAGE", "EFFRACTION", "BREACH")
            .any { upper.contains(it) }
        return if (isTamper) AlertTypes.TAMPER_SMS else AlertTypes.PANIC_SMS
    }
}
