package app.muse.cleanbot.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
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

/**
 * Phase 8 — Log and restore. A persistent in-app removal log (date,
 * batch, package, friendly name, reason, risk, restored or not) and an
 * Uninstalled list with restore-one and restore-all.
 *
 * A factory reset is the last resort and is stated as such: it restores
 * everything, and it wipes the phone.
 */
@Composable
fun LogScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val log by viewModel.log.collectAsState()
    var message by remember { mutableStateOf("") }

    // Build 2 (v0.2.0): export and import the removal log as JSON.
    // Saving uses the storage-access framework: the user picks where
    // the file goes, no storage permission needed.
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.writeTextToUri(uri, viewModel.exportLogJson()) { ok ->
                message = if (ok) "Removal log saved." else "Could not save the log."
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.readTextFromUri(uri) { text ->
                if (text == null) {
                    message = "Could not read that file."
                } else {
                    viewModel.importLogText(text) { message = it }
                }
            }
        }
    }

    ScreenColumn(modifier) {
        PhaseHeading(
            "Removal log and restore",
            "Every removal is recorded here with its date, batch, reason, " +
                "and risk. Restore one app, or restore them all.",
        )
        OutlinedButton(
            onClick = { exportLauncher.launch("cleanbot-removal-log.json") },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Export removal log") }
        OutlinedButton(
            onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Import removal log") }
        Text(
            "Export saves the log as JSON, so it can be kept outside " +
                "the app or moved to another phone. Import adds entries " +
                "that are not already in the log — duplicates are skipped.",
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
        )
        if (log.isEmpty()) {
            Text("Nothing has been removed yet.")
        } else {
            Button(
                onClick = {
                    viewModel.restoreAll { count ->
                        message = "Restored $count app(s)."
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Restore all") }
            if (message.isNotBlank()) Text(message)
            for (entry in log) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    androidx.compose.foundation.layout.Column(modifier = Modifier.padding(12.dp)) {
                        Text(entry.friendlyName, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge)
                        Text(entry.packageName, style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                        Text(
                            "${entry.date} · batch ${entry.batch} · ${if (entry.restored) "restored" else "removed"}",
                            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                        )
                        Text(entry.reason, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
                        Text("Risk: ${entry.risk}", style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                        if (!entry.restored) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.restoreOne(entry.packageName) { ok ->
                                        message = if (ok) "Restored ${entry.friendlyName}."
                                        else "Restore failed for ${entry.friendlyName}."
                                    }
                                },
                            ) { Text("Restore this app") }
                        }
                    }
                }
            }
        }
        WarningCard(
            "Last resort only: a factory reset restores everything that was " +
                "removed — and wipes the phone. Use it only if the phone will " +
                "not boot or cannot be fixed by restoring apps one by one.",
        )
        NavRow(
            viewModel = viewModel,
            onNext = { viewModel.goTo(Phase.CLOSEDOWN) },
            nextLabel = "Continue to close-down",
            previous = Phase.RESCAN,
        )
    }
}
