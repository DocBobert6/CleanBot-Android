package app.muse.cleanbot.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.muse.cleanbot.AppViewModel
import app.muse.cleanbot.data.InterviewAnswers
import app.muse.cleanbot.data.Phase

/**
 * Phase 0 — Interview. One question at a time, then a summary.
 * The phone make, model, and Android version are filled in automatically
 * where the system reports them.
 *
 * Ground rules, shown here and enforced through the whole app:
 * no removal without explicit approval; reversible methods only;
 * when in doubt, keep or ask; never guess.
 */
@Composable
fun InterviewScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val saved by viewModel.interview.collectAsState()
    var step by remember { mutableStateOf(0) }
    var answers by remember(saved) { mutableStateOf(saved) }

    val questions = listOf(
        Triple("phoneModel", "What phone is this?", "Make, model, and Android version"),
        Triple("whoUses", "Who uses this phone?", "Just you, or shared with family?"),
        Triple("usedFor", "What is it used for?", "Work, banking, photos, games, and so on"),
        Triple("dailyApps", "Which apps do you use every day?", "Name them — these are never proposed for removal"),
        Triple("mustKeepFunctions", "What must never disappear?", "Camera, gallery, alarm, calculator, torch, FM radio, recorder, notes, calendar, contactless payments / NFC, smartwatch or earbuds, Android Auto, accessibility features"),
        Triple("preferredBrowser", "Preferred browser, SMS app, and dialer?", "Name each one you want to keep"),
        Triple("accountsServices", "Which accounts and services do you use?", "Google, banking, work, cloud storage, and so on"),
        Triple("freshOrInUse", "Is this a fresh phone or one already in use?", "Fresh out of the box, or in daily use?"),
        Triple("problems", "Any specific problems?", "Ads, notifications, slowness, battery drain, unknown apps, or anything that looks like a scam"),
    )

    fun valueFor(key: String): String = when (key) {
        "phoneModel" -> answers.phoneModel
        "whoUses" -> answers.whoUses
        "usedFor" -> answers.usedFor
        "dailyApps" -> answers.dailyApps
        "mustKeepFunctions" -> answers.mustKeepFunctions
        "preferredBrowser" -> answers.preferredBrowser
        "accountsServices" -> answers.accountsServices
        "freshOrInUse" -> answers.freshOrInUse
        "problems" -> answers.problems
        else -> ""
    }

    fun setValue(key: String, value: String) {
        answers = when (key) {
            "phoneModel" -> answers.copy(phoneModel = value)
            "whoUses" -> answers.copy(whoUses = value)
            "usedFor" -> answers.copy(usedFor = value)
            "dailyApps" -> answers.copy(dailyApps = value)
            "mustKeepFunctions" -> answers.copy(mustKeepFunctions = value)
            "preferredBrowser" -> answers.copy(preferredBrowser = value)
            "accountsServices" -> answers.copy(accountsServices = value)
            "freshOrInUse" -> answers.copy(freshOrInUse = value)
            "problems" -> answers.copy(problems = value)
            else -> answers
        }
    }

    ScreenColumn(modifier) {
        PhaseHeading(
            "Interview",
            "One question at a time. Nothing is removed on the basis of " +
                "these answers alone — they only tell the review table what must stay.",
        )
        // Pre-fill the phone line from the device so the user only corrects it.
    androidx.compose.runtime.LaunchedEffect(saved) {
        if (answers.phoneModel.isBlank()) {
            answers = answers.copy(phoneModel = viewModel.deviceSummary())
        }
    }
    if (step == 0 && answers.phoneModel.isBlank()) {
            QuestionField(
                "Phone (filled in automatically)",
                viewModel.deviceSummary(),
                onChange = { setValue("phoneModel", it) },
            )
        }
        if (step < questions.size) {
            val (key, title, hint) = questions[step]
            QuestionField(title, valueFor(key), onChange = { setValue(key, it) })
            androidx.compose.material3.Text(hint, style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
            androidx.compose.material3.Text(
                "Question ${step + 1} of ${questions.size}",
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
            )
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
            ) {
                if (step > 0) {
                    androidx.compose.material3.OutlinedButton(onClick = { step-- }) {
                        androidx.compose.material3.Text("Back")
                    }
                } else {
                    androidx.compose.foundation.layout.Spacer(modifier = Modifier.height(0.dp))
                }
                androidx.compose.material3.Button(onClick = { step++ }) {
                    androidx.compose.material3.Text("Next")
                }
            }
        } else {
            PhaseHeading("Summary", "Check this before going on. You can go back and change any answer.")
            SummaryRow("Phone", answers.phoneModel)
            SummaryRow("Who uses it", answers.whoUses)
            SummaryRow("Used for", answers.usedFor)
            SummaryRow("Daily apps", answers.dailyApps)
            SummaryRow("Must never disappear", answers.mustKeepFunctions)
            SummaryRow("Browser / SMS / dialer", answers.preferredBrowser)
            SummaryRow("Accounts and services", answers.accountsServices)
            SummaryRow("Fresh or in use", answers.freshOrInUse)
            SummaryRow("Problems", answers.problems)
            androidx.compose.foundation.layout.Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.SpaceBetween,
            ) {
                androidx.compose.material3.OutlinedButton(onClick = { step = 0 }) {
                    androidx.compose.material3.Text("Change answers")
                }
                androidx.compose.material3.Button(
                    onClick = {
                        viewModel.saveInterview(answers.copy(completed = true))
                        viewModel.goTo(Phase.BACKUP)
                    },
                    enabled = answers.phoneModel.isNotBlank() && answers.dailyApps.isNotBlank(),
                ) {
                    androidx.compose.material3.Text("Confirm and continue")
                }
            }
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    androidx.compose.material3.Card(modifier = Modifier.fillMaxWidth()) {
        androidx.compose.foundation.layout.Column(modifier = Modifier.padding(12.dp)) {
            androidx.compose.material3.Text(label, style = androidx.compose.material3.MaterialTheme.typography.labelLarge)
            androidx.compose.material3.Text(
                value.ifBlank { "—" },
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
