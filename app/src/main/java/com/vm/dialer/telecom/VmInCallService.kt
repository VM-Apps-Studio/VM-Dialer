package com.vm.dialer.telecom

import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import com.vm.dialer.ui.InCallActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class VmInCallService : InCallService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var stateJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        CallNotificationManager.ensureChannels(this)
        CallManager.attachService(this)
        stateJob = serviceScope.launch {
            CallManager.uiState.collectLatest { state ->
                updateNotification(state)
            }
        }
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        CallManager.onCallAdded(call)
        launchInCallUi()
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        CallManager.onCallRemoved(call)
        if (!CallManager.uiState.value.hasActiveCall) {
            stopForegroundCompat()
            CallNotificationManager.cancelCallNotification(this)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onCallAudioStateChanged(audioState: CallAudioState) {
        @Suppress("DEPRECATION")
        super.onCallAudioStateChanged(audioState)
        CallManager.onAudioStateChanged(audioState)
    }

    override fun onDestroy() {
        stateJob?.cancel()
        serviceScope.cancel()
        CallManager.detachService()
        super.onDestroy()
    }

    private fun launchInCallUi() {
        runCatching {
            val intent = Intent(this, InCallActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            startActivity(intent)
        }
    }

    private fun updateNotification(state: InCallUiState) {
        val incoming = state.incomingCall
        val primary = state.primaryCall
        val notification = when {
            incoming != null -> CallNotificationManager.buildIncomingNotification(this, incoming)
            primary != null -> CallNotificationManager.buildOngoingNotification(
                context = this,
                callItem = primary,
                isMuted = state.isMuted,
                audioRoute = state.audioRoute
            )
            else -> null
        }

        if (notification != null) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        CallNotificationManager.NOTIF_ID_CALL,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
                    )
                } else {
                    startForeground(CallNotificationManager.NOTIF_ID_CALL, notification)
                }
            }
        } else {
            stopForegroundCompat()
            CallNotificationManager.cancelCallNotification(this)
        }
    }

    private fun stopForegroundCompat() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        }
    }
}
