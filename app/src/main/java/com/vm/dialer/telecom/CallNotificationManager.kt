package com.vm.dialer.telecom

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.telecom.Call
import android.telecom.CallAudioState
import androidx.core.app.NotificationCompat
import com.vm.dialer.MainActivity
import com.vm.dialer.R
import com.vm.dialer.ui.InCallActivity

object CallNotificationManager {

    const val CHANNEL_INCOMING = "vm_dialer_incoming"
    const val CHANNEL_ONGOING = "vm_dialer_ongoing"
    const val CHANNEL_MISSED = "vm_dialer_missed"

    const val NOTIF_ID_CALL = 1001
    const val NOTIF_ID_MISSED = 1002

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val incoming = NotificationChannel(
            CHANNEL_INCOMING,
            context.getString(R.string.notif_channel_incoming),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            setSound(null, null)
            enableVibration(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val ongoing = NotificationChannel(
            CHANNEL_ONGOING,
            context.getString(R.string.notif_channel_ongoing),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        val missed = NotificationChannel(
            CHANNEL_MISSED,
            context.getString(R.string.notif_channel_missed),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            setShowBadge(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }

        nm.createNotificationChannels(listOf(incoming, ongoing, missed))
    }

    fun buildIncomingNotification(context: Context, callItem: CallItemState): Notification {
        ensureChannels(context)
        val fullScreenIntent = Intent(context, InCallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val fullScreenPi = PendingIntent.getActivity(
            context,
            10,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val answerPi = actionPendingIntent(context, CallActionReceiver.ACTION_ANSWER, 11, callItem.id)
        val rejectPi = actionPendingIntent(context, CallActionReceiver.ACTION_REJECT, 12, callItem.id)

        return NotificationCompat.Builder(context, CHANNEL_INCOMING)
            .setSmallIcon(R.drawable.ic_notification_call)
            .setContentTitle(callItem.displayName.ifBlank { context.getString(R.string.unknown_number) })
            .setContentText(context.getString(R.string.call_state_incoming))
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreenPi, true)
            .setContentIntent(fullScreenPi)
            .addAction(0, context.getString(R.string.call_action_reject), rejectPi)
            .addAction(0, context.getString(R.string.call_action_answer), answerPi)
            .build()
    }

    fun buildOngoingNotification(
        context: Context,
        callItem: CallItemState,
        isMuted: Boolean,
        audioRoute: Int
    ): Notification {
        ensureChannels(context)
        val openIntent = Intent(context, InCallActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openPi = PendingIntent.getActivity(
            context,
            20,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val mutePi = actionPendingIntent(context, CallActionReceiver.ACTION_TOGGLE_MUTE, 21, callItem.id)
        val speakerPi = actionPendingIntent(context, CallActionReceiver.ACTION_TOGGLE_SPEAKER, 22, callItem.id)
        val endPi = actionPendingIntent(context, CallActionReceiver.ACTION_END, 23, callItem.id)

        val muteLabel = context.getString(if (isMuted) R.string.call_action_unmute else R.string.call_action_mute)
        val speakerLabel = context.getString(
            if (audioRoute == CallAudioState.ROUTE_SPEAKER) R.string.call_action_earpiece else R.string.call_action_speaker
        )
        val stateText = when (callItem.state) {
            Call.STATE_DIALING, Call.STATE_CONNECTING -> context.getString(R.string.call_state_dialing)
            Call.STATE_HOLDING -> context.getString(R.string.call_state_holding)
            else -> context.getString(R.string.notif_ongoing_text)
        }

        return NotificationCompat.Builder(context, CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_notification_call)
            .setContentTitle(callItem.displayName.ifBlank { context.getString(R.string.unknown_number) })
            .setContentText(stateText)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPi)
            .addAction(0, muteLabel, mutePi)
            .addAction(0, speakerLabel, speakerPi)
            .addAction(0, context.getString(R.string.call_action_end), endPi)
            .build()
    }

    fun showMissedCallNotification(context: Context, number: String?, count: Int) {
        ensureChannels(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val openRecentsIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(MainActivity.EXTRA_OPEN_TAB, "recents")
        }
        val openPi = PendingIntent.getActivity(
            context,
            30,
            openRecentsIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (count > 1) {
            context.getString(R.string.notif_missed_count, count)
        } else {
            context.getString(R.string.notif_missed_title)
        }
        val content = number?.takeIf { it.isNotBlank() } ?: context.getString(R.string.unknown_number)

        val builder = NotificationCompat.Builder(context, CHANNEL_MISSED)
            .setSmallIcon(R.drawable.ic_missed_call)
            .setContentTitle(title)
            .setContentText(content)
            .setNumber(count.coerceAtLeast(1))
            .setBadgeIconType(NotificationCompat.BADGE_ICON_SMALL)
            .setAutoCancel(true)
            .setContentIntent(openPi)

        if (!number.isNullOrBlank()) {
            val cbIntent = Intent(context, CallActionReceiver::class.java).apply {
                action = CallActionReceiver.ACTION_CALLBACK
                putExtra(CallActionReceiver.EXTRA_NUMBER, number)
            }
            val cbPi = PendingIntent.getBroadcast(
                context,
                31,
                cbIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, context.getString(R.string.notif_call_back), cbPi)
        }

        runCatching { nm.notify(NOTIF_ID_MISSED, builder.build()) }
    }

    fun cancelCallNotification(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        runCatching { nm.cancel(NOTIF_ID_CALL) }
    }

    fun cancelMissedNotification(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        runCatching { nm.cancel(NOTIF_ID_MISSED) }
    }

    private fun actionPendingIntent(
        context: Context,
        action: String,
        reqCode: Int,
        callId: String?
    ): PendingIntent {
        val intent = Intent(context, CallActionReceiver::class.java).apply {
            this.action = action
            if (callId != null) putExtra(CallActionReceiver.EXTRA_CALL_ID, callId)
        }
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
