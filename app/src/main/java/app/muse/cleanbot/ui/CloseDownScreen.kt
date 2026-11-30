package app.muse.cleanbot.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import app.muse.cleanbot.AppViewModel
import app.muse.cleanbot.data.Phase

/**
 * Close-down. At the end, the user is prompted to turn wireless
 * debugging off and stop the bridge (Shizuku or Shevery).
 */
@Composable
fun CloseDownScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val log by viewModel.log.collectAsState()
    val bridge by viewModel.bridge.collectAsState()
    val removed = log.count { !it.restored }

    ScreenColumn(modifier) {
        PhaseHeading(
            "Close down",
            "The clean is done. $removed app(s) removed and still uninstalled. " +
                "Finish by closing the door you opened to do the work.",
        )
        CheckRow(
            "Turn wireless debugging off",
            "Settings > System > Developer options > Wireless debugging.",
            checked = false,
            onChange = {},
        )
        CheckRow(
            "Stop ${bridge.displayName}",
            "Open the ${bridge.displayName} app and stop the service. It will need to be started again after the next reboot if you clean again.",
            checked = false,
            onChange = {},
        )
        Text(
            "If anything misbehaves later, open the removal log and restore " +
                "the last batch first. A factory reset is the last resort.",
            style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
        )
        Button(
            onClick = { viewModel.goTo(Phase.INTERVIEW) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Start a new clean") }
        NavRow(viewModel = viewModel, onNext = null, previous = Phase.LOG)
    }
}
