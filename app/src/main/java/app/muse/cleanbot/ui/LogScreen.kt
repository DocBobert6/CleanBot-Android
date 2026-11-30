package app.muse.cleanbot.ui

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

    ScreenColumn(modifier) {
        PhaseHeading(
            "Removal log and restore",
            "Every removal is recorded here with its date, batch, reason, " +
                "and risk. Restore one app, or restore them all.",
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
