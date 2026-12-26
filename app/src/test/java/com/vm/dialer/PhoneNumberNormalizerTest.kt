package com.vm.dialer

import com.vm.dialer.core.util.PhoneNumberNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneNumberNormalizerTest {

    @Test
    fun indianFormsNormalizeToSameTenDigitKey() {
        val plain = "9876543210"
        val zeroPrefixed = "09876543210"
        val plus91 = "+91 98765-43210"
        val doubleZero91 = "00919876543210"
        val raw91 = "919876543210"

        assertEquals("9876543210", PhoneNumberNormalizer.canonicalKey(plain))
        assertEquals("9876543210", PhoneNumberNormalizer.canonicalKey(zeroPrefixed))
        assertEquals("9876543210", PhoneNumberNormalizer.canonicalKey(plus91))
        assertEquals("9876543210", PhoneNumberNormalizer.canonicalKey(doubleZero91))
        assertEquals("9876543210", PhoneNumberNormalizer.canonicalKey(raw91))

        assertTrue(PhoneNumberNormalizer.numbersMatch(plus91, zeroPrefixed))
        assertTrue(PhoneNumberNormalizer.numbersMatch(plain, doubleZero91))
        assertFalse(PhoneNumberNormalizer.numbersMatch(plain, "9876543211"))
    }

    @Test
    fun ussdEncodingEncodesStarAndHash() {
        assertEquals("tel:%2A123%23", PhoneNumberNormalizer.buildTelUriString("*123#"))
        assertEquals("tel:%2A%2306%23", PhoneNumberNormalizer.buildTelUriString("*#06#"))
        assertTrue(PhoneNumberNormalizer.isUssdCode("*123#"))
        assertFalse(PhoneNumberNormalizer.isUssdCode("9876543210"))
    }

    @Test
    fun emergencyNumbersDetectedCorrectly() {
        assertTrue(PhoneNumberNormalizer.isEmergencyNumber("112"))
        assertTrue(PhoneNumberNormalizer.isEmergencyNumber("100"))
        assertTrue(PhoneNumberNormalizer.isEmergencyNumber("108"))
        assertFalse(PhoneNumberNormalizer.isEmergencyNumber("9876543210"))
    }

    @Test
    fun partialSearchMatchesSubstrings() {
        assertTrue(PhoneNumberNormalizer.containsPartial("+91 98765 43210", "43210"))
        assertTrue(PhoneNumberNormalizer.containsPartial("09876543210", "98765"))
        assertFalse(PhoneNumberNormalizer.containsPartial("9876543210", "11111"))
    }
}
