package app.muse.cleanbot.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlin.concurrent.thread

/**
 * Build 3 (v0.2.0) — after a reboot: re-schedule the re-scan
 * reminder alarm (alarms do not survive a reboot) and check whether
 * the chosen bridge came back. The binder can lag the process start,
 * so the check polls briefly; if the bridge is still not running
 * after that, a notification goes out (when allowed) — and the
 * in-app banner shows the same thing on the next launch either way.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val appContext = context.applicationContext
        val pendingResult = goAsync()
        thread {
            try {
                val store = AppStore(appContext)
                val reminder = runBlocking { store.reminder.first() }
                if (reminder.enabled) {
                    ReminderScheduler(appContext).schedule(reminder)
                }
                val bridge = Bridge.fromStoredName(
                    runBlocking { store.bridge.first() },
                ) ?: Bridge.SHIZUKU
                val manager = ShizukuManager(appContext)
                manager.selectedBridge = bridge
                if (!manager.isInstalled(bridge.packageName)) return@thread
                var running = false
                for (i in 0 until 5) {
                    if (manager.isRunning()) {
                        running = true
                        break
                    }
                    Thread.sleep(1000)
                }
                if (!running) {
                    ReminderScheduler(appContext).postBridgeStoppedNotification(bridge)
                }
            } catch (_: Exception) {
                // Never crash the boot receiver.
            } finally {
                pendingResult.finish()
            }
        }
    }
}
