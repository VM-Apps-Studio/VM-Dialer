package com.vm.dialer

import com.vm.dialer.core.model.CallLogEntry
import com.vm.dialer.core.model.CallType
import com.vm.dialer.core.util.CallHistoryGrouper
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class CallHistoryGrouperTest {

    private val ist = ZoneId.of("Asia/Kolkata")
    private val today = LocalDate.of(2026, 12, 26)

    private fun ts(date: LocalDate, hour: Int, minute: Int): Long =
        ZonedDateTime.of(date, LocalTime.of(hour, minute), ist).toInstant().toEpochMilli()

    private fun entry(id: Long, norm: String, timestamp: Long, type: CallType = CallType.MISSED) =
        CallLogEntry(
            id = id,
            number = norm,
            normalizedNumber = norm,
            cachedName = null,
            contactLookupKey = null,
            photoUri = null,
            callType = type,
            timestamp = timestamp,
            durationSeconds = 0,
            simAccountId = null,
            simLabel = null
        )

    @Test
    fun groupsConsecutiveCallsSameNumberSameDay() {
        val logs = listOf(
            entry(1, "9876543210", ts(today, 10, 30)),
            entry(2, "9876543210", ts(today, 10, 20)),
            entry(3, "9123456789", ts(today, 9, 0)),
            entry(4, "9876543210", ts(today.minusDays(1), 21, 0)),
            entry(5, "9876543210", ts(today.minusDays(5), 14, 0))
        )

        val grouped = CallHistoryGrouper.groupConsecutive(logs, ist, today)
        assertEquals(4, grouped.size)

        assertEquals(2, grouped[0].count)
        assertEquals("TODAY", grouped[0].dateHeaderKey)
        assertEquals(listOf(1L, 2L), grouped[0].groupedIds)

        assertEquals(1, grouped[1].count)
        assertEquals("TODAY", grouped[1].dateHeaderKey)

        assertEquals("YESTERDAY", grouped[2].dateHeaderKey)
        assertEquals("21/12/2026", grouped[3].dateHeaderKey)
    }
}
