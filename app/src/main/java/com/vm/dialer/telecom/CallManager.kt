package com.vm.dialer.telecom

import android.content.Context
import android.os.Build
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import com.vm.dialer.data.provider.ContactsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class CallItemState(
    val id: String,
    val number: String,
    val displayName: String,
    val photoUri: String?,
    val state: Int,
    val connectTimeMillis: Long,
    val isConference: Boolean,
    val canHold: Boolean,
    val canMerge: Boolean,
    val canSwap: Boolean,
    val simLabel: String?
)

data class InCallUiState(
    val calls: List<CallItemState> = emptyList(),
    val primaryCall: CallItemState? = null,
    val secondaryCall: CallItemState? = null,
    val incomingCall: CallItemState? = null,
    val isMuted: Boolean = false,
    val audioRoute: Int = CallAudioState.ROUTE_EARPIECE,
    val supportedAudioRoutes: Int = CallAudioState.ROUTE_EARPIECE or CallAudioState.ROUTE_SPEAKER,
    val hasActiveCall: Boolean = false
)

object CallManager {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var inCallService: InCallService? = null
    private var appContext: Context? = null

    private val activeCalls = LinkedHashMap<String, Call>()
    private val resolvedNames = HashMap<String, Pair<String, String?>>()

    private val _uiState = MutableStateFlow(InCallUiState())
    val uiState: StateFlow<InCallUiState> = _uiState.asStateFlow()

    private val callCallback = object : Call.Callback() {
        override fun onStateChanged(call: Call, state: Int) {
            emitState()
        }

        override fun onDetailsChanged(call: Call, details: Call.Details) {
            resolveCallerInfoIfNeeded(call)
            emitState()
        }

        override fun onConferenceableCallsChanged(call: Call, conferenceableCalls: MutableList<Call>) {
            emitState()
        }
    }

    fun attachService(service: InCallService) {
        inCallService = service
        appContext = service.applicationContext
        emitState()
    }

    fun detachService() {
        inCallService = null
        emitState()
    }

    fun onCallAdded(call: Call) {
        val id = callId(call)
        activeCalls[id] = call
        call.registerCallback(callCallback)
        resolveCallerInfoIfNeeded(call)
        emitState()
    }

    fun onCallRemoved(call: Call) {
        val id = callId(call)
        call.unregisterCallback(callCallback)
        activeCalls.remove(id)
        resolvedNames.remove(id)
        emitState()
    }

    fun onAudioStateChanged(audioState: CallAudioState) {
        _uiState.value = _uiState.value.copy(
            isMuted = audioState.isMuted,
            audioRoute = audioState.route,
            supportedAudioRoutes = audioState.supportedRouteMask
        )
    }

    private fun callId(call: Call): String = System.identityHashCode(call).toString()

    private fun resolveCallerInfoIfNeeded(call: Call) {
        val id = callId(call)
        val number = extractNumber(call)
        val ctx = appContext ?: return
        if (number.isBlank() || resolvedNames.containsKey(id)) return

        scope.launch {
            val match = runCatching {
                ContactsRepository(ctx).findContactByNumber(number)
            }.getOrNull()
            val name = match?.displayName
                ?: call.details?.callerDisplayName?.takeIf { it.isNotBlank() }
                ?: number
            resolvedNames[id] = name to match?.photoUri
            emitState()
        }
    }

    private fun extractNumber(call: Call): String {
        return call.details?.handle?.schemeSpecificPart?.trim().orEmpty()
    }

    private fun toItemState(call: Call): CallItemState {
        val id = callId(call)
        val details = call.details
        val number = extractNumber(call)
        val cached = resolvedNames[id]
        val displayName = cached?.first
            ?: details?.callerDisplayName?.takeIf { it.isNotBlank() }
            ?: number
        val caps = details?.callCapabilities ?: 0
        val state = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            details?.state ?: call.state
        } else {
            @Suppress("DEPRECATION")
            call.state
        }
        val canHold = (caps and Call.Details.CAPABILITY_HOLD) != 0 ||
            (caps and Call.Details.CAPABILITY_SUPPORT_HOLD) != 0
        val canMerge = call.conferenceableCalls.isNotEmpty() ||
            (caps and Call.Details.CAPABILITY_MERGE_CONFERENCE) != 0
        val canSwap = activeCalls.size >= 2

        return CallItemState(
            id = id,
            number = number,
            displayName = displayName,
            photoUri = cached?.second,
            state = state,
            connectTimeMillis = details?.connectTimeMillis ?: 0L,
            isConference = details?.hasProperty(Call.Details.PROPERTY_CONFERENCE) == true,
            canHold = canHold,
            canMerge = canMerge,
            canSwap = canSwap,
            simLabel = details?.accountHandle?.id
        )
    }

    private fun emitState() {
        val items = activeCalls.values.map { toItemState(it) }
        val incoming = items.firstOrNull { it.state == Call.STATE_RINGING }
        val activeOrHolding = items.filter { it.state != Call.STATE_RINGING }
        val primary = activeOrHolding.firstOrNull { it.state == Call.STATE_ACTIVE }
            ?: activeOrHolding.firstOrNull { it.state == Call.STATE_DIALING || it.state == Call.STATE_CONNECTING }
            ?: activeOrHolding.firstOrNull()
        val secondary = activeOrHolding.firstOrNull { it.id != primary?.id }

        val current = _uiState.value
        _uiState.value = current.copy(
            calls = items,
            primaryCall = primary,
            secondaryCall = secondary,
            incomingCall = incoming,
            hasActiveCall = items.isNotEmpty()
        )
    }

    private fun getCallById(id: String?): Call? {
        if (id == null) return activeCalls.values.firstOrNull()
        return activeCalls[id]
    }

    fun answer(callId: String? = null) {
        val call = getCallById(callId)
            ?: activeCalls.values.firstOrNull { getCallStateCompat(it) == Call.STATE_RINGING }
        runCatching {
            call?.answer(android.telecom.VideoProfile.STATE_AUDIO_ONLY)
        }
    }

    fun reject(callId: String? = null) {
        val call = getCallById(callId)
            ?: activeCalls.values.firstOrNull { getCallStateCompat(it) == Call.STATE_RINGING }
        runCatching {
            call?.reject(false, null)
        }
    }

    fun holdAndAnswerIncoming() {
        val active = activeCalls.values.firstOrNull { getCallStateCompat(it) == Call.STATE_ACTIVE }
        val incoming = activeCalls.values.firstOrNull { getCallStateCompat(it) == Call.STATE_RINGING }
        runCatching {
            active?.hold()
            incoming?.answer(android.telecom.VideoProfile.STATE_AUDIO_ONLY)
        }
    }

    fun endAndAnswerIncoming() {
        val active = activeCalls.values.firstOrNull { getCallStateCompat(it) == Call.STATE_ACTIVE }
        val incoming = activeCalls.values.firstOrNull { getCallStateCompat(it) == Call.STATE_RINGING }
        runCatching {
            active?.disconnect()
            incoming?.answer(android.telecom.VideoProfile.STATE_AUDIO_ONLY)
        }
    }

    fun disconnect(callId: String? = null) {
        val call = getCallById(callId)
            ?: activeCalls.values.firstOrNull { getCallStateCompat(it) == Call.STATE_ACTIVE }
            ?: activeCalls.values.firstOrNull()
        runCatching { call?.disconnect() }
    }

    fun toggleHold(callId: String? = null) {
        val call = getCallById(callId)
            ?: activeCalls.values.firstOrNull {
                val st = getCallStateCompat(it)
                st == Call.STATE_ACTIVE || st == Call.STATE_HOLDING
            } ?: return
        runCatching {
            if (getCallStateCompat(call) == Call.STATE_HOLDING) {
                call.unhold()
            } else {
                call.hold()
            }
        }
    }

    fun swapCalls() {
        val holding = activeCalls.values.firstOrNull { getCallStateCompat(it) == Call.STATE_HOLDING }
        val active = activeCalls.values.firstOrNull { getCallStateCompat(it) == Call.STATE_ACTIVE }
        runCatching {
            active?.hold()
            holding?.unhold()
        }
    }

    fun mergeCalls() {
        val primary = activeCalls.values.firstOrNull { getCallStateCompat(it) == Call.STATE_ACTIVE }
            ?: activeCalls.values.firstOrNull() ?: return
        val other = primary.conferenceableCalls.firstOrNull()
            ?: activeCalls.values.firstOrNull { it != primary }
            ?: return
        runCatching { primary.conference(other) }
    }

    fun toggleMute() {
        val next = !_uiState.value.isMuted
        runCatching { inCallService?.setMuted(next) }
    }

    fun setAudioRoute(route: Int) {
        runCatching { inCallService?.setAudioRoute(route) }
    }

    fun toggleSpeaker() {
        val current = _uiState.value.audioRoute
        val target = if (current == CallAudioState.ROUTE_SPEAKER) {
            CallAudioState.ROUTE_WIRED_OR_EARPIECE
        } else {
            CallAudioState.ROUTE_SPEAKER
        }
        setAudioRoute(target)
    }

    fun playDtmfTone(digit: Char) {
        val call = activeCalls.values.firstOrNull { getCallStateCompat(it) == Call.STATE_ACTIVE }
            ?: activeCalls.values.firstOrNull() ?: return
        runCatching {
            call.playDtmfTone(digit)
        }
    }

    fun stopDtmfTone() {
        val call = activeCalls.values.firstOrNull { getCallStateCompat(it) == Call.STATE_ACTIVE }
            ?: activeCalls.values.firstOrNull() ?: return
        runCatching {
            call.stopDtmfTone()
        }
    }

    private fun getCallStateCompat(call: Call): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            call.details?.state ?: @Suppress("DEPRECATION") call.state
        } else {
            @Suppress("DEPRECATION")
            call.state
        }
    }
}
