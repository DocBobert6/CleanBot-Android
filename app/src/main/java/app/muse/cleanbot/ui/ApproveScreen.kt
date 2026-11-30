package app.muse.cleanbot.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.muse.cleanbot.AppViewModel
import app.muse.cleanbot.data.Phase

/**
 * Phase 5 — Approve. Shows the final removal list only. The app proceeds
 * only on an explicit yes covering exactly this list — nothing else.
 */
@Composable
fun ApproveScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val approved = viewModel.approvedList()

    ScreenColumn(modifier) {
        PhaseHeading(
            "Approve the final list",
            "This is the exact list that will be removed — nothing else. " +
                "Saying yes here approves only these apps, in small batches.",
        )
        if (approved.isEmpty()) {
            Text("Nothing is marked Remove. Go back to the review table to mark items, or finish with nothing removed.")
        } else {
            Text("${approved.size} app(s) will be removed for this user:")
            for (pkg in approved) {
                androidx.compose.material3.Card(modifier = Modifier.fillMaxWidth()) {
                    androidx.compose.foundation.layout.Column(modifier = Modifier.padding(12.dp)) {
                        Text(pkg.label, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge)
                        Text(pkg.packageName, style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                        Text(pkg.reason, style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        NavRow(
            viewModel = viewModel,
            onNext = { viewModel.goTo(Phase.APPLY) },
            nextLabel = "Yes — remove exactly this list",
            nextEnabled = approved.isNotEmpty(),
            previous = Phase.REVIEW,
        )
    }
}
