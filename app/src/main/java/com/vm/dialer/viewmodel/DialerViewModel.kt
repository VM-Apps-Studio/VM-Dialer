package com.vm.dialer.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.vm.dialer.VmDialerApp
import com.vm.dialer.core.model.AppSettings
import com.vm.dialer.core.model.CallFilter
import com.vm.dialer.core.model.CallLogEntry
import com.vm.dialer.core.model.CallType
import com.vm.dialer.core.model.ContactSummary
import com.vm.dialer.core.model.GroupedCallLogItem
import com.vm.dialer.core.model.SimAccountInfo
import com.vm.dialer.core.model.SpeedDialSlot
import com.vm.dialer.core.util.CallHistoryGrouper
import com.vm.dialer.core.util.DateTimeUtils
import com.vm.dialer.core.util.PermissionHelper
import com.vm.dialer.core.util.PermissionStatus
import com.vm.dialer.core.util.PhoneNumberNormalizer
import com.vm.dialer.core.util.SimHelper
import com.vm.dialer.core.util.T9Matcher
import com.vm.dialer.data.db.ContactSimPreferenceEntity
import com.vm.dialer.data.db.SpeedDialEntity
import com.vm.dialer.telecom.CallNotificationManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate

class DialerViewModel(application: Application) : AndroidViewModel(application) {

    val repository = (application as VmDialerApp).repository
    private val appContext: Context = application.applicationContext

    val settings: StateFlow<AppSettings> = repository.settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    private val _permissionStatus = MutableStateFlow(PermissionHelper.getStatus(appContext))
    val permissionStatus: StateFlow<PermissionStatus> = _permissionStatus.asStateFlow()

    private val _activeSims = MutableStateFlow<List<SimAccountInfo>>(emptyList())
    val activeSims: StateFlow<List<SimAccountInfo>> = _activeSims.asStateFlow()

    // Contacts state
    private val _contactsLoading = MutableStateFlow(true)
    val contactsLoading: StateFlow<Boolean> = _contactsLoading.asStateFlow()

    private val _contacts = MutableStateFlow<List<ContactSummary>>(emptyList())
    val contacts: StateFlow<List<ContactSummary>> = _contacts.asStateFlow()

    private val _contactsSearchQuery = MutableStateFlow("")
    val contactsSearchQuery: StateFlow<String> = _contactsSearchQuery.asStateFlow()

    val filteredContacts: StateFlow<List<ContactSummary>> = combine(
        _contacts,
        _contactsSearchQuery
    ) { list, query ->
        if (query.isBlank()) list else T9Matcher.filterAndRank(list, query)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val favouriteContacts: StateFlow<List<ContactSummary>> = combine(_contacts, _contactsSearchQuery) { list, _ ->
        list.filter { it.starred }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val frequentContacts: StateFlow<List<ContactSummary>> = combine(_contacts, _contactsSearchQuery) { list, _ ->
        list.filter { it.timesContacted > 0 }
            .sortedByDescending { it.timesContacted }
            .take(10)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Dial pad T9 state
    private val _dialQuery = MutableStateFlow("")
    val dialQuery: StateFlow<String> = _dialQuery.asStateFlow()

    val t9Suggestions: StateFlow<List<ContactSummary>> = combine(_contacts, _dialQuery) { list, q ->
        if (q.isBlank()) emptyList() else T9Matcher.filterAndRank(list, q).take(30)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Call logs state
    private val _recentsLoading = MutableStateFlow(true)
    val recentsLoading: StateFlow<Boolean> = _recentsLoading.asStateFlow()

    private val _allCallLogs = MutableStateFlow<List<CallLogEntry>>(emptyList())
    val allCallLogs: StateFlow<List<CallLogEntry>> = _allCallLogs.asStateFlow()

    private val _callFilter = MutableStateFlow(CallFilter.ALL)
    val callFilter: StateFlow<CallFilter> = _callFilter.asStateFlow()

    private val _recentsSearchQuery = MutableStateFlow("")
    val recentsSearchQuery: StateFlow<String> = _recentsSearchQuery.asStateFlow()

    private val _dateFrom = MutableStateFlow<LocalDate?>(null)
    val dateFrom: StateFlow<LocalDate?> = _dateFrom.asStateFlow()

    private val _dateTo = MutableStateFlow<LocalDate?>(null)
    val dateTo: StateFlow<LocalDate?> = _dateTo.asStateFlow()

    private val _unreadMissedCount = MutableStateFlow(0)
    val unreadMissedCount: StateFlow<Int> = _unreadMissedCount.asStateFlow()

    // Filtered flat entries (used directly by CSV export so export matches screen)
    val filteredCallLogs: StateFlow<List<CallLogEntry>> = combine(
        _allCallLogs,
        _callFilter,
        _recentsSearchQuery,
        _dateFrom,
        _dateTo
    ) { entries, filter, query, from, to ->
        val zone = DateTimeUtils.defaultZoneId()
        entries.filter { entry ->
            val typeOk = when (filter) {
                CallFilter.ALL -> true
                CallFilter.INCOMING -> entry.callType == CallType.INCOMING
                CallFilter.OUTGOING -> entry.callType == CallType.OUTGOING
                CallFilter.MISSED -> entry.callType == CallType.MISSED
                CallFilter.REJECTED -> entry.callType == CallType.REJECTED
            }
            if (!typeOk) return@filter false

            if (from != null || to != null) {
                val entryDate = Instant.ofEpochMilli(entry.timestamp).atZone(zone).toLocalDate()
                if (from != null && entryDate.isBefore(from)) return@filter false
                if (to != null && entryDate.isAfter(to)) return@filter false
            }

            if (query.isBlank()) return@filter true
            val q = query.trim()
            val name = entry.cachedName.orEmpty()
            name.contains(q, ignoreCase = true) ||
                PhoneNumberNormalizer.containsPartial(entry.number, q) ||
                (q.all { it.isDigit() } && T9Matcher.textToT9(name).contains(q))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val groupedCallLogs: StateFlow<List<GroupedCallLogItem>> = combine(
        filteredCallLogs,
        _callFilter
    ) { entries, _ ->
        val zone = DateTimeUtils.defaultZoneId()
        CallHistoryGrouper.groupConsecutive(entries, zone, LocalDate.now(zone))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Room: Speed Dial & SIM preferences
    val speedDials: StateFlow<List<SpeedDialSlot>> = combine(
        repository.speedDialDao.observeAll(),
        _contacts
    ) { entities, contactList ->
        val byLookup = contactList.associateBy { it.lookupKey }
        (2..9).map { key ->
            val entity = entities.firstOrNull { it.key == key }
            val matchedName = entity?.contactLookupKey?.let { byLookup[it]?.displayName }
            SpeedDialSlot(
                key = key,
                contactLookupKey = entity?.contactLookupKey,
                number = entity?.number.orEmpty(),
                displayName = matchedName
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), (2..9).map { SpeedDialSlot(it, null, "") })

    val simPreferences: StateFlow<Map<String, String>> = repository.simPreferenceDao.observeAll()
        .combine(_activeSims) { prefs, _ ->
            prefs.associate { it.contactLookupKey to it.simId }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // Pending Dual SIM chooser dialog
    private val _pendingCallRequest = MutableStateFlow<PendingCallRequest?>(null)
    val pendingCallRequest: StateFlow<PendingCallRequest?> = _pendingCallRequest.asStateFlow()

    data class PendingCallRequest(
        val number: String,
        val contactLookupKey: String? = null
    )

    init {
        refreshPermissionsAndSims()
        observeContactsAndCallLog()
    }

    fun refreshPermissionsAndSims() {
        _permissionStatus.value = PermissionHelper.getStatus(appContext)
        _activeSims.value = SimHelper.getActiveSims(appContext)
    }

    private fun observeContactsAndCallLog() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.contactsRepository.observeChanges().collectLatest {
                refreshContactsInternal()
                refreshCallLogsInternal()
            }
        }
        viewModelScope.launch(Dispatchers.IO) {
            repository.callLogRepository.observeChanges().collectLatest {
                refreshCallLogsInternal()
            }
        }
    }

    fun refreshAll() {
        refreshPermissionsAndSims()
        viewModelScope.launch(Dispatchers.IO) {
            refreshContactsInternal()
            refreshCallLogsInternal()
        }
    }

    private suspend fun refreshContactsInternal() {
        if (!repository.contactsRepository.hasReadPermission()) {
            _contacts.value = emptyList()
            _contactsLoading.value = false
            return
        }
        _contacts.value = repository.contactsRepository.loadAllContacts()
        _contactsLoading.value = false
    }

    private suspend fun refreshCallLogsInternal() {
        if (!repository.callLogRepository.hasReadPermission()) {
            _allCallLogs.value = emptyList()
            _unreadMissedCount.value = 0
            _recentsLoading.value = false
            return
        }
        val byNorm = HashMap<String, ContactSummary>()
        for (c in _contacts.value) {
            for (n in c.numbers) {
                if (n.normalizedNumber.isNotEmpty() && !byNorm.containsKey(n.normalizedNumber)) {
                    byNorm[n.normalizedNumber] = c
                }
            }
        }
        _allCallLogs.value = repository.callLogRepository.loadCallLogs(byNorm, _activeSims.value)
        _unreadMissedCount.value = repository.callLogRepository.getUnreadMissedCount()
        _recentsLoading.value = false
    }

    // Dial Pad actions
    fun setDialQuery(q: String) {
        _dialQuery.value = q
    }

    fun setContactsSearchQuery(q: String) {
        _contactsSearchQuery.value = q
    }

    fun setRecentsSearchQuery(q: String) {
        _recentsSearchQuery.value = q
    }

    fun setCallFilter(filter: CallFilter) {
        _callFilter.value = filter
    }

    fun setDateRange(from: LocalDate?, to: LocalDate?) {
        _dateFrom.value = from
        _dateTo.value = to
    }

    fun markMissedCallsRead() {
        viewModelScope.launch(Dispatchers.IO) {
            if (repository.callLogRepository.markMissedCallsAsRead()) {
                _unreadMissedCount.value = 0
                CallNotificationManager.cancelMissedNotification(appContext)
            }
        }
    }

    fun requestCall(
        rawNumber: String,
        contactLookupKey: String? = null,
        explicitSimId: String? = null,
        onError: (() -> Unit)? = null
    ) {
        val number = PhoneNumberNormalizer.stripFormatting(rawNumber)
        if (number.isEmpty()) return

        if (PhoneNumberNormalizer.isEmergencyNumber(number)) {
            val ok = repository.placeCall(number, null)
            if (!ok) onError?.invoke()
            return
        }

        val sims = _activeSims.value
        val preferredForContact = contactLookupKey?.let { simPreferences.value[it] }
        val chosenSim = explicitSimId ?: preferredForContact ?: settings.value.defaultSimId

        // Single SIM or explicit/remembered SIM: call directly with zero prompt
        if (sims.size <= 1 || !chosenSim.isNullOrBlank()) {
            val ok = repository.placeCall(number, chosenSim ?: sims.firstOrNull()?.id)
            if (!ok) onError?.invoke()
        } else {
            // Dual SIM with "ask every time": show chooser dialog
            _pendingCallRequest.value = PendingCallRequest(number, contactLookupKey)
        }
    }

    fun confirmSimAndCall(simId: String, rememberForContact: Boolean, onError: (() -> Unit)? = null) {
        val req = _pendingCallRequest.value ?: return
        _pendingCallRequest.value = null
        if (rememberForContact && !req.contactLookupKey.isNullOrBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                repository.simPreferenceDao.upsert(
                    ContactSimPreferenceEntity(req.contactLookupKey, simId)
                )
            }
        }
        val ok = repository.placeCall(req.number, simId)
        if (!ok) onError?.invoke()
    }

    fun dismissSimDialog() {
        _pendingCallRequest.value = null
    }

    suspend fun getLastOutgoingNumber(): String? = repository.callLogRepository.getLastOutgoingNumber()

    fun deleteCallLogIds(ids: List<Long>, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = repository.callLogRepository.deleteByIds(ids)
            if (ok) refreshCallLogsInternal()
            launch(Dispatchers.Main) { onDone(ok) }
        }
    }

    fun deleteAllCallLogs(onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = repository.callLogRepository.deleteAll()
            if (ok) refreshCallLogsInternal()
            launch(Dispatchers.Main) { onDone(ok) }
        }
    }

    fun toggleStarred(lookupKey: String, starred: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            if (repository.contactsRepository.toggleStarred(lookupKey, starred)) {
                refreshContactsInternal()
            }
        }
    }

    fun deleteContact(lookupKey: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val ok = repository.contactsRepository.deleteContact(lookupKey)
            if (ok) {
                repository.simPreferenceDao.deleteForContact(lookupKey)
                refreshContactsInternal()
            }
            launch(Dispatchers.Main) { onDone(ok) }
        }
    }

    fun setContactPreferredSim(lookupKey: String, simId: String?) {
        viewModelScope.launch(Dispatchers.IO) {
            if (simId.isNullOrBlank()) {
                repository.simPreferenceDao.deleteForContact(lookupKey)
            } else {
                repository.simPreferenceDao.upsert(ContactSimPreferenceEntity(lookupKey, simId))
            }
        }
    }

    fun saveSpeedDial(key: Int, lookupKey: String?, number: String) {
        if (key !in 2..9) return
        viewModelScope.launch(Dispatchers.IO) {
            if (number.isBlank()) {
                repository.speedDialDao.deleteByKey(key)
            } else {
                repository.speedDialDao.upsert(SpeedDialEntity(key, lookupKey, number.trim()))
            }
        }
    }

    fun removeSpeedDial(key: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.speedDialDao.deleteByKey(key)
        }
    }

    fun getCallsForNumber(number: String): List<CallLogEntry> {
        val key = PhoneNumberNormalizer.canonicalKey(number)
        if (key.isEmpty()) return emptyList()
        return _allCallLogs.value.filter {
            PhoneNumberNormalizer.numbersMatch(it.number, number)
        }
    }
}
