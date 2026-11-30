package app.muse.cleanbot.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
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
 * Phase 6 — Apply in small batches via Shizuku. Uninstall is for the
 * current user only, reversible, with no root, no bootloader unlock, and
 * no flashing. Ads and useless apps first, then telemetry, then the rest.
 * After each batch the app checks that the launcher is still alive.
 *
 * Build 3 (v0.2.0): one batch at a time. Before EVERY batch — not
 * just the first — the user confirms the backup is still current,
 * because a backup from last week may not cover this week's photos
 * and chats. After each batch, an undo prompt offers to restore
 * that batch.
 *
 * For dangerous items, the user is guided to revoke device admin,
 * accessibility, notification access, or VPN first in Settings,
 * and only then remove the app.
 */
@Composable
fun ApplyScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val approved = viewModel.approvedList()
    val remaining by viewModel.remainingToApply.collectAsState()
    val results by viewModel.applyResults.collectAsState()
    val applying by viewModel.applying.collectAsState()
    val halted by viewModel.applyHalted.collectAsState()
    val lastBatch by viewModel.lastBatch.collectAsState()
    val undoMessage by viewModel.undoMessage.collectAsState()
    val batchesApplied by viewModel.batchesApplied.collectAsState()

    // The per-batch backup confirmation resets after every batch, so
    // the user is asked again — fresh — for the next one.
    var backupConfirmed by remember(batchesApplied) { mutableStateOf(false) }

    ScreenColumn(modifier) {
        PhaseHeading(
            "Apply — small batches",
            "Removals run in batches of five, one batch at a time. " +
                "Before each batch you confirm the backup is still " +
                "current. After each batch, the app checks the launcher " +
                "is still alive and offers to undo the batch. " +
                "Ads and useless apps go first, then telemetry, then the rest.",
        )
        WarningCard(
            "Dangerous items first: if an app holds device admin, " +
                "accessibility, notification access, or a VPN, revoke that " +
                "access in Settings before removing it. The security audit " +
                "screen shows where each one lives.",
        )
        Text("${approved.size} app(s) approved.")
        if (remaining.isEmpty() && batchesApplied == 0) {
            Button(
                onClick = { viewModel.beginApply() },
                enabled = approved.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Start removing") }
        } else if (remaining.isNotEmpty() && !halted) {
            CheckRow(
                "My backup is still current",
                "Confirmed just now, for this batch — a backup from last " +
                    "week may not cover this week's photos and chats.",
                backupConfirmed,
            ) { backupConfirmed = it }
            Button(
                onClick = { viewModel.applyNextBatch(batchSize = 5) },
                enabled = !applying && backupConfirmed,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    if (applying) "Removing…"
                    else "Remove next batch (${minOf(5, remaining.size)} of ${remaining.size} left)",
                )
            }
            if (!backupConfirmed && !applying) {
                Text(
                    "Tick the backup confirmation above to remove the next batch.",
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (halted) {
            WarningCard(
                "Stopped: the launcher did not answer after the last batch. " +
                    "Restore the batch below before going on — do not apply more.",
            )
        }
        if (remaining.isEmpty() && batchesApplied > 0 && !halted) {
            Text("All batches applied.")
        }
        if (applying) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        lastBatch?.let { batch ->
            val removedCount = batch.packages.count { it.removed }
            if (removedCount > 0) {
                androidx.compose.material3.Card(modifier = Modifier.fillMaxWidth()) {
                    androidx.compose.foundation.layout.Column(
                        modifier = Modifier.padding(12.dp),
                    ) {
                        Text(
                            "Batch ${batch.batchNumber} removed $removedCount app(s).",
                            style = androidx.compose.material3.MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            "Changed your mind? Undo restores every app " +
                                "that batch actually removed.",
                            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                        )
                        OutlinedButton(
                            onClick = { viewModel.undoLastBatch() },
                            enabled = !applying,
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Undo this batch") }
                        Text(
                            "If an app cannot be restored directly, restore " +
                                "it from the removal log or Canta's Uninstalled tab.",
                            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
        undoMessage?.let { Text(it) }
        val succeeded = results.count { it.success && it.packageName.isNotBlank() }
        val failed = results.count { !it.success }
        if (results.isNotEmpty()) {
            Text("Done: $succeeded removed, $failed failed or stopped.")
            for (result in results) {
                androidx.compose.material3.Card(modifier = Modifier.fillMaxWidth()) {
                    androidx.compose.foundation.layout.Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            result.friendlyName.ifBlank { result.packageName },
                            style = androidx.compose.material3.MaterialTheme.typography.bodyLarge,
                        )
                        if (result.packageName.isNotBlank()) {
                            Text(result.packageName, style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                        }
                        Text(result.message, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        NavRow(
            viewModel = viewModel,
            onNext = { viewModel.goTo(Phase.RESCAN) },
            nextLabel = "Continue to re-scan",
            nextEnabled = !applying,
            previous = Phase.APPROVE,
        )
    }
}
