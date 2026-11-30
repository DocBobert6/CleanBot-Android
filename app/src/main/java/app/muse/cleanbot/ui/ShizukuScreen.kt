package app.muse.cleanbot.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.muse.cleanbot.AppViewModel
import app.muse.cleanbot.data.Bridge
import app.muse.cleanbot.data.Phase
import app.muse.cleanbot.data.ShizukuManager

/**
 * Phase 3 — Bridge ready. CleanBot works with EITHER Shizuku or Shevery
 * as its privilege bridge: both speak the same Shizuku API, so the scan
 * and removal code never knows the difference. Pick one, install it,
 * start it, and grant this app permission once.
 *
 * Stated plainly here and in the README: the bridge and Canta cannot be
 * bundled inside this app. They are separate apps with separate
 * signatures, and the bridge must run as its own server process.
 */
@Composable
fun ShizukuScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val state by viewModel.shizukuState.collectAsState()
    val bridge by viewModel.bridge.collectAsState()
    val manager = viewModel.shizuku
    // Re-check which bridges are installed whenever the bridge state
    // changes (including on resume, when the user may have installed one).
    val installed = remember(state) { viewModel.installedBridges() }

    ScreenColumn(modifier) {
        PhaseHeading(
            "Bridge ready",
            "The bridge lets this app use system-level package functions " +
                "with ADB-level privilege, without root. Pick either " +
                "Shizuku or Shevery — they do the same job, and this app " +
                "works with whichever one is running.",
        )
        WarningCard(
            "The bridge and Canta cannot be bundled inside this app. They are " +
                "separate apps with separate signatures, and the bridge must run " +
                "as its own server process. Install them from their own releases.",
        )

        Text("Choose your bridge:")
        for (candidate in Bridge.entries) {
            val isInstalled = candidate in installed
            val selected = candidate == bridge
            androidx.compose.material3.Card(modifier = Modifier.fillMaxWidth()) {
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.padding(12.dp),
                ) {
                    Text(
                        (if (selected) "✓ " else "") + candidate.displayName,
                        style = androidx.compose.material3.MaterialTheme.typography.bodyLarge,
                    )
                    Text(candidate.note, style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                    Text(
                        if (isInstalled) "Installed" else "Not installed",
                        style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    )
                    if (!selected) {
                        OutlinedButton(
                            onClick = { viewModel.selectBridge(candidate) },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Use ${candidate.displayName}") }
                    }
                    if (!isInstalled) {
                        OutlinedButton(
                            onClick = { manager.openInstallPage(candidate.releasesUrl) },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Install ${candidate.displayName}") }
                    }
                }
            }
        }

        when (state) {
            ShizukuManager.State.NOT_INSTALLED -> {
                Text("${bridge.displayName} is not installed.")
                Text(
                    "Install it from its GitHub releases page, then come back here. " +
                        "For Android 17 on the Pixel 10a, Shizuku means the thedjchi " +
                        "fork, version 13.7.0 — the original Shizuku 13.6.0 predates " +
                        "Android 17 and is not an option for this phone.",
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                )
                Button(
                    onClick = { manager.openInstallPage(bridge.releasesUrl) },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Install ${bridge.displayName}") }
            }
            ShizukuManager.State.INSTALLED_NOT_RUNNING -> {
                Text("${bridge.displayName} is installed but not running.")
                Text(
                    "Start it with wireless debugging — no computer needed:\n" +
                        "1. Settings > System > Developer options.\n" +
                        "2. Turn on Wireless debugging.\n" +
                        "3. In the ${bridge.displayName} app, tap Start, then Pairing, and enter the pairing code.\n" +
                        "4. Come back here. After every reboot, the bridge must be started again.",
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                )
                Button(
                    onClick = { manager.openBridgeApp() },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Open ${bridge.displayName}") }
                if (bridge == Bridge.SHEVERY) {
                    Text(
                        "If ${bridge.displayName} still never shows as running after " +
                            "starting it, enable Compatibility Stubs in Shevery's " +
                            "Settings — some apps check for the original Shizuku " +
                            "package name, and the stub answers that check.",
                        style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                    )
                }
            }
            ShizukuManager.State.RUNNING_NO_PERMISSION -> {
                Text("${bridge.displayName} is running, but this app has no permission yet.")
                Button(
                    onClick = { manager.requestPermission() },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Ask ${bridge.displayName} for permission") }
                Text(
                    "A ${bridge.displayName} dialog will ask you to allow this app. " +
                        "Allow it, then continue.",
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                )
            }
            ShizukuManager.State.READY -> {
                Text("${bridge.displayName} is running and this app is allowed. Ready to scan.")
            }
        }
        OutlinedButton(
            onClick = { viewModel.refreshShizukuState() },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Check again") }

        if (bridge == Bridge.SHEVERY) {
            WarningCard(
                "Shevery support is new in this build. CleanBot talks to " +
                    "Shevery through the same Shizuku API. Shevery 14.6 " +
                    "and later deprecate the Shizuku API in favour of the " +
                    "native Shevery API — if Shevery never shows as " +
                    "running after starting it, enable Compatibility " +
                    "Stubs in Shevery's Settings, then tap Check again. " +
                    "The bridge path has not yet been tested on a real " +
                    "phone with CleanBot itself.",
            )
        }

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
