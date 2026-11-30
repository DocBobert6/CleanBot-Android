package app.muse.cleanbot.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.muse.cleanbot.AppViewModel
import app.muse.cleanbot.data.Phase
import app.muse.cleanbot.data.TestChecklist

/**
 * Phase 7 — Re-scan and test. After a reboot (the bridge must be
 * re-started after every reboot), re-scan and show only the
 * differences: apps that came back after sign-in or updates, new
 * items, and confirmation that everything named in the interview is
 * still present.
 */
@Composable
fun RescanScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val scan by viewModel.scan.collectAsState()
    val saved by viewModel.testChecklist.collectAsState()
    var checklist by remember(saved) { mutableStateOf(saved) }
    val interview by viewModel.interview.collectAsState()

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
        if (interview.dailyApps.isNotBlank()) {
            Text("Interview-named apps that must still be present: ${interview.dailyApps}")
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
