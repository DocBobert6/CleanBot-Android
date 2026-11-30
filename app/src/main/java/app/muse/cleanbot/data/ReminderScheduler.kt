package app.muse.cleanbot.data

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.muse.cleanbot.MainActivity

/**
 * Build 3 (v0.2.0) — the scheduled re-scan reminder, on the
 * platform's own mechanisms: an AlarmManager alarm (inexact — no
 * exact-alarm permission is needed for a days-later reminder) and a
 * system notification. Two honest limits, both handled:
 * - Alarms do not survive a reboot: BootReceiver re-schedules them.
 * - Notifications need POST_NOTIFICATIONS (Android 13+): when it is
 *   denied, no notification is posted, but the due state is stored
 *   and shown in the app itself — never silently lost.
 */
class ReminderScheduler(private val context: Context) {

    companion object {
        const val ACTION_RESCAN_REMINDER = "app.muse.cleanbot.ACTION_RESCAN_REMINDER"
        const val CHANNEL_ID = "cleanbot_reminders"
        const val REMINDER_NOTIFICATION_ID = 1001
        const val BRIDGE_NOTIFICATION_ID = 1002
    }

    /** Schedule the reminder alarm. No-op when reminders are off or
     *  no due time was ever set. */
    fun schedule(reminder: RescanReminder) {
        if (!reminder.enabled || reminder.nextDueMillis <= 0L) return
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarm.set(AlarmManager.RTC_WAKEUP, reminder.nextDueMillis, reminderPendingIntent())
    }

    fun cancel() {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarm.cancel(reminderPendingIntent())
    }

    private fun reminderPendingIntent(): PendingIntent {
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_RESCAN_REMINDER
        }
        return PendingIntent.getBroadcast(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** True when a notification may be posted. Below Android 13 there
     *  is no runtime notification permission, so it is always true. */
    fun notificationsAllowed(): Boolean =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) true
        else ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED

    /** The re-scan reminder itself. Does nothing when notifications
     *  are denied — the in-app due banner is the backstop. */
    fun postReminderNotification() {
        if (!notificationsAllowed()) return
        val openApp = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("CleanBot — time for a re-scan")
            .setContentText(
                "It has been a while since your last scan. Some apps may " +
                    "have come back after updates — re-scan to check.",
            )
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(REMINDER_NOTIFICATION_ID, notification)
    }

    /**
     * The bridge stopped after a reboot. Tapping the notification
     * opens the bridge app itself — the one-tap path to start it
     * again — or this app when the bridge app cannot be opened.
     */
    fun postBridgeStoppedNotification(bridge: Bridge) {
        if (!notificationsAllowed()) return
        val target = context.packageManager
            .getLaunchIntentForPackage(bridge.packageName)
            ?: Intent(context, MainActivity::class.java)
        target.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val openBridge = PendingIntent.getActivity(
            context,
            1,
            target,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("CleanBot — ${bridge.displayName} stopped")
            .setContentText(
                "${bridge.displayName} is not running after the reboot. " +
                    "Tap to open it and start it again.",
            )
            .setContentIntent(openBridge)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(BRIDGE_NOTIFICATION_ID, notification)
    }
}

/** The notification channel for reminders and bridge notices.
 *  Created once when the app starts. */
fun createReminderChannel(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val channel = NotificationChannel(
        ReminderScheduler.CHANNEL_ID,
        "CleanBot reminders",
        NotificationManager.IMPORTANCE_DEFAULT,
    ).apply {
        description = "Re-scan reminders and bridge-stopped notices."
    }
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    manager.createNotificationChannel(channel)
}
