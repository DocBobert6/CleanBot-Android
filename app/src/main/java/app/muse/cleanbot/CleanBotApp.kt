package app.muse.cleanbot

import android.app.Application
import app.muse.cleanbot.data.createReminderChannel

class CleanBotApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Build 3 (v0.2.0): the channel for re-scan reminders and
        // bridge-stopped notices. Creating it here means it exists
        // before any receiver or screen posts to it.
        createReminderChannel(this)
    }
}
