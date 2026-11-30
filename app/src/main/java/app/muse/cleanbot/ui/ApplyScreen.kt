package app.muse.cleanbot.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
 * For dangerous items, the user is guided to revoke device admin,
 * accessibility, notification access, or VPN first in Settings,
 * and only then remove the app.
 */
@Composable
fun ApplyScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val approved = viewModel.approvedList()
    val results by viewModel.applyResults.collectAsState()
    val applying by viewModel.applying.collectAsState()

    ScreenColumn(modifier) {
        PhaseHeading(
            "Apply — small batches",
            "Removals run in batches of five. After each batch, the app " +
                "checks the launcher is still alive and stops if it is not. " +
                "Ads and useless apps go first, then telemetry, then the rest.",
        )
        WarningCard(
            "Dangerous items first: if an app holds device admin, " +
                "accessibility, notification access, or a VPN, revoke that " +
                "access in Settings before removing it. The security audit " +
                "screen shows where each one lives.",
        )
        Text("${approved.size} app(s) approved.")
        Button(
            onClick = { viewModel.applyApproved(batchSize = 5) },
            enabled = approved.isNotEmpty() && !applying,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (applying) "Removing…" else "Remove this batch") }
        if (applying) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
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
