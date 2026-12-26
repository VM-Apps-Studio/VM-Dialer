package com.vm.dialer.core.util

import com.vm.dialer.core.model.ContactDetail
import com.vm.dialer.core.model.VcfContactDraft

/**
 * Lightweight vCard (VCF 3.0) parser and serializer with duplicate detection.
 */
object VcfHelper {

    fun exportToVcf(contacts: List<ContactDetail>): String {
        val sb = StringBuilder()
        for (contact in contacts) {
            sb.append("BEGIN:VCARD\r\n")
            sb.append("VERSION:3.0\r\n")
            val escapedName = escapeVcf(contact.displayName)
            sb.append("FN:").append(escapedName).append("\r\n")
            sb.append("N:").append(escapedName).append(";;;;\r\n")
            for (phone in contact.numbers) {
                val type = when (phone.labelType) {
                    1 -> "HOME"
                    3 -> "WORK"
                    else -> "CELL"
                }
                sb.append("TEL;TYPE=").append(type).append(':').append(phone.number).append("\r\n")
            }
            for (email in contact.emails) {
                sb.append("EMAIL;TYPE=INTERNET:").append(email.address).append("\r\n")
            }
            if (!contact.note.isNullOrBlank()) {
                sb.append("NOTE:").append(escapeVcf(contact.note)).append("\r\n")
            }
            sb.append("END:VCARD\r\n")
        }
        return sb.toString()
    }

    fun parseVcf(
        content: String,
        existingNormalizedNumbers: Set<String>
    ): List<VcfContactDraft> {
        val unfolded = content
            .replace("\r\n ", "")
            .replace("\r\n\t", "")
            .replace("\n ", "")
            .replace("\n\t", "")

        val drafts = mutableListOf<VcfContactDraft>()
        val cards = unfolded.split(Regex("(?i)BEGIN:VCARD"))
        for (card in cards) {
            if (!card.contains("END:VCARD", ignoreCase = true)) continue
            var displayName = ""
            var fallbackName = ""
            val numbers = mutableListOf<String>()
            val emails = mutableListOf<String>()
            var note: String? = null

            val lines = card.lineSequence()
            for (rawLine in lines) {
                val line = rawLine.trim()
                if (line.isEmpty() || !line.contains(':')) continue
                val colonIndex = line.indexOf(':')
                val keyPart = line.substring(0, colonIndex).uppercase()
                val valuePart = unescapeVcf(line.substring(colonIndex + 1).trim())
                if (valuePart.isEmpty()) continue

                val baseKey = keyPart.substringBefore(';')
                when (baseKey) {
                    "FN" -> displayName = valuePart
                    "N" -> {
                        val parts = valuePart.split(';').filter { it.isNotBlank() }
                        if (parts.isNotEmpty()) fallbackName = parts.reversed().joinToString(" ")
                    }
                    "TEL" -> numbers.add(valuePart)
                    "EMAIL" -> emails.add(valuePart)
                    "NOTE" -> note = valuePart
                }
            }

            val finalName = displayName.ifBlank { fallbackName }.ifBlank { numbers.firstOrNull().orEmpty() }
            if (finalName.isBlank() && numbers.isEmpty()) continue

            val isDuplicate = numbers.any {
                val key = PhoneNumberNormalizer.canonicalKey(it)
                key.isNotEmpty() && existingNormalizedNumbers.contains(key)
            }

            drafts.add(
                VcfContactDraft(
                    displayName = finalName,
                    numbers = numbers.distinct(),
                    emails = emails.distinct(),
                    note = note,
                    isPossibleDuplicate = isDuplicate
                )
            )
        }
        return drafts
    }

    private fun escapeVcf(text: String): String =
        text.replace("\\", "\\\\")
            .replace("\n", "\\n")
            .replace(",", "\\,")
            .replace(";", "\\;")

    private fun unescapeVcf(text: String): String =
        text.replace("\\n", "\n")
            .replace("\\,", ",")
            .replace("\\;", ";")
            .replace("\\\\", "\\")
}
