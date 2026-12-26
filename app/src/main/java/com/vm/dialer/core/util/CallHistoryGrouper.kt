package com.vm.dialer.core.util

import com.vm.dialer.core.model.CallLogEntry
import com.vm.dialer.core.model.GroupedCallLogItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Pure Kotlin utility for grouping consecutive call log entries from the same
 * normalized number within the same calendar day bucket (Today / Yesterday / DD/MM/YYYY).
 */
object CallHistoryGrouper {

    private val DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    fun dateHeaderKey(
        timestampMillis: Long,
        zoneId: ZoneId = ZoneId.of("Asia/Kolkata"),
        today: LocalDate = LocalDate.now(zoneId)
    ): String {
        val entryDate = Instant.ofEpochMilli(timestampMillis).atZone(zoneId).toLocalDate()
        return when (entryDate) {
            today -> "TODAY"
            today.minusDays(1) -> "YESTERDAY"
            else -> entryDate.format(DATE_FORMATTER)
        }
    }

    /**
     * Expects [entries] sorted descending by timestamp (newest first).
     * Groups consecutive calls sharing the same canonical phone number and date header.
     */
    fun groupConsecutive(
        entries: List<CallLogEntry>,
        zoneId: ZoneId = ZoneId.of("Asia/Kolkata"),
        today: LocalDate = LocalDate.now(zoneId)
    ): List<GroupedCallLogItem> {
        if (entries.isEmpty()) return emptyList()

        val result = mutableListOf<GroupedCallLogItem>()
        var currentPrimary = entries.first()
        var currentIds = mutableListOf(currentPrimary.id)
        var currentHeader = dateHeaderKey(currentPrimary.timestamp, zoneId, today)
        var currentKey = currentPrimary.normalizedNumber.ifEmpty { currentPrimary.number }

        for (i in 1 until entries.size) {
            val next = entries[i]
            val nextHeader = dateHeaderKey(next.timestamp, zoneId, today)
            val nextKey = next.normalizedNumber.ifEmpty { next.number }

            val canGroup = nextHeader == currentHeader &&
                nextKey.isNotEmpty() &&
                nextKey == currentKey

            if (canGroup) {
                currentIds.add(next.id)
            } else {
                result.add(
                    GroupedCallLogItem(
                        primaryEntry = currentPrimary,
                        groupedIds = currentIds.toList(),
                        count = currentIds.size,
                        dateHeaderKey = currentHeader
                    )
                )
                currentPrimary = next
                currentIds = mutableListOf(next.id)
                currentHeader = nextHeader
                currentKey = nextKey
            }
        }

        result.add(
            GroupedCallLogItem(
                primaryEntry = currentPrimary,
                groupedIds = currentIds.toList(),
                count = currentIds.size,
                dateHeaderKey = currentHeader
            )
        )
        return result
    }
}
