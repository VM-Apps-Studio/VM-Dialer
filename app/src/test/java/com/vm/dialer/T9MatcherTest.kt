package com.vm.dialer

import com.vm.dialer.core.model.ContactSummary
import com.vm.dialer.core.model.PhoneNumberItem
import com.vm.dialer.core.util.T9Matcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class T9MatcherTest {

    private val john = ContactSummary(
        id = 1,
        lookupKey = "john",
        displayName = "John Doe",
        photoUri = null,
        starred = false,
        timesContacted = 5,
        primaryNumber = "+91 9876543210",
        numbers = listOf(PhoneNumberItem(1, "+91 9876543210", "9876543210"))
    )

    private val amit = ContactSummary(
        id = 2,
        lookupKey = "amit",
        displayName = "Amit Verma",
        photoUri = null,
        starred = true,
        timesContacted = 10,
        primaryNumber = "09123456789",
        numbers = listOf(PhoneNumberItem(2, "09123456789", "9123456789"))
    )

    @Test
    fun t9DigitsFindMatchingContact() {
        assertEquals("5646363", T9Matcher.textToT9("John Doe"))
        assertTrue(T9Matcher.matchesContact(john, "5646"))
        assertFalse(T9Matcher.matchesContact(amit, "5646"))
    }

    @Test
    fun partialNumberAndNameSearchWork() {
        assertTrue(T9Matcher.matchesContact(john, "43210"))
        assertTrue(T9Matcher.matchesContact(amit, "verma"))
        assertTrue(T9Matcher.matchesContact(amit, "91234"))
    }

    @Test
    fun filterAndRankPrioritizesPrefixMatches() {
        val ranked = T9Matcher.filterAndRank(listOf(amit, john), "5646")
        assertEquals(1, ranked.size)
        assertEquals("john", ranked.first().lookupKey)
    }
}
