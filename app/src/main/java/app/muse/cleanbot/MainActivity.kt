package app.muse.cleanbot

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import app.muse.cleanbot.data.Phase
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
 */
class MainActivity : ComponentActivity() {

    private val viewModel: AppViewModel by viewModels()

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                val phase by viewModel.phase.collectAsState()
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    topBar = {
                        TopAppBar(title = { Text("CleanBot") })
                    },
                ) { padding ->
                    val modifier = Modifier.padding(padding)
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

    override fun onResume() {
        super.onResume()
        viewModel.refreshShizukuState()
    }
}
