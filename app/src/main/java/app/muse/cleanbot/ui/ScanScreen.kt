package app.muse.cleanbot.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import app.muse.cleanbot.AppViewModel
import app.muse.cleanbot.data.Phase

/**
 * Phase 3 — Deep scan via the Shizuku API. Lists ALL packages — system,
 * user, disabled, and previously uninstalled — with installer, version,
 * install date, and enabled state.
 *
 * Build 1 (v0.2.0): when usage access is granted, each row also carries
 * size, foreground time, and data use for the last 7 days. Usage access
 * is optional — the scan works without it, and the rows say so instead
 * of showing a number. Grant it in Settings > Special app access >
 * Usage access; the button below opens that screen.
 */
@Composable
fun ScanScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val scan by viewModel.scan.collectAsState()
    val progress by viewModel.scanProgress.collectAsState()
    val error by viewModel.scanError.collectAsState()
    val usageAccessGranted by viewModel.usageAccessGranted.collectAsState()
    val context = LocalContext.current

    ScreenColumn(modifier) {
        PhaseHeading(
            "Deep scan",
            "The scan runs through Shizuku, so it sees every package — " +
                "including disabled ones and ones already uninstalled for " +
                "this user. Nothing is removed by scanning.",
        )

        if (usageAccessGranted) {
            Text(
                "Usage access granted — the scan also collects each app's " +
                    "size, foreground time, and data use for the last 7 days. " +
                    "Foreground time is the battery-use proxy: Android does " +
                    "not let apps read per-app background battery directly.",
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
            )
        } else {
            Text(
                "Usage access is off, so size, battery use, and data use " +
                    "will show as \"not available\" in the review table. " +
                    "The scan still works without it.",
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
            )
            OutlinedButton(
                onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS),
                    )
                    viewModel.refreshUsageAccess()
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Grant usage access (opens Settings)") }
        }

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
            val withUsage = result.packages.count { it.sizeBytes >= 0 }
            Text(
                if (withUsage > 0) "Usage data collected for $withUsage of ${result.total} apps."
                else "No usage data collected — grant usage access and scan again to see size, battery use, and data use per app."
            )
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
