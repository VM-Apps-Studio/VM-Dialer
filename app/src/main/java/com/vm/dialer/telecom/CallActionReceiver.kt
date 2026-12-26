package com.vm.dialer.telecom

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.vm.dialer.data.repository.DialerRepository

class CallActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val callId = intent.getStringExtra(EXTRA_CALL_ID)
        when (intent.action) {
            ACTION_ANSWER -> CallManager.answer(callId)
            ACTION_REJECT -> CallManager.reject(callId)
            ACTION_END -> CallManager.disconnect(callId)
            ACTION_TOGGLE_MUTE -> CallManager.toggleMute()
            ACTION_TOGGLE_SPEAKER -> CallManager.toggleSpeaker()
            ACTION_CALLBACK -> {
                val number = intent.getStringExtra(EXTRA_NUMBER)
                if (!number.isNullOrBlank()) {
                    CallNotificationManager.cancelMissedNotification(context)
                    DialerRepository(context.applicationContext).placeCall(number)
                }
            }
        }
    }

    companion object {
        const val ACTION_ANSWER = "com.vm.dialer.ACTION_ANSWER"
        const val ACTION_REJECT = "com.vm.dialer.ACTION_REJECT"
        const val ACTION_END = "com.vm.dialer.ACTION_END"
        const val ACTION_TOGGLE_MUTE = "com.vm.dialer.ACTION_TOGGLE_MUTE"
        const val ACTION_TOGGLE_SPEAKER = "com.vm.dialer.ACTION_TOGGLE_SPEAKER"
        const val ACTION_CALLBACK = "com.vm.dialer.ACTION_CALLBACK"
        const val EXTRA_CALL_ID = "extra_call_id"
        const val EXTRA_NUMBER = "extra_number"
    }
}
