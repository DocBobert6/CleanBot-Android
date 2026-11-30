package app.muse.cleanbot.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.muse.cleanbot.AppViewModel
import app.muse.cleanbot.data.Category
import app.muse.cleanbot.data.Phase
import app.muse.cleanbot.data.ReviewFilter
import app.muse.cleanbot.data.ReviewSort
import app.muse.cleanbot.data.Suggestion
import app.muse.cleanbot.data.applyReviewFilter
import app.muse.cleanbot.data.usageLine

/**
 * Phase 4 — Explained table. Remove / Keep / Ask per package, grouped by
 * category, dangerous or suspicious items at the top. Each row says what
 * the app is, why to keep or remove it, and the risk if removed.
 * Unknown packages are Ask, never guessed.
 *
 * Build 1 (v0.2.0): search by name or package, filter by suggestion,
 * sort by risk / size / name, and per-row size, foreground time, and
 * data use for the last 7 days (when usage access is granted).
 */
@Composable
fun ReviewScreen(viewModel: AppViewModel, modifier: Modifier = Modifier) {
    val scan by viewModel.scan.collectAsState()
    var filter by remember { mutableStateOf(ReviewFilter()) }
    var message by remember { mutableStateOf("") }

    // Build 2 (v0.2.0): export the approved list as a preset, and
    // import a preset back. Saving uses the storage-access framework:
    // the user picks where the file goes, no storage permission needed.
    val exportCantaLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.writeTextToUri(uri, viewModel.exportCantaPresetJson()) { ok ->
                message = if (ok) "Canta preset saved." else "Could not save the preset."
            }
        }
    }
    val exportCleanBotLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.writeTextToUri(uri, viewModel.exportCleanBotPresetJson()) { ok ->
                message = if (ok) "CleanBot preset saved." else "Could not save the preset."
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.readTextFromUri(uri) { text ->
                if (text == null) {
                    message = "Could not read that file."
                } else {
                    viewModel.importPresetText(text) { message = it }
                }
            }
        }
    }

    ScreenColumn(modifier) {
        PhaseHeading(
            "Review",
            "Decide every row yourself. A preset only pre-selects " +
                "candidates — nothing here is decided by a preset alone. " +
                "When in doubt, keep it or leave it on Ask.",
        )
        val result = scan
        if (result == null) {
            Text("No scan yet. Go back and run the scan first.")
            NavRow(viewModel = viewModel, onNext = null, previous = Phase.SECURITY)
            return@ScreenColumn
        }

        Text("Presets (pre-selection only — every row is still decided here):")
        for (preset in viewModel.presets) {
            OutlinedButton(
                onClick = { viewModel.applyPreset(preset) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Apply preset: ${preset.name}") }
            Text(preset.description, style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
        }
        Text(
            "Conservative = only the safest cross-brand items. Moderate = " +
                "conservative plus optional Google and vendor apps that are safe " +
                "to remove only if unused. Both are filtered through the " +
                "never-remove list.",
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
        )

        Text("Export the approved list (apps marked Remove) as a preset:")
        OutlinedButton(
            onClick = { exportCantaLauncher.launch("cleanbot-approved.json") },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Export as Canta preset") }
        Text(
            "Canta's own format — import it in Canta under Presets > " +
                "Import preset, then review the selection before applying. " +
                "On-device import in real Canta is still to be tested.",
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
        )
        OutlinedButton(
            onClick = { exportCleanBotLauncher.launch("cleanbot-preset.json") },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Export as CleanBot preset") }
        OutlinedButton(
            onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Import a preset (CleanBot or Canta)") }
        Text(
            "Import marks matching apps in this scan for removal. Apps " +
                "in the preset that are not on this phone are reported, " +
                "not guessed at.",
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
        )
        if (message.isNotBlank()) Text(message)

        QuestionField(
            label = "Search by app name or package",
            value = filter.query,
            onChange = { filter = filter.copy(query = it) },
        )

        Text("Filter by category:")
        for (category in Category.entries) {
            OutlinedButton(
                onClick = {
                    filter = filter.copy(
                        category = if (filter.category == category) null else category,
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    if (filter.category == category) "Showing: ${category.label} (tap to clear)"
                    else category.label
                )
            }
        }

        Text("Filter by decision:")
        for (suggestion in Suggestion.entries) {
            OutlinedButton(
                onClick = {
                    filter = filter.copy(
                        suggestion = if (filter.suggestion == suggestion) null else suggestion,
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    if (filter.suggestion == suggestion) "Showing: ${suggestion.name} (tap to clear)"
                    else suggestion.name
                )
            }
        }

        Text("Sort by:")
        for (sort in ReviewSort.entries) {
            OutlinedButton(
                onClick = { filter = filter.copy(sort = sort) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    when (sort) {
                        ReviewSort.RISK -> "Risk (flagged first, then Remove, Ask, Keep)"
                        ReviewSort.SIZE -> "Size (largest first)"
                        ReviewSort.NAME -> "Name (A–Z)"
                    } + if (filter.sort == sort) " ✓" else ""
                )
            }
        }

        val shown = applyReviewFilter(result.packages, filter)
        val counts = result.packages.groupingBy { it.suggestion }.eachCount()
        Text(
            "Remove: ${counts[Suggestion.REMOVE] ?: 0} · " +
                "Keep: ${counts[Suggestion.KEEP] ?: 0} · " +
                "Ask: ${counts[Suggestion.ASK] ?: 0}",
        )
        Text("Showing ${shown.size} of ${result.packages.size} apps.")
        for (pkg in shown) {
            PackageRow(pkg, viewModel, { message = it }) { suggestion ->
                viewModel.setSuggestion(pkg.packageName, suggestion)
            }
        }

        NavRow(
            viewModel = viewModel,
            onNext = { viewModel.goTo(Phase.APPROVE) },
            nextLabel = "Continue to approval",
            previous = Phase.SECURITY,
        )
    }
}

@Composable
private fun PackageRow(
    pkg: app.muse.cleanbot.data.ScannedPackage,
    viewModel: AppViewModel,
    onMessage: (String) -> Unit,
    onSuggestion: (Suggestion) -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        androidx.compose.foundation.layout.Column(modifier = Modifier.padding(12.dp)) {
            Text(
                (if (pkg.isDangerous) "FLAGGED — " else "") + pkg.label,
                style = androidx.compose.material3.MaterialTheme.typography.bodyLarge,
            )
            Text(pkg.packageName, style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
            Text(
                "${pkg.category.label} · ${if (pkg.isUninstalled) "already uninstalled" else if (pkg.enabled) "enabled" else "disabled"} · " +
                    "v${pkg.versionName.ifBlank { "?" }} · " +
                    "installer: ${pkg.installer.ifBlank { "unknown" }}",
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
            )
            if (pkg.udlBadge.isNotBlank()) {
                Text("Debloat rating: ${pkg.udlBadge}", style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
            }
            Text(usageLine(pkg), style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
            Text(pkg.reason, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
            Text("Risk if removed: ${pkg.risk}", style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
            if (pkg.isNeverRemove) {
                Text("Never remove — this row is locked to Keep.", style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
            }
            androidx.compose.foundation.layout.Row(
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
            ) {
                for (suggestion in Suggestion.entries) {
                    val selected = pkg.suggestion == suggestion
                    if (selected) {
                        Button(onClick = {}) { Text(suggestion.name) }
                    } else {
                        OutlinedButton(
                            onClick = { onSuggestion(suggestion) },
                            enabled = !pkg.isNeverRemove || suggestion == Suggestion.KEEP,
                        ) { Text(suggestion.name) }
                    }
                }
            }
            // Build 2 (v0.2.0): deep-links. App Manager opens this
            // app's details page; Hail freezes it instead of removing
            // it. Freezing is a review-time helper, not a removal —
            // re-scan to see the change.
            androidx.compose.foundation.layout.Row(
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = { onMessage(viewModel.openInAppManager(pkg.packageName)) },
                ) { Text("App Manager") }
                OutlinedButton(
                    onClick = { onMessage(viewModel.freezeWithHail(pkg.packageName)) },
                ) { Text("Freeze (Hail)") }
                OutlinedButton(
                    onClick = { onMessage(viewModel.openInHail(pkg.packageName)) },
                ) { Text("Open in Hail") }
            }
            Text(
                "Freeze works at once only for apps already added in Hail. " +
                    "For a new app, use “Open in Hail” and tap Freeze there.",
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
            )
        }
    }
}
