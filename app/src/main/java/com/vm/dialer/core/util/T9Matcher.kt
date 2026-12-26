package com.vm.dialer.core.util

import com.vm.dialer.core.model.ContactSummary

/**
 * Derived T9 indexing and matching utility (never persisted in Room).
 * Supports exact/partial T9 name matching (e.g., "5646" -> "John"),
 * name substring search, and partial phone number matching.
 */
object T9Matcher {

    fun charToDigit(ch: Char): Char? = when (ch.lowercaseChar()) {
        'a', 'b', 'c' -> '2'
        'd', 'e', 'f' -> '3'
        'g', 'h', 'i' -> '4'
        'j', 'k', 'l' -> '5'
        'm', 'n', 'o' -> '6'
        'p', 'q', 'r', 's' -> '7'
        't', 'u', 'v' -> '8'
        'w', 'x', 'y', 'z' -> '9'
        '0', '1', '2', '3', '4', '5', '6', '7', '8', '9' -> ch
        else -> null
    }

    fun textToT9(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            val mapped = charToDigit(ch)
            if (mapped != null) sb.append(mapped)
        }
        return sb.toString()
    }

    fun initialsToT9(name: String): String {
        return name.split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .mapNotNull { charToDigit(it.first()) }
            .joinToString("")
    }

    fun matchesContact(contact: ContactSummary, rawQuery: String): Boolean {
        val query = rawQuery.trim()
        if (query.isEmpty()) return true

        // Direct case-insensitive name match (works for Hindi Devanagari + English)
        if (contact.displayName.contains(query, ignoreCase = true)) return true

        // Check if query is numeric / dialable for T9 or partial number search
        val digitsOnly = query.filter { it.isDigit() }
        if (digitsOnly.isNotEmpty() && query.all { it.isDigit() || it in "+*# -()" }) {
            val nameT9 = textToT9(contact.displayName)
            if (nameT9.contains(digitsOnly)) return true

            val initialsT9 = initialsToT9(contact.displayName)
            if (initialsT9.startsWith(digitsOnly)) return true

            if (PhoneNumberNormalizer.containsPartial(contact.primaryNumber, query)) return true
            if (contact.numbers.any { PhoneNumberNormalizer.containsPartial(it.number, query) }) {
                return true
            }
        }

        // Fallback partial text match on phone numbers
        if (contact.numbers.any { it.number.contains(query, ignoreCase = true) }) return true

        return false
    }

    fun filterAndRank(contacts: List<ContactSummary>, rawQuery: String): List<ContactSummary> {
        val query = rawQuery.trim()
        if (query.isEmpty()) return contacts

        val digitsOnly = query.filter { it.isDigit() }
        return contacts
            .filter { matchesContact(it, query) }
            .sortedBy { contact ->
                when {
                    contact.displayName.startsWith(query, ignoreCase = true) -> 0
                    digitsOnly.isNotEmpty() && textToT9(contact.displayName).startsWith(digitsOnly) -> 1
                    digitsOnly.isNotEmpty() && PhoneNumberNormalizer.canonicalKey(contact.primaryNumber).startsWith(digitsOnly) -> 2
                    contact.displayName.contains(query, ignoreCase = true) -> 3
                    else -> 4
                }
            }
    }
}
