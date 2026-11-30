package app.muse.cleanbot

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.muse.cleanbot.data.Phase
import app.muse.cleanbot.data.ShizukuManager
import app.muse.cleanbot.ui.ApplyScreen
import app.muse.cleanbot.ui.ApproveScreen
import app.muse.cleanbot.ui.BackupScreen
import app.muse.cleanbot.ui.CloseDownScreen
import app.muse.cleanbot.ui.InterviewScreen
import app.muse.cleanbot.ui.LogScreen
import app.muse.cleanbot.ui.RescanScreen
import app.muse.cleanbot.ui.ReviewScreen
import app.muse.cleanbot.ui.ScanScreen
import app.muse.cleanbot.ui.SecurityAuditScreen
import app.muse.cleanbot.ui.ShizukuScreen

/**
 * Single Activity. Navigation is a simple phase state machine held in the
 * ViewModel — no navigation library, to keep dependencies low.
 *
 * Build 3 (v0.2.0): two banners sit above the phase screens. One says
 * the bridge stopped — it must be re-started after every reboot, so
 * the user is told the moment the app opens, with the one-tap path to
 * restart it. The other says a re-scan reminder is due. Neither banner
 * shows on the screen that already explains the same thing.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: AppViewModel by viewModels()

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { viewModel.refreshNotificationsAllowed() }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                val phase by viewModel.phase.collectAsState()
                val shizukuState by viewModel.shizukuState.collectAsState()
                val bridge by viewModel.bridge.collectAsState()
                val reminderDue by viewModel.reminderDue.collectAsState()
                val notificationRequests by viewModel.notificationPermissionRequests.collectAsState()

                // One system dialog per request from the ViewModel.
                // Below Android 13 there is no runtime notification
                // permission, so nothing is launched there.
                LaunchedEffect(notificationRequests) {
                    if (notificationRequests > 0 &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    ) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    topBar = {
                        TopAppBar(title = { Text("CleanBot") })
                    },
                ) { padding ->
                    Column(modifier = Modifier.padding(padding)) {
                        if (shizukuState == ShizukuManager.State.INSTALLED_NOT_RUNNING &&
                            phase != Phase.SHIZUKU
                        ) {
                            BridgeStoppedBanner(
                                bridgeName = bridge.displayName,
                                onOpenBridge = { viewModel.openBridgeApp() },
                                onSetup = { viewModel.goTo(Phase.SHIZUKU) },
                            )
                        }
                        if (reminderDue && phase != Phase.RESCAN) {
                            ReminderDueBanner(
                                onRescan = { viewModel.goTo(Phase.RESCAN) },
                                onLater = { viewModel.snoozeReminder() },
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            val modifier = Modifier.fillMaxSize()
                            when (phase) {
                                Phase.INTERVIEW -> InterviewScreen(viewModel, modifier)
                                Phase.BACKUP -> BackupScreen(viewModel, modifier)
                                Phase.SHIZUKU -> ShizukuScreen(viewModel, modifier)
                                Phase.SCAN -> ScanScreen(viewModel, modifier)
                                Phase.SECURITY -> SecurityAuditScreen(viewModel, modifier)
                                Phase.REVIEW -> ReviewScreen(viewModel, modifier)
                                Phase.APPROVE -> ApproveScreen(viewModel, modifier)
                                Phase.APPLY -> ApplyScreen(viewModel, modifier)
                                Phase.RESCAN -> RescanScreen(viewModel, modifier)
                                Phase.LOG -> LogScreen(viewModel, modifier)
                                Phase.CLOSEDOWN -> CloseDownScreen(viewModel, modifier)
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshShizukuState()
        viewModel.refreshReminderDue()
        viewModel.refreshNotificationsAllowed()
    }
}

@Composable
private fun BridgeStoppedBanner(
    bridgeName: String,
    onOpenBridge: () -> Unit,
    onSetup: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth().padding(16.dp, 12.dp, 16.dp, 0.dp)) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                "$bridgeName stopped — it must be started again after every reboot.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Button(
                onClick = onOpenBridge,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Open $bridgeName to restart it") }
            OutlinedButton(
                onClick = onSetup,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Bridge setup") }
        }
    }
}

@Composable
private fun ReminderDueBanner(
    onRescan: () -> Unit,
    onLater: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth().padding(16.dp, 12.dp, 16.dp, 0.dp)) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                "Time for a re-scan — it has been a while since your last one.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Button(
                onClick = onRescan,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Go to re-scan") }
            OutlinedButton(
                onClick = onLater,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Remind me later") }
        }
    }
}
