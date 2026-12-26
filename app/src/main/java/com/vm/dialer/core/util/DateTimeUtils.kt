package com.vm.dialer.core.util

import android.content.Context
import android.text.format.DateFormat
import com.vm.dialer.R
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object DateTimeUtils {

    private val DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    private val TIME_12H_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH)
    private val TIME_24H_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

    fun defaultZoneId(): ZoneId {
        return runCatching { ZoneId.systemDefault() }.getOrElse { ZoneId.of("Asia/Kolkata") }
    }

    fun formatDate(timestampMillis: Long, zoneId: ZoneId = defaultZoneId()): String {
        return Instant.ofEpochMilli(timestampMillis).atZone(zoneId).toLocalDate().format(DATE_FORMATTER)
    }

    fun formatLocalDate(date: LocalDate): String = date.format(DATE_FORMATTER)

    fun formatTime(
        context: Context,
        timestampMillis: Long,
        zoneId: ZoneId = defaultZoneId()
    ): String {
        val is24Hour = DateFormat.is24HourFormat(context)
        val formatter = if (is24Hour) TIME_24H_FORMATTER else TIME_12H_FORMATTER
        return Instant.ofEpochMilli(timestampMillis).atZone(zoneId).toLocalTime().format(formatter)
    }

    fun formatHeaderLabel(context: Context, headerKey: String): String = when (headerKey) {
        "TODAY" -> context.getString(R.string.group_today)
        "YESTERDAY" -> context.getString(R.string.group_yesterday)
        else -> headerKey
    }

    fun formatDuration(context: Context, durationSeconds: Long): String {
        if (durationSeconds <= 0L) return ""
        val hours = durationSeconds / 3600
        val minutes = (durationSeconds % 3600) / 60
        val seconds = durationSeconds % 60
        return when {
            hours > 0 -> context.getString(R.string.call_duration_hr_min, hours, minutes)
            minutes > 0 -> context.getString(R.string.call_duration_min_sec, minutes, seconds)
            else -> context.getString(R.string.call_duration_sec, seconds)
        }
    }

    fun formatCallTimer(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0L)
        val h = safe / 3600
        val m = (safe % 3600) / 60
        val s = safe % 60
        return if (h > 0) {
            String.format(Locale.ENGLISH, "%d:%02d:%02d", h, m, s)
        } else {
            String.format(Locale.ENGLISH, "%02d:%02d", m, s)
        }
    }
}
