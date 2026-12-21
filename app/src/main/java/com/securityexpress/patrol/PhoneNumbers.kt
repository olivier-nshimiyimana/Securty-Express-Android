package com.securityexpress.patrol

internal object PhoneNumbers {
    /**
     * Matches a local 0… number with the same national number in +243 or +33 form.
     * Returns null when the text has no digits.
     */
    fun normalize(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        var digits = raw.filter { it.isDigit() }.trimStart('0')
        if (digits.isEmpty()) return null
        digits = stripCountryCode(digits, countryCode = "243", nationalLength = 9)
        digits = stripCountryCode(digits, countryCode = "33", nationalLength = 9)
        digits = stripCountryCode(digits, countryCode = "250", nationalLength = 9)
        return digits
    }

    fun matches(a: String?, b: String?): Boolean {
        val left = normalize(a) ?: return false
        val right = normalize(b) ?: return false
        if (left == right) return true
        val suffixLen = minOf(9, left.length, right.length)
        if (suffixLen < 7) return false
        return left.takeLast(suffixLen) == right.takeLast(suffixLen)
    }

    private fun stripCountryCode(digits: String, countryCode: String, nationalLength: Int): String {
        if (digits.length == countryCode.length + nationalLength && digits.startsWith(countryCode)) {
            return digits.removePrefix(countryCode)
        }
        return digits
    }
}
