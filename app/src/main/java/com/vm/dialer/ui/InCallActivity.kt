package com.vm.dialer.ui

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.telecom.Call
import android.telecom.CallAudioState
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddIcCall
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.CallMerge
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SwapCalls
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vm.dialer.MainActivity
import com.vm.dialer.R
import com.vm.dialer.core.model.ThemeMode
import com.vm.dialer.core.util.DateTimeUtils
import com.vm.dialer.telecom.CallItemState
import com.vm.dialer.telecom.CallManager
import com.vm.dialer.telecom.InCallUiState
import com.vm.dialer.telecom.ProximityHelper
import com.vm.dialer.ui.components.VmAvatar
import com.vm.dialer.ui.theme.VmColors
import com.vm.dialer.ui.theme.VmDialerTheme
import kotlinx.coroutines.delay

class InCallActivity : AppCompatActivity() {

    private lateinit var proximityHelper: ProximityHelper

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableLockScreenDisplay()
        proximityHelper = ProximityHelper(this)

        setContent {
            val state by CallManager.uiState.collectAsState()

            LaunchedEffect(state.hasActiveCall) {
                if (!state.hasActiveCall) {
                    proximityHelper.release()
                    finish()
                }
            }

            LaunchedEffect(state.audioRoute, state.primaryCall?.state) {
                val nearEarEligible = state.primaryCall != null &&
                    state.audioRoute != CallAudioState.ROUTE_SPEAKER &&
                    state.audioRoute != CallAudioState.ROUTE_BLUETOOTH
                if (nearEarEligible) proximityHelper.acquire() else proximityHelper.release()
            }

            VmDialerTheme(themeMode = ThemeMode.DARK, amoledBlack = false) {
                InCallScreenContent(
                    state = state,
                    onAddCall = {
                        runCatching {
                            startActivity(Intent(this, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            })
                        }
                    }
                )
            }
        }
    }

    override fun onDestroy() {
        proximityHelper.release()
        super.onDestroy()
    }

    private fun enableLockScreenDisplay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            km?.requestDismissKeyguard(this, null)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}

@Composable
private fun InCallScreenContent(
    state: InCallUiState,
    onAddCall: () -> Unit
) {
    val incoming = state.incomingCall
    val primary = state.primaryCall
    val secondary = state.secondaryCall

    when {
        incoming != null && primary == null -> IncomingCallUi(call = incoming)
        primary != null -> ActiveCallUi(
            primary = primary,
            secondary = secondary,
            waitingCall = incoming,
            state = state,
            onAddCall = onAddCall
        )
        else -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(R.string.call_no_active), color = Color.White)
            }
        }
    }
}

@Composable
private fun IncomingCallUi(call: CallItemState) {
    var dragAccum by remember { mutableStateOf(0f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0C1614))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (dragAccum > 180f) CallManager.answer(call.id)
                        else if (dragAccum < -180f) CallManager.reject(call.id)
                        dragAccum = 0f
                    },
                    onHorizontalDrag = { _, delta -> dragAccum += delta }
                )
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 48.dp)) {
            Text(
                text = stringResource(R.string.call_state_incoming),
                style = MaterialTheme.typography.titleMedium,
                color = Color(0xFF9ED5CA)
            )
            Spacer(Modifier.height(24.dp))
            VmAvatar(name = call.displayName.ifBlank { "?" }, size = 96.dp)
            Spacer(Modifier.height(20.dp))
            Text(
                text = call.displayName.ifBlank { stringResource(R.string.unknown_number) },
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = call.number,
                style = MaterialTheme.typography.bodyLarge,
                color = Color(0xFFB5C7C2)
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(bottom = 32.dp)) {
            Text(
                text = stringResource(R.string.call_swipe_hint),
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF9FB2AC)
            )
            Spacer(Modifier.height(24.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        onClick = { CallManager.reject(call.id) },
                        shape = CircleShape,
                        color = VmColors.CallRed,
                        modifier = Modifier.size(72.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.CallEnd, contentDescription = stringResource(R.string.call_action_reject), tint = Color.White, modifier = Modifier.size(32.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.call_action_reject), color = Color.White)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        onClick = { CallManager.answer(call.id) },
                        shape = CircleShape,
                        color = VmColors.CallGreen,
                        modifier = Modifier.size(72.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Call, contentDescription = stringResource(R.string.call_action_answer), tint = Color.White, modifier = Modifier.size(32.dp))
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.call_action_answer), color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun ActiveCallUi(
    primary: CallItemState,
    secondary: CallItemState?,
    waitingCall: CallItemState?,
    state: InCallUiState,
    onAddCall: () -> Unit
) {
    var showDtmfPad by remember { mutableStateOf(false) }
    var dtmfDigits by remember { mutableStateOf("") }
    var showAudioMenu by remember { mutableStateOf(false) }

    var elapsedSeconds by remember { mutableLongStateOf(0L) }
    LaunchedEffect(primary.id, primary.state, primary.connectTimeMillis) {
        while (primary.state == Call.STATE_ACTIVE && primary.connectTimeMillis > 0L) {
            elapsedSeconds = ((System.currentTimeMillis() - primary.connectTimeMillis) / 1000L).coerceAtLeast(0L)
            delay(1000L)
        }
    }

    val statusText = when {
        primary.isConference -> stringResource(R.string.call_state_conference)
        primary.state == Call.STATE_DIALING || primary.state == Call.STATE_CONNECTING -> stringResource(R.string.call_state_dialing)
        primary.state == Call.STATE_RINGING -> stringResource(R.string.call_state_ringing)
        primary.state == Call.STATE_HOLDING -> stringResource(R.string.call_state_holding)
        primary.state == Call.STATE_DISCONNECTED -> stringResource(R.string.call_state_disconnected)
        primary.state == Call.STATE_ACTIVE && elapsedSeconds > 0L -> DateTimeUtils.formatCallTimer(elapsedSeconds)
        else -> stringResource(R.string.call_state_active)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0C1614))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Call Waiting banner when a second incoming call arrives during active call
        if (waitingCall != null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF1D332E),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(stringResource(R.string.call_waiting_title), color = Color(0xFF8BE2D3), style = MaterialTheme.typography.labelLarge)
                    Text(waitingCall.displayName.ifBlank { waitingCall.number }, color = Color.White, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { CallManager.holdAndAnswerIncoming() },
                            colors = ButtonDefaults.buttonColors(containerColor = VmColors.CallGreen),
                            modifier = Modifier.weight(1f)
                        ) { Text(stringResource(R.string.call_waiting_hold_answer), maxLines = 1, fontSize = 12.sp) }
                        TextButton(onClick = { CallManager.reject(waitingCall.id) }) {
                            Text(stringResource(R.string.call_action_reject), color = VmColors.CallRedLight)
                        }
                    }
                    TextButton(onClick = { CallManager.endAndAnswerIncoming() }) {
                        Text(stringResource(R.string.call_waiting_end_answer), color = Color.White)
                    }
                }
            }
        }

        // Primary caller info
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 16.dp)) {
            VmAvatar(name = primary.displayName.ifBlank { "?" }, size = 80.dp)
            Spacer(Modifier.height(14.dp))
            Text(
                text = primary.displayName.ifBlank { stringResource(R.string.unknown_number) },
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                fontWeight = FontWeight.SemiBold
            )
            Text(text = primary.number, style = MaterialTheme.typography.bodyMedium, color = Color(0xFFB5C7C2))
            Spacer(Modifier.height(6.dp))
            Text(text = statusText, style = MaterialTheme.typography.titleMedium, color = Color(0xFF8BE2D3))

            if (secondary != null) {
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1A2825)
                ) {
                    Text(
                        text = "${stringResource(R.string.call_state_holding)}: ${secondary.displayName.ifBlank { secondary.number }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFB5C7C2),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Optional in-call DTMF keypad
        if (showDtmfPad) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (dtmfDigits.isNotEmpty()) {
                    Text(dtmfDigits, color = Color.White, style = MaterialTheme.typography.titleLarge)
                }
                val rows = listOf(listOf('1', '2', '3'), listOf('4', '5', '6'), listOf('7', '8', '9'), listOf('*', '0', '#'))
                rows.forEach { r ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        r.forEach { ch ->
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF1E2D2A),
                                modifier = Modifier
                                    .size(56.dp)
                                    .clickable {
                                        dtmfDigits += ch
                                        CallManager.playDtmfTone(ch)
                                        CallManager.stopDtmfTone()
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(ch.toString(), color = Color.White, fontSize = 20.sp)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Audio & Call Controls Grid
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    InCallControlButton(
                        icon = if (state.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        label = stringResource(if (state.isMuted) R.string.call_action_unmute else R.string.call_action_mute),
                        active = state.isMuted,
                        onClick = { CallManager.toggleMute() }
                    )
                    InCallControlButton(
                        icon = Icons.Rounded.Dialpad,
                        label = stringResource(R.string.call_action_keypad),
                        active = showDtmfPad,
                        onClick = { showDtmfPad = !showDtmfPad }
                    )
                    Box {
                        val audioIcon = when (state.audioRoute) {
                            CallAudioState.ROUTE_BLUETOOTH -> Icons.Rounded.BluetoothAudio
                            CallAudioState.ROUTE_WIRED_HEADSET -> Icons.Rounded.Headset
                            CallAudioState.ROUTE_SPEAKER -> Icons.Rounded.VolumeUp
                            else -> Icons.Rounded.PhoneInTalk
                        }
                        val audioLabel = when (state.audioRoute) {
                            CallAudioState.ROUTE_BLUETOOTH -> stringResource(R.string.call_action_bluetooth)
                            CallAudioState.ROUTE_WIRED_HEADSET -> stringResource(R.string.call_action_wired)
                            CallAudioState.ROUTE_SPEAKER -> stringResource(R.string.call_action_speaker)
                            else -> stringResource(R.string.call_action_earpiece)
                        }
                        InCallControlButton(
                            icon = audioIcon,
                            label = audioLabel,
                            active = state.audioRoute == CallAudioState.ROUTE_SPEAKER || state.audioRoute == CallAudioState.ROUTE_BLUETOOTH,
                            onClick = {
                                if ((state.supportedAudioRoutes and CallAudioState.ROUTE_BLUETOOTH) != 0) {
                                    showAudioMenu = true
                                } else {
                                    CallManager.toggleSpeaker()
                                }
                            }
                        )
                        DropdownMenu(expanded = showAudioMenu, onDismissRequest = { showAudioMenu = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.call_action_speaker)) },
                                onClick = { showAudioMenu = false; CallManager.setAudioRoute(CallAudioState.ROUTE_SPEAKER) }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.call_action_earpiece)) },
                                onClick = { showAudioMenu = false; CallManager.setAudioRoute(CallAudioState.ROUTE_EARPIECE) }
                            )
                            if ((state.supportedAudioRoutes and CallAudioState.ROUTE_BLUETOOTH) != 0) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.call_action_bluetooth)) },
                                    onClick = { showAudioMenu = false; CallManager.setAudioRoute(CallAudioState.ROUTE_BLUETOOTH) }
                                )
                            }
                            if ((state.supportedAudioRoutes and CallAudioState.ROUTE_WIRED_HEADSET) != 0) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.call_action_wired)) },
                                    onClick = { showAudioMenu = false; CallManager.setAudioRoute(CallAudioState.ROUTE_WIRED_HEADSET) }
                                )
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    if (primary.canHold) {
                        InCallControlButton(
                            icon = if (primary.state == Call.STATE_HOLDING) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            label = stringResource(if (primary.state == Call.STATE_HOLDING) R.string.call_action_resume else R.string.call_action_hold),
                            active = primary.state == Call.STATE_HOLDING,
                            onClick = { CallManager.toggleHold(primary.id) }
                        )
                    }
                    InCallControlButton(
                        icon = Icons.Rounded.AddIcCall,
                        label = stringResource(R.string.call_action_add_call),
                        active = false,
                        onClick = onAddCall
                    )
                    if (primary.canSwap) {
                        InCallControlButton(
                            icon = Icons.Rounded.SwapCalls,
                            label = stringResource(R.string.call_action_swap),
                            active = false,
                            onClick = { CallManager.swapCalls() }
                        )
                    }
                    if (primary.canMerge) {
                        InCallControlButton(
                            icon = Icons.Rounded.CallMerge,
                            label = stringResource(R.string.call_action_merge),
                            active = false,
                            onClick = { CallManager.mergeCalls() }
                        )
                    }
                }
            }
        }

        // Bottom End Call row
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(bottom = 16.dp)) {
            if (showDtmfPad) {
                TextButton(onClick = { showDtmfPad = false }) {
                    Text(stringResource(R.string.action_close), color = Color.White)
                }
            }
            Surface(
                onClick = { CallManager.disconnect(primary.id) },
                shape = CircleShape,
                color = VmColors.CallRed,
                modifier = Modifier.size(68.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.CallEnd, contentDescription = stringResource(R.string.call_action_end), tint = Color.White, modifier = Modifier.size(30.dp))
                }
            }
        }
    }
}

@Composable
private fun InCallControlButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = if (active) Color(0xFF5CD1BE) else Color(0xFF1F2D2A),
            modifier = Modifier.size(56.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) Color(0xFF00201B) else Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color(0xFFC8D6D2), maxLines = 1)
    }
}
