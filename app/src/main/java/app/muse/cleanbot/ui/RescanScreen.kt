package app.muse.cleanbot.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.muse.cleanbot.AppViewModel
import app.muse.cleanbot.data.Phase
import app.muse.cleanbot.data.TestChecklist
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Phase 7 — Re-scan and test. After a reboot (the bridge must be
 * re-started after every reboot), re-scan and show only the
 * differences: apps that came back after sign-in or updates, new
 * items, and confirmation that everything named in the interview is
 * still present.
 *
 * Build 3 (v0.2.0): the re-scan reminder lives here — switch it on,
 * pick how often, and the app reminds you to re-scan. When a scan
 * finds an app that came back on its own, it is listed by name.
 */
@Composable
fun RescanScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val scan by viewModel.scan.collectAsState()
    val saved by viewModel.testChecklist.collectAsState()
    var checklist by remember(saved) { mutableStateOf(saved) }
    val interview by viewModel.interview.collectAsState()
    val reminder by viewModel.reminder.collectAsState()
    val reminderDue by viewModel.reminderDue.collectAsState()
    val returnedApps by viewModel.returnedApps.collectAsState()
    val notificationsAllowed by viewModel.notificationsAllowed.collectAsState()

    ScreenColumn(modifier) {
        PhaseHeading(
            "Re-scan and test",
            "Reboot first, then start the bridge again — it must be re-started " +
                "after every reboot. Re-scan and compare: apps that came back " +
                "after sign-in or updates, new items, and confirmation that " +
                "everything named in the interview is still present.",
        )
        WarningCard(
            "Some apps come back on their own after a Google sign-in or a " +
                "system update. If one returns, decide it again in the review " +
                "table — do not assume it is safe to leave.",
        )
        Button(
            onClick = { viewModel.runScan() },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Re-scan now") }
        scan?.let {
            Text("Current scan: ${it.total} packages, ${it.uninstalledCount} uninstalled for this user.")
        }
        if (returnedApps.isNotEmpty()) {
            androidx.compose.material3.Card(modifier = Modifier.fillMaxWidth()) {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.padding(12.dp),
                ) {
                    Text(
                        "These apps came back on their own:",
                        style = androidx.compose.material3.MaterialTheme.typography.bodyLarge,
                    )
                    for (entry in returnedApps) {
                        Text(
                            "• ${entry.friendlyName} (${entry.packageName}) — removed ${entry.date}, batch ${entry.batch}",
                            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Text(
                        "Decide each one again in the review table — do not " +
                            "assume it is safe to leave.",
                        style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
        if (interview.dailyApps.isNotBlank()) {
            Text("Interview-named apps that must still be present: ${interview.dailyApps}")
        }

        PhaseHeading(
            "Re-scan reminders",
            "Apps come back after updates, so a re-scan is worth " +
                "scheduling. When the reminder is due you get a notification " +
                "and a note in the app itself.",
        )
        if (reminderDue) {
            WarningCard(
                "Time for a re-scan — it has been a while since your last " +
                    "one. Re-scan now, or remind me later.",
            )
            OutlinedButton(
                onClick = { viewModel.snoozeReminder() },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Remind me later") }
        }
        CheckRow(
            "Remind me to re-scan",
            if (reminder.enabled && reminder.nextDueMillis > 0L) {
                "Next reminder: " + SimpleDateFormat("MMM d, yyyy", Locale.US)
                    .format(Date(reminder.nextDueMillis))
            } else "Pick how often below.",
            reminder.enabled,
        ) { on -> viewModel.setReminder(on, reminder.intervalDays) }
        if (reminder.enabled) {
            Text("How often?")
            for ((days, label) in listOf(7L to "Every week", 14L to "Every two weeks", 30L to "Every month")) {
                OutlinedButton(
                    onClick = { viewModel.setReminder(true, days) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text((if (reminder.intervalDays == days) "✓ " else "") + label)
                }
            }
            if (!notificationsAllowed) {
                Text(
                    "Notifications are off, so the reminder will only " +
                        "appear in the app — turn notifications on to get " +
                        "it as a notification too.",
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                )
                OutlinedButton(
                    onClick = { viewModel.askForNotificationPermission() },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Turn on notifications") }
            }
        }

        PhaseHeading("Test checklist", "Work through every item on the phone itself.")
        for ((label, checked) in checklist.asList()) {
            CheckRow(label, "", checked) { on ->
                checklist = setTestValue(checklist, label, on)
                viewModel.saveTestChecklist(checklist)
            }
        }

        NavRow(
            viewModel = viewModel,
            onNext = { viewModel.goTo(Phase.LOG) },
            nextLabel = "Continue to removal log",
            previous = Phase.APPLY,
        )
    }
}

private fun setTestValue(checklist: TestChecklist, label: String, value: Boolean): TestChecklist =
    when (label) {
        "Outgoing call" -> checklist.copy(outgoingCall = value)
        "Incoming call" -> checklist.copy(incomingCall = value)
        "SMS sent" -> checklist.copy(smsSent = value)
        "SMS received" -> checklist.copy(smsReceived = value)
        "Mobile data" -> checklist.copy(mobileData = value)
        "Wi-Fi" -> checklist.copy(wifi = value)
        "Camera" -> checklist.copy(camera = value)
        "Gallery" -> checklist.copy(gallery = value)
        "Alarm" -> checklist.copy(alarm = value)
        "Torch" -> checklist.copy(torch = value)
        "Every interview-named app opened and signed in" -> checklist.copy(interviewAppsOpened = value)
        "Notifications arrive" -> checklist.copy(notificationsArrive = value)
        "Fingerprint / face unlock" -> checklist.copy(biometricUnlock = value)
        "Contactless payments (if used)" -> checklist.copy(contactlessPayments = value)
        "Bluetooth" -> checklist.copy(bluetooth = value)
        "Play Store downloads and updates" -> checklist.copy(playStoreWorks = value)
        else -> checklist
    }
