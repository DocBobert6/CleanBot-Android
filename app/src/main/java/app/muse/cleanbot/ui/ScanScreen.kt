package app.muse.cleanbot.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import app.muse.cleanbot.AppViewModel
import app.muse.cleanbot.data.Phase

/**
 * Phase 3 — Deep scan via the Shizuku API. Lists ALL packages — system,
 * user, disabled, and previously uninstalled — with installer, version,
 * install date, and enabled state.
 */
@Composable
fun ScanScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val scan by viewModel.scan.collectAsState()
    val progress by viewModel.scanProgress.collectAsState()
    val error by viewModel.scanError.collectAsState()

    ScreenColumn(modifier) {
        PhaseHeading(
            "Deep scan",
            "The scan runs through Shizuku, so it sees every package — " +
                "including disabled ones and ones already uninstalled for " +
                "this user. Nothing is removed by scanning.",
        )
        Button(
            onClick = { viewModel.runScan() },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (scan == null) "Start full scan" else "Scan again") }

        if (progress > 0f && progress < 1f) {
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            Text("Scanning… ${(progress * 100).toInt()}%")
        }
        error?.let { Text("Scan failed: $it") }

        scan?.let { result ->
            Text("Total packages: ${result.total}")
            Text("User apps: ${result.userCount}")
            Text("System packages: ${result.systemCount}")
            Text("Already uninstalled for this user: ${result.uninstalledCount}")
            Text("Flagged for review: ${result.dangerousCount}")
            NavRow(
                viewModel = viewModel,
                onNext = { viewModel.goTo(Phase.SECURITY) },
                nextLabel = "Continue to security audit",
                previous = Phase.SHIZUKU,
            )
        } ?: run {
            NavRow(viewModel = viewModel, onNext = null, previous = Phase.SHIZUKU)
        }
    }
}
