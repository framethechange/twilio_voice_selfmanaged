package com.twilio.twilio_voice.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Person
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.util.Log

/**
 * Self-managed calling: Android no longer shows its own incoming-call screen, so the app
 * posts this notification instead. It rings (looping ringtone), opens the app full screen
 * over the lock screen, and offers Answer / Decline. Telecom asks for it through
 * [android.telecom.Connection.onShowIncomingCallUi].
 */
object IncomingCallNotifier {
    private const val TAG = "IncomingCallNotifier"
    const val NOTIFICATION_ID = 4711

    /** Set on the activity intent when it was opened from the incoming-call notification. */
    const val EXTRA_FROM_INCOMING_CALL = "com.twilio.twilio_voice.FROM_INCOMING_CALL"

    /** Set on the activity intent when the user tapped Answer in the notification. */
    const val EXTRA_ANSWER_ON_OPEN = "com.twilio.twilio_voice.ANSWER_ON_OPEN"

    private fun channelId(ctx: Context) = "${ctx.packageName}_incoming_calls"

    private val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    fun show(ctx: Context, callSid: String, caller: String) {
        try {
            val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
            ensureChannel(ctx, nm)

            val launch = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)?.apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                putExtra(EXTRA_FROM_INCOMING_CALL, true)
            } ?: run {
                Log.e(TAG, "show: no launch activity for ${ctx.packageName}")
                return
            }
            val openApp = PendingIntent.getActivity(ctx, 41, launch, pendingFlags)

            val answer = Intent(launch).apply { putExtra(EXTRA_ANSWER_ON_OPEN, true) }
            val answerPending = PendingIntent.getActivity(ctx, 42, answer, pendingFlags)

            val decline = Intent(ctx, TVConnectionService::class.java).apply {
                action = TVConnectionService.ACTION_HANGUP
                putExtra(TVConnectionService.EXTRA_CALL_HANDLE, callSid)
            }
            val declinePending = PendingIntent.getService(ctx, 43, decline, pendingFlags)

            val builder = Notification.Builder(ctx, channelId(ctx))
                .setSmallIcon(android.R.drawable.sym_call_incoming)
                .setContentTitle("Incoming call")
                .setContentText(caller)
                .setCategory(Notification.CATEGORY_CALL)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setAutoCancel(false)
                .setContentIntent(openApp)
                .setFullScreenIntent(openApp, true)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val person = Person.Builder().setName(caller).setImportant(true).build()
                builder.setStyle(Notification.CallStyle.forIncomingCall(person, declinePending, answerPending))
            } else {
                builder.addAction(Notification.Action.Builder(null, "Decline", declinePending).build())
                builder.addAction(Notification.Action.Builder(null, "Answer", answerPending).build())
            }

            val notification = builder.build().apply {
                // Keep ringing until the call is answered, declined or cancelled.
                flags = flags or Notification.FLAG_INSISTENT
            }
            nm.notify(NOTIFICATION_ID, notification)
        } catch (e: Exception) {
            Log.e(TAG, "show: could not post the incoming-call notification: $e")
        }
    }

    fun cancel(ctx: Context) {
        try {
            ctx.getSystemService(NotificationManager::class.java)?.cancel(NOTIFICATION_ID)
        } catch (e: Exception) {
            Log.w(TAG, "cancel: $e")
        }
    }

    private fun ensureChannel(ctx: Context, nm: NotificationManager) {
        if (nm.getNotificationChannel(channelId(ctx)) != null) return
        val channel = NotificationChannel(channelId(ctx), "Incoming calls", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Rings when someone calls you"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 1000, 1000)
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
        }
        nm.createNotificationChannel(channel)
    }
}
