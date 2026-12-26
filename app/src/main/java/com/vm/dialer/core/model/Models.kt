package com.vm.dialer.core.model

enum class AppLanguage(val code: String) {
    HINDI("hi"),
    ENGLISH("en");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: HINDI
    }
}

enum class ThemeMode(val key: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class AccentColor(val key: String) {
    TEAL("teal"),
    BLUE("blue"),
    GREEN("green"),
    SAFFRON("saffron"),
    PURPLE("purple"),
    ROSE("rose");

    companion object {
        fun fromKey(key: String?): AccentColor =
            entries.firstOrNull { it.key == key } ?: TEAL
    }
}

enum class CallFilter {
    ALL,
    INCOMING,
    OUTGOING,
    MISSED,
    REJECTED
}

enum class CallType(val rawValue: Int) {
    INCOMING(1),
    OUTGOING(2),
    MISSED(3),
    VOICEMAIL(4),
    REJECTED(5),
    BLOCKED(6),
    UNKNOWN(0);

    companion object {
        fun fromProviderType(type: Int): CallType = when (type) {
            1 -> INCOMING
            2 -> OUTGOING
            3 -> MISSED
            4 -> VOICEMAIL
            5 -> REJECTED
            6 -> BLOCKED
            else -> UNKNOWN
        }
    }
}

data class PhoneNumberItem(
    val id: Long = 0L,
    val number: String,
    val normalizedNumber: String,
    val labelType: Int = 2, // TYPE_MOBILE
    val customLabel: String? = null,
    val isDefault: Boolean = false
)

data class EmailItem(
    val address: String,
    val labelType: Int = 1
)

data class ContactSummary(
    val id: Long,
    val lookupKey: String,
    val displayName: String,
    val photoUri: String?,
    val starred: Boolean,
    val timesContacted: Int,
    val primaryNumber: String,
    val numbers: List<PhoneNumberItem> = emptyList(),
    val sortKey: String = displayName.uppercase()
)

data class ContactDetail(
    val id: Long,
    val lookupKey: String,
    val displayName: String,
    val photoUri: String?,
    val starred: Boolean,
    val note: String?,
    val numbers: List<PhoneNumberItem>,
    val emails: List<EmailItem>,
    val preferredSimId: String? = null
)

data class CallLogEntry(
    val id: Long,
    val number: String,
    val normalizedNumber: String,
    val cachedName: String?,
    val contactLookupKey: String?,
    val photoUri: String?,
    val callType: CallType,
    val timestamp: Long,
    val durationSeconds: Long,
    val simAccountId: String?,
    val simLabel: String?,
    val isRead: Boolean = true
)

data class GroupedCallLogItem(
    val primaryEntry: CallLogEntry,
    val groupedIds: List<Long>,
    val count: Int,
    val dateHeaderKey: String // "TODAY", "YESTERDAY", or "DD/MM/YYYY"
)

data class SimAccountInfo(
    val id: String,
    val subscriptionId: Int,
    val slotIndex: Int,
    val displayName: String,
    val carrierName: String,
    val phoneAccountHandleId: String?
)

data class AppSettings(
    val language: AppLanguage = AppLanguage.HINDI,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val amoledBlack: Boolean = false,
    val accentColor: AccentColor = AccentColor.TEAL,
    val dialTonesEnabled: Boolean = true,
    val dialVibrationEnabled: Boolean = true,
    val defaultSimId: String? = null,
    val onboardingCompleted: Boolean = false
)

data class SpeedDialSlot(
    val key: Int,
    val contactLookupKey: String?,
    val number: String,
    val displayName: String? = null
)

data class VcfContactDraft(
    val displayName: String,
    val numbers: List<String>,
    val emails: List<String> = emptyList(),
    val note: String? = null,
    val isPossibleDuplicate: Boolean = false
)

data class BackupPayload(
    val version: Int = 1,
    val exportedAt: Long,
    val settings: AppSettings,
    val speedDials: List<SpeedDialEntryDto>,
    val simPreferences: List<SimPrefDto>
)

data class SpeedDialEntryDto(
    val key: Int,
    val contactLookupKey: String?,
    val number: String
)

data class SimPrefDto(
    val contactLookupKey: String,
    val simId: String
)

data class AccountOption(
    val name: String?,
    val type: String?,
    val displayLabel: String
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val messageRes: Int? = null, val detail: String? = null) : UiState<Nothing>
}
