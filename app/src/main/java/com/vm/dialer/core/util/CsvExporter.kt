package com.vm.dialer.core.util

import com.vm.dialer.core.model.CallLogEntry
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Exports active call log entries to RFC 4180 UTF-8 CSV.
 */
object CsvExporter {

    private val DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    private val TIME_FMT = DateTimeFormatter.ofPattern("hh:mm:ss a")

    fun escapeField(value: String?): String {
        if (value == null) return ""
        val needsQuotes = value.contains(',') || value.contains('"') ||
            value.contains('\n') || value.contains('\r')
        return if (needsQuotes) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    fun buildCallLogCsv(
        entries: List<CallLogEntry>,
        zoneId: ZoneId = ZoneId.of("Asia/Kolkata")
    ): String {
        val sb = StringBuilder()
        // UTF-8 BOM so Excel/Sheets opens Devanagari names cleanly
        sb.append('\uFEFF')
        sb.append("Name,Number,Type,Date,Time,DurationSeconds,SIM\n")
        for (entry in entries) {
            val zdt = Instant.ofEpochMilli(entry.timestamp).atZone(zoneId)
            val dateStr = zdt.toLocalDate().format(DATE_FMT)
            val timeStr = zdt.toLocalTime().format(TIME_FMT)
            sb.append(escapeField(entry.cachedName.orEmpty())).append(',')
            sb.append(escapeField(entry.number)).append(',')
            sb.append(escapeField(entry.callType.name)).append(',')
            sb.append(escapeField(dateStr)).append(',')
            sb.append(escapeField(timeStr)).append(',')
            sb.append(entry.durationSeconds).append(',')
            sb.append(escapeField(entry.simLabel.orEmpty()))
            sb.append('\n')
        }
        return sb.toString()
    }
}
