package app.muse.cleanbot.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.muse.cleanbot.AppViewModel
import app.muse.cleanbot.data.Phase
import app.muse.cleanbot.data.ShizukuManager

/**
 * Phase 2 — Shizuku ready. Detects whether Shizuku is installed and
 * running, guides the user through wireless debugging pairing, and
 * offers Canta, Hail, and App Manager as separate installs.
 *
 * Stated plainly here and in the README: Shizuku and Canta cannot be
 * bundled inside this APK. They are separate apps with separate
 * signatures, and Shizuku must run as its own server process.
 */
@Composable
fun ShizukuScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.shizukuState.collectAsState()
    val manager = viewModel.shizuku

    ScreenColumn(modifier) {
        PhaseHeading(
            "Shizuku ready",
            "Shizuku lets this app use system-level package functions with " +
                "ADB-level privilege, without root. For Android 17 on the " +
                "Pixel 10a, use the thedjchi fork, version 13.7.0. The " +
                "original Shizuku 13.6.0 is not an option for this phone — " +
                "it predates Android 17.",
        )
        WarningCard(
            "Shizuku and Canta cannot be bundled inside this app. They are " +
                "separate apps with separate signatures, and Shizuku must run " +
                "as its own server process. Install them from their own releases.",
        )
        when (state) {
            ShizukuManager.State.NOT_INSTALLED -> {
                Text("Shizuku is not installed.")
                Text(
                    "Install the thedjchi Shizuku 13.7.0 release from its " +
                        "GitHub releases page, then come back here.",
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                )
                Button(
                    onClick = { manager.openInstallPage(ShizukuManager.SHIZUKU_FORK_RELEASES_URL) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Install Shizuku 13.7.0 (thedjchi)") }
            }
            ShizukuManager.State.INSTALLED_NOT_RUNNING -> {
                Text("Shizuku is installed but not running.")
                Text(
                    "Start it with wireless debugging — no computer needed:\n" +
                        "1. Settings > System > Developer options.\n" +
                        "2. Turn on Wireless debugging.\n" +
                        "3. In the Shizuku app, tap Start, then Pairing, and enter the pairing code.\n" +
                        "4. Come back here. After every reboot, Shizuku must be started again.",
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                )
                Button(
                    onClick = { manager.openShizukuApp() },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Open Shizuku") }
            }
            ShizukuManager.State.RUNNING_NO_PERMISSION -> {
                Text("Shizuku is running, but this app has no permission yet.")
                Button(
                    onClick = { manager.requestPermission() },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Ask Shizuku for permission") }
                Text(
                    "A Shizuku dialog will ask you to allow this app. " +
                        "Allow it, then continue.",
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                )
            }
            ShizukuManager.State.READY -> {
                Text("Shizuku is running and this app is allowed. Ready to scan.")
            }
        }
        OutlinedButton(
            onClick = { viewModel.refreshShizukuState() },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Check again") }

        PhaseHeading(
            "Companion apps (separate installs)",
            "Each of these is its own app. Install only the ones you want.",
        )
        CompanionRow("Canta — on-device remover", "Removes preinstalled apps for this user, with an Uninstalled tab to restore them.", manager.isInstalled(ShizukuManager.CANTA_PACKAGE)) {
            manager.openInstallPage(ShizukuManager.CANTA_URL)
        }
        CompanionRow("Hail — freeze instead of remove", "Freezes or disables apps instead of uninstalling them. Use it for uncertain items.", manager.isInstalled(ShizukuManager.HAIL_PACKAGE)) {
            manager.openInstallPage(ShizukuManager.HAIL_URL)
        }
        CompanionRow("App Manager — deeper inspection", "Shows installer, version, and install date for a package that needs a closer look.", manager.isInstalled(ShizukuManager.APP_MANAGER_PACKAGE)) {
            manager.openInstallPage(ShizukuManager.APP_MANAGER_URL)
        }

        NavRow(
            viewModel = viewModel,
            onNext = { viewModel.goTo(Phase.SCAN) },
            nextLabel = "Continue to scan",
            nextEnabled = state == ShizukuManager.State.READY,
            previous = Phase.BACKUP,
        )
    }
}

@Composable
private fun CompanionRow(
    title: String,
    detail: String,
    installed: Boolean,
    onInstall: () -> Unit,
) {
    androidx.compose.material3.Card(modifier = Modifier.fillMaxWidth()) {
        androidx.compose.foundation.layout.Column(
            modifier = Modifier.padding(12.dp),
        ) {
            Text(title, style = androidx.compose.material3.MaterialTheme.typography.bodyLarge)
            Text(detail, style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
            Text(
                if (installed) "Installed" else "Not installed",
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
            )
            if (!installed) {
                OutlinedButton(onClick = onInstall) { Text("Install page") }
            }
        }
    }
}
