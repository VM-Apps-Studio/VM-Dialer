package com.vm.dialer.core.util

/**
 * Normalizes Indian and international phone numbers so +91, 0-prefixed,
 * and plain 10-digit representations match consistently.
 */
object PhoneNumberNormalizer {

    private val NON_DIALABLE_REGEX = Regex("[^0-9+*#]")
    private val NON_DIGIT_REGEX = Regex("[^0-9]")

    /**
     * Strips formatting characters (spaces, hyphens, parentheses) while keeping
     * dialable characters (+, *, #, digits).
     */
    fun stripFormatting(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw.trim().replace(NON_DIALABLE_REGEX, "")
    }

    /**
     * Returns canonical matching key for Indian phone numbers:
     * - "+91 98765-43210" -> "9876543210"
     * - "00919876543210"  -> "9876543210"
     * - "919876543210"    -> "9876543210"
     * - "09876543210"     -> "9876543210"
     * - "9876543210"      -> "9876543210"
     * - Short codes / USSD / landline keep digits safely without breaking.
     */
    fun canonicalKey(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val trimmed = raw.trim()
        if (trimmed.startsWith("*") || trimmed.startsWith("#")) {
            return stripFormatting(trimmed)
        }
        val digits = trimmed.replace(NON_DIGIT_REGEX, "")
        if (digits.isEmpty()) return ""

        return when {
            digits.length == 10 -> digits
            digits.length == 11 && digits.startsWith("0") -> digits.substring(1)
            digits.length == 12 && digits.startsWith("91") -> digits.substring(2)
            digits.length == 13 && digits.startsWith("091") -> digits.substring(3)
            digits.length == 14 && digits.startsWith("0091") -> digits.substring(4)
            digits.length > 10 && digits.startsWith("91") && digits.length <= 13 -> digits.takeLast(10)
            else -> digits
        }
    }

    /**
     * Returns true when two phone number strings represent the same subscriber number.
     */
    fun numbersMatch(a: String?, b: String?): Boolean {
        val keyA = canonicalKey(a)
        val keyB = canonicalKey(b)
        if (keyA.isEmpty() || keyB.isEmpty()) return false
        return keyA == keyB
    }

    /**
     * Checks whether [candidate] contains [query] using digits-only / canonical matching.
     */
    fun containsPartial(candidate: String?, query: String?): Boolean {
        if (candidate.isNullOrBlank() || query.isNullOrBlank()) return false
        val strippedCandidate = stripFormatting(candidate)
        val strippedQuery = stripFormatting(query)
        if (strippedQuery.isEmpty()) return false
        if (strippedCandidate.contains(strippedQuery, ignoreCase = true)) return true
        val canonCandidate = canonicalKey(candidate)
        val canonQuery = canonicalKey(query)
        return canonQuery.isNotEmpty() && canonCandidate.contains(canonQuery)
    }

    /**
     * Formats a number into a clean tel: URI safely encoding * and # for USSD codes.
     */
    fun buildTelUriString(raw: String): String {
        val dialable = stripFormatting(raw)
        val encoded = dialable
            .replace("#", "%23")
            .replace("*", "%2A")
        return "tel:$encoded"
    }

    /**
     * Returns true if the number is a known Indian/global emergency number.
     */
    fun isEmergencyNumber(raw: String?): Boolean {
        val digits = raw?.replace(NON_DIGIT_REGEX, "").orEmpty()
        return digits in setOf("112", "100", "101", "102", "108", "911", "999", "1098", "181")
    }

    /**
     * Returns true for USSD strings like *123# or *#06#.
     */
    fun isUssdCode(raw: String?): Boolean {
        val dialable = stripFormatting(raw)
        return dialable.contains("#") && (dialable.startsWith("*") || dialable.startsWith("#"))
    }
}
