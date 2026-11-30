package app.muse.cleanbot.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.concurrent.thread

/**
 * Build 3 (v0.2.0) — fires when a scheduled re-scan reminder comes
 * due. Posts the notification (only when notifications are allowed);
 * the due state itself lives in DataStore and is shown in the app
 * whether or not the notification went out.
 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ReminderScheduler.ACTION_RESCAN_REMINDER) return
        val pendingResult = goAsync()
        thread {
            try {
                val store = AppStore(context.applicationContext)
                val reminder = runBlocking { store.reminder.first() }
                if (isReminderDue(reminder, System.currentTimeMillis())) {
                    ReminderScheduler(context.applicationContext).postReminderNotification()
                }
            } catch (_: Exception) {
                // A reminder must never crash the receiver; the in-app
                // due banner is the backstop.
            } finally {
                pendingResult.finish()
            }
        }
    }
}
