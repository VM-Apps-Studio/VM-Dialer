package com.vm.dialer

import com.vm.dialer.core.model.AccentColor
import com.vm.dialer.core.model.AppLanguage
import com.vm.dialer.core.model.AppSettings
import com.vm.dialer.core.model.BackupPayload
import com.vm.dialer.core.model.CallLogEntry
import com.vm.dialer.core.model.CallType
import com.vm.dialer.core.model.ContactDetail
import com.vm.dialer.core.model.PhoneNumberItem
import com.vm.dialer.core.model.SimPrefDto
import com.vm.dialer.core.model.SpeedDialEntryDto
import com.vm.dialer.core.model.ThemeMode
import com.vm.dialer.core.util.BackupManager
import com.vm.dialer.core.util.CsvExporter
import com.vm.dialer.core.util.VcfHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupAndCsvTest {

    @Test
    fun backupRoundTripAndValidation() {
        val payload = BackupPayload(
            version = 1,
            exportedAt = 1766770000000L,
            settings = AppSettings(
                language = AppLanguage.ENGLISH,
                themeMode = ThemeMode.DARK,
                amoledBlack = true,
                accentColor = AccentColor.SAFFRON,
                dialTonesEnabled = false,
                dialVibrationEnabled = true,
                defaultSimId = "2",
                onboardingCompleted = true
            ),
            speedDials = listOf(SpeedDialEntryDto(2, "lk1", "9876543210")),
            simPreferences = listOf(SimPrefDto("lk1", "2"))
        )

        val json = BackupManager.serialize(payload)
        val parsed = BackupManager.parseAndValidate(json)
        assertTrue(parsed.isSuccess)
        val restored = parsed.getOrThrow()
        assertEquals(AppLanguage.ENGLISH, restored.settings.language)
        assertEquals(AccentColor.SAFFRON, restored.settings.accentColor)
        assertEquals(1, restored.speedDials.size)
        assertEquals(1, restored.simPreferences.size)

        assertTrue(BackupManager.parseAndValidate("{invalid json").isFailure)
        assertTrue(BackupManager.parseAndValidate("{\"format\":\"other\",\"version\":1}").isFailure)
    }

    @Test
    fun csvExportIncludesBomAndEscapesCommas() {
        val entry = CallLogEntry(
            id = 1,
            number = "+919876543210",
            normalizedNumber = "9876543210",
            cachedName = "Sharma, Rahul",
            contactLookupKey = null,
            photoUri = null,
            callType = CallType.INCOMING,
            timestamp = 1766770000000L,
            durationSeconds = 65,
            simAccountId = "1",
            simLabel = "Jio"
        )
        val csv = CsvExporter.buildCallLogCsv(listOf(entry))
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("\"Sharma, Rahul\""))
        assertTrue(csv.contains("INCOMING"))
    }

    @Test
    fun vcfExportAndImportDetectsDuplicates() {
        val contact = ContactDetail(
            id = 1,
            lookupKey = "lk",
            displayName = "Ravi Kumar",
            photoUri = null,
            starred = false,
            note = "Office",
            numbers = listOf(PhoneNumberItem(1, "+919876543210", "9876543210")),
            emails = emptyList()
        )
        val vcf = VcfHelper.exportToVcf(listOf(contact))
        val parsed = VcfHelper.parseVcf(vcf, setOf("9876543210"))
        assertEquals(1, parsed.size)
        assertEquals("Ravi Kumar", parsed.first().displayName)
        assertTrue(parsed.first().isPossibleDuplicate)
    }
}
