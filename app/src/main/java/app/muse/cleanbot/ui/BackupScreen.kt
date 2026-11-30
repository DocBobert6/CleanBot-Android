package app.muse.cleanbot.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.muse.cleanbot.AppViewModel
import app.muse.cleanbot.data.BackupChecklist
import app.muse.cleanbot.data.Phase

/**
 * Phase 1 — Backup gate. BLOCKING: no progress to scan or removal until
 * every item below is confirmed. This screen cannot be skipped.
 */
@Composable
fun BackupScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val saved by viewModel.backup.collectAsState()
    var checklist by remember(saved) { mutableStateOf(saved) }

    ScreenColumn(modifier) {
        PhaseHeading(
            "Backup — do this first",
            "Nothing is scanned for removal until your backup is confirmed. " +
                "Removal here is reversible, but a backup is still the safety net.",
        )
        WarningCard(
            "This step is blocking on purpose. Confirm each item honestly — " +
                "the app cannot check your backups for you.",
        )
        CheckRow(
            "Google backup is current",
            "Settings > System > Backup. Check the last backup date.",
            checklist.googleBackup,
        ) { checklist = checklist.copy(googleBackup = it) }
        CheckRow(
            "Photos and videos are backed up",
            "Check your photo backup app shows a recent, complete backup.",
            checklist.photosBackedUp,
        ) { checklist = checklist.copy(photosBackedUp = it) }
        CheckRow(
            "WhatsApp chat backup is done",
            "Only needed if you use WhatsApp. Check its backup date in its settings.",
            checklist.whatsappBackedUp,
        ) { checklist = checklist.copy(whatsappBackedUp = it) }
        CheckRow(
            "Manufacturer backup, if present",
            "If your phone maker offers its own backup, confirm it too — or confirm there is none.",
            checklist.manufacturerBackup,
        ) { checklist = checklist.copy(manufacturerBackup = it) }
        CheckRow(
            "2FA / authenticator codes and banking / ID credentials are at hand",
            "Make sure you can sign back in to every important account before anything changes.",
            checklist.credentialsAtHand,
        ) { checklist = checklist.copy(credentialsAtHand = it) }

        NavRow(
            viewModel = viewModel,
            onNext = {
                viewModel.saveBackup(checklist)
                viewModel.goTo(Phase.SHIZUKU)
            },
            nextLabel = "Backup confirmed — continue",
            nextEnabled = checklist.allConfirmed,
            previous = Phase.INTERVIEW,
        )
        if (!checklist.allConfirmed) {
            androidx.compose.material3.Text(
                "All five items must be confirmed before you can continue.",
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
            )
        }
    }
}
