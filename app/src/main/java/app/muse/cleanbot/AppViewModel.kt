package app.muse.cleanbot

import android.app.Application
import android.net.Uri
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.muse.cleanbot.data.AppStore
import app.muse.cleanbot.data.BackupChecklist
import app.muse.cleanbot.data.BatchPackage
import app.muse.cleanbot.data.Bridge
import app.muse.cleanbot.data.BundledDataLoader
import app.muse.cleanbot.data.DeepLinkResult
import app.muse.cleanbot.data.InterviewAnswers
import app.muse.cleanbot.data.LastBatch
import app.muse.cleanbot.data.PackageRepository
import app.muse.cleanbot.data.Phase
import app.muse.cleanbot.data.Preset
import app.muse.cleanbot.data.ReminderScheduler
import app.muse.cleanbot.data.RemovalLogEntry
import app.muse.cleanbot.data.RescanReminder
import app.muse.cleanbot.data.ScannedPackage
import app.muse.cleanbot.data.ShizukuManager
import app.muse.cleanbot.data.Suggestion
import app.muse.cleanbot.data.TestChecklist
import app.muse.cleanbot.data.UsageStatsCollector
import app.muse.cleanbot.data.buildCantaPresetJson
import app.muse.cleanbot.data.buildCleanBotPresetJson
import app.muse.cleanbot.data.buildRemovalLogJson
import app.muse.cleanbot.data.findReturnedApps
import app.muse.cleanbot.data.isReminderDue
import app.muse.cleanbot.data.mergeRemovalLogs
import app.muse.cleanbot.data.nextReminderDueMillis
import app.muse.cleanbot.data.parsePresetJson
import app.muse.cleanbot.data.parseRemovalLogJson
import app.muse.cleanbot.data.undoablePackages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ApplyResult(
    val packageName: String,
    val friendlyName: String,
    val success: Boolean,
    val message: String,
)

class AppViewModel(application: Application) : AndroidViewModel(application) {

    val store = AppStore(application)
    val shizuku = ShizukuManager(application)
    private val bundled = BundledDataLoader(application)
    private val repository = PackageRepository(application, shizuku, bundled)

    private val _phase = MutableStateFlow(Phase.INTERVIEW)
    val phase: StateFlow<Phase> = _phase.asStateFlow()

    private val _interview = MutableStateFlow(InterviewAnswers())
    val interview: StateFlow<InterviewAnswers> = _interview.asStateFlow()

    private val _backup = MutableStateFlow(BackupChecklist())
    val backup: StateFlow<BackupChecklist> = _backup.asStateFlow()

    private val _scan = MutableStateFlow<PackageRepository.ScanResult?>(null)
    val scan: StateFlow<PackageRepository.ScanResult?> = _scan.asStateFlow()

    private val _scanProgress = MutableStateFlow(0f)
    val scanProgress: StateFlow<Float> = _scanProgress.asStateFlow()

    private val _scanError = MutableStateFlow<String?>(null)
    val scanError: StateFlow<String?> = _scanError.asStateFlow()

    private val _applyResults = MutableStateFlow<List<ApplyResult>>(emptyList())
    val applyResults: StateFlow<List<ApplyResult>> = _applyResults.asStateFlow()

    private val _applying = MutableStateFlow(false)
    val applying: StateFlow<Boolean> = _applying.asStateFlow()

    /**
     * Build 3 (v0.2.0): per-batch apply. The approved list is queued
     * once, then one batch is applied at a time — each batch asks the
     * user to confirm the backup is still current first.
     */
    private val _remainingToApply = MutableStateFlow<List<ScannedPackage>>(emptyList())
    val remainingToApply: StateFlow<List<ScannedPackage>> = _remainingToApply.asStateFlow()

    /** The most recently applied batch, kept for the undo prompt. */
    private val _lastBatch = MutableStateFlow<LastBatch?>(null)
    val lastBatch: StateFlow<LastBatch?> = _lastBatch.asStateFlow()

    /** Set when a batch ends with the launcher not answering: no
     *  further batches until the user has restored and checked. */
    private val _applyHalted = MutableStateFlow(false)
    val applyHalted: StateFlow<Boolean> = _applyHalted.asStateFlow()

    /** Batches applied in this session, so the apply screen can reset
     *  its per-batch backup confirmation after each one. */
    private val _batchesApplied = MutableStateFlow(0)
    val batchesApplied: StateFlow<Int> = _batchesApplied.asStateFlow()

    /** Result of the last undo attempt, for the apply screen to show.
     *  Null means no undo has been attempted since the last batch. */
    private val _undoMessage = MutableStateFlow<String?>(null)
    val undoMessage: StateFlow<String?> = _undoMessage.asStateFlow()

    /**
     * Build 3 (v0.2.0): the scheduled re-scan reminder, and the apps
     * the latest scan found back on their own.
     */
    private val reminderScheduler = ReminderScheduler(application)

    private val _reminder = MutableStateFlow(RescanReminder())
    val reminder: StateFlow<RescanReminder> = _reminder.asStateFlow()

    private val _reminderDue = MutableStateFlow(false)
    val reminderDue: StateFlow<Boolean> = _reminderDue.asStateFlow()

    private val _returnedApps = MutableStateFlow<List<RemovalLogEntry>>(emptyList())
    val returnedApps: StateFlow<List<RemovalLogEntry>> = _returnedApps.asStateFlow()

    /** Counts permission requests, so MainActivity can launch the
     *  system dialog once per request. */
    private val _notificationPermissionRequests = MutableStateFlow(0)
    val notificationPermissionRequests: StateFlow<Int> =
        _notificationPermissionRequests.asStateFlow()

    private val _notificationsAllowed = MutableStateFlow(false)
    val notificationsAllowed: StateFlow<Boolean> = _notificationsAllowed.asStateFlow()

    fun refreshNotificationsAllowed() {
        _notificationsAllowed.value = reminderScheduler.notificationsAllowed()
    }

    fun askForNotificationPermission() {
        _notificationPermissionRequests.value += 1
    }

    fun refreshReminderDue() {
        _reminderDue.value = isReminderDue(_reminder.value, System.currentTimeMillis())
    }

    /**
     * Turn the re-scan reminder on or off. Turning it on schedules
     * the alarm from the last scan (or from now, when there has been
     * no scan yet); turning it off cancels the alarm.
     */
    fun setReminder(enabled: Boolean, intervalDays: Long) {
        val now = System.currentTimeMillis()
        val base = _reminder.value.lastScanMillis.takeIf { it > 0L } ?: now
        val updated = if (enabled) {
            _reminder.value.copy(
                enabled = true,
                intervalDays = intervalDays,
                nextDueMillis = nextReminderDueMillis(base, intervalDays),
            )
        } else {
            _reminder.value.copy(enabled = false, nextDueMillis = 0L)
        }
        _reminder.value = updated
        viewModelScope.launch { store.saveReminder(updated) }
        if (enabled) reminderScheduler.schedule(updated) else reminderScheduler.cancel()
        refreshReminderDue()
    }

    /** "Remind me later": push the next reminder out by one interval. */
    fun snoozeReminder() {
        if (!_reminder.value.enabled) return
        val updated = _reminder.value.copy(
            nextDueMillis = nextReminderDueMillis(
                System.currentTimeMillis(),
                _reminder.value.intervalDays,
            ),
        )
        _reminder.value = updated
        viewModelScope.launch { store.saveReminder(updated) }
        reminderScheduler.schedule(updated)
        refreshReminderDue()
    }

    private val _testChecklist = MutableStateFlow(TestChecklist())
    val testChecklist: StateFlow<TestChecklist> = _testChecklist.asStateFlow()

    private val _log = MutableStateFlow<List<RemovalLogEntry>>(emptyList())
    val log: StateFlow<List<RemovalLogEntry>> = _log.asStateFlow()

    private val _shizukuState = MutableStateFlow(ShizukuManager.State.NOT_INSTALLED)
    val shizukuState: StateFlow<ShizukuManager.State> = _shizukuState.asStateFlow()

    /**
     * Build 2 (v0.2.0): the privilege bridge — Shizuku or Shevery.
     * The stored choice wins; with no stored choice the default is
     * whichever bridge is installed (Shizuku first).
     */
    private val _bridge = MutableStateFlow(Bridge.SHIZUKU)
    val bridge: StateFlow<Bridge> = _bridge.asStateFlow()

    fun installedBridges(): Set<Bridge> = shizuku.installedBridges()

    fun selectBridge(bridge: Bridge) {
        _bridge.value = bridge
        shizuku.selectedBridge = bridge
        viewModelScope.launch { store.saveBridge(bridge) }
        refreshShizukuState()
    }

    fun refreshShizukuState() {
        _shizukuState.value = shizuku.currentState()
    }

    /** Build 1 (v0.2.0): whether usage access is granted, so the scan
     *  and review screens can show per-app size / foreground time /
     *  data use — or guide the user to grant it. */
    private val usageCollector = UsageStatsCollector(application)
    private val _usageAccessGranted = MutableStateFlow(false)
    val usageAccessGranted: StateFlow<Boolean> = _usageAccessGranted.asStateFlow()

    fun refreshUsageAccess() {
        _usageAccessGranted.value = usageCollector.hasUsageAccess()
    }

    val presets: List<Preset> by lazy {
        listOf(bundled.conservativePreset(), bundled.moderatePreset())
    }

    init {
        shizuku.onBinderChanged = { refreshShizukuState() }
        shizuku.startListening()
        viewModelScope.launch {
            _interview.value = store.interview.first()
            _backup.value = store.backup.first()
            _testChecklist.value = store.testChecklist.first()
            _log.value = store.removalLog.first()
            _reminder.value = store.reminder.first()
            _lastBatch.value = store.lastBatch.first()
            val saved = runCatching { Phase.valueOf(store.phase.first()) }.getOrDefault(Phase.INTERVIEW)
            _phase.value = saved
            // Bridge choice: the stored pick wins; otherwise default
            // to whichever bridge is installed (Shizuku first).
            val stored = Bridge.fromStoredName(store.bridge.first())
            val chosen = stored ?: Bridge.chooseDefault(shizuku.installedBridges())
            if (chosen != null) {
                _bridge.value = chosen
                shizuku.selectedBridge = chosen
            }
            refreshShizukuState()
            refreshReminderDue()
        }
        refreshShizukuState()
        refreshUsageAccess()
        refreshNotificationsAllowed()
        refreshReminderDue()
    }

    override fun onCleared() {
        shizuku.stopListening()
        super.onCleared()
    }

    fun goTo(phase: Phase) {
        _phase.value = phase
        viewModelScope.launch { store.savePhase(phase) }
    }

    /** Interview is complete only when the phone and the daily apps are named. */
    fun saveInterview(answers: InterviewAnswers) {
        _interview.value = answers
        viewModelScope.launch { store.saveInterview(answers) }
    }

    fun saveBackup(checklist: BackupChecklist) {
        _backup.value = checklist
        viewModelScope.launch { store.saveBackup(checklist) }
    }

    /** Backup gate: no progress past this phase until every item is confirmed. */
    fun backupGatePassed(): Boolean = _backup.value.allConfirmed

    fun saveTestChecklist(checklist: TestChecklist) {
        _testChecklist.value = checklist
        viewModelScope.launch { store.saveTestChecklist(checklist) }
    }

    fun runScan() {
        _scanError.value = null
        _scanProgress.value = 0f
        // Re-check here: the user may have granted usage access in
        // Settings since the screen was first shown.
        refreshUsageAccess()
        viewModelScope.launch {
            try {
                val result = repository.scan { _scanProgress.value = it }
                _scan.value = result
                // Build 3 (v0.2.0): a scan just happened. Record it for
                // the reminder, and say which removed apps came back
                // on their own — those are installed again now.
                val installed = result.packages
                    .filter { !it.isUninstalled }
                    .map { it.packageName }
                    .toSet()
                _returnedApps.value = findReturnedApps(_log.value, installed)
                val now = System.currentTimeMillis()
                val updated = _reminder.value.copy(lastScanMillis = now).let {
                    if (it.enabled) {
                        it.copy(nextDueMillis = nextReminderDueMillis(now, it.intervalDays))
                    } else it
                }
                _reminder.value = updated
                store.saveReminder(updated)
                if (updated.enabled) reminderScheduler.schedule(updated)
                _reminderDue.value = false
            } catch (e: Exception) {
                _scanError.value = e.message ?: "Scan failed"
            }
        }
    }

    fun setSuggestion(packageName: String, suggestion: Suggestion) {
        val current = _scan.value ?: return
        _scan.value = current.copy(
            packages = current.packages.map {
                if (it.packageName == packageName) it.copy(suggestion = suggestion) else it
            }
        )
    }

    fun applyPreset(preset: Preset) {
        val current = _scan.value ?: return
        _scan.value = current.copy(
            packages = repository.applyPreset(current.packages, preset)
        )
    }

    fun approvedList(): List<ScannedPackage> =
        _scan.value?.packages?.filter { it.suggestion == Suggestion.REMOVE } ?: emptyList()

    /** The device model and version, filled in automatically where possible. */
    fun deviceSummary(): String =
        "${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"

    /**
     * Build 3 (v0.2.0): apply in small batches, one batch at a time.
     * The approved list is queued once by [beginApply]; each call to
     * [applyNextBatch] removes the next chunk of five, after the
     * screen has asked the user to confirm the backup is still
     * current for that batch. After each batch the launcher is
     * checked, and the batch is kept for the undo prompt.
     */
    fun beginApply() {
        if (_applying.value) return
        _remainingToApply.value = approvedList()
        _applyResults.value = emptyList()
        _applyHalted.value = false
        _batchesApplied.value = 0
        _lastBatch.value = null
        _undoMessage.value = null
        viewModelScope.launch { store.clearLastBatch() }
    }

    fun applyNextBatch(batchSize: Int = 5) {
        val remaining = _remainingToApply.value
        if (remaining.isEmpty() || _applying.value || _applyHalted.value) return
        _applying.value = true
        _undoMessage.value = null
        viewModelScope.launch {
            val results = _applyResults.value.toMutableList()
            val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val batch = runCatching { store.currentBatch() }.getOrDefault(0) + 1
            val logEntries = mutableListOf<RemovalLogEntry>()
            val chunk = remaining.take(batchSize)
            for (pkg in chunk) {
                val ok = runCatching { shizuku.uninstall(pkg.packageName) }.getOrDefault(false)
                results.add(
                    ApplyResult(
                        packageName = pkg.packageName,
                        friendlyName = pkg.label,
                        success = ok,
                        message = if (ok) "Removed for this user" else "Failed — see the log",
                    )
                )
                if (ok) {
                    logEntries.add(
                        RemovalLogEntry(
                            date = date,
                            batch = batch,
                            packageName = pkg.packageName,
                            friendlyName = pkg.label,
                            reason = pkg.reason,
                            risk = pkg.risk,
                        )
                    )
                }
                _applyResults.value = results.toList()
            }
            if (!shizuku.isLauncherAlive()) {
                results.add(
                    ApplyResult(
                        packageName = "",
                        friendlyName = "Launcher check",
                        success = false,
                        message = "Launcher did not answer after this batch — stopping here. Restore the batch before going on.",
                    )
                )
                _applyResults.value = results.toList()
                _applyHalted.value = true
            }
            if (logEntries.isNotEmpty()) {
                store.addLogEntries(logEntries)
                _log.value = store.removalLog.first()
            }
            val lastBatch = LastBatch(
                batchNumber = batch,
                packages = results
                    .filter { it.packageName.isNotBlank() }
                    .takeLast(chunk.size)
                    .map { BatchPackage(it.packageName, it.friendlyName, it.success) },
            )
            _lastBatch.value = lastBatch
            store.saveLastBatch(lastBatch)
            _remainingToApply.value = remaining.drop(chunk.size)
            _batchesApplied.value += 1
            _applying.value = false
        }
    }

    /**
     * Undo the most recently applied batch: restore every app that
     * batch actually removed, through the bridge. Apps that cannot
     * be restored directly are reported, with the removal log and
     * Canta's Uninstalled tab as the fallback. One-shot: the undo
     * offer clears whether it fully succeeds or not.
     */
    fun undoLastBatch(onDone: (String) -> Unit = {}) {
        val batch = _lastBatch.value ?: return
        val toRestore = undoablePackages(batch)
        if (toRestore.isEmpty()) {
            onDone("Nothing to undo — that batch removed no apps.")
            return
        }
        viewModelScope.launch {
            var restored = 0
            val failed = mutableListOf<String>()
            for (packageName in toRestore) {
                val ok = runCatching { shizuku.restore(packageName) }.getOrDefault(false)
                if (ok) {
                    store.markRestored(packageName, true)
                    restored++
                } else {
                    failed.add(packageName)
                }
            }
            _log.value = store.removalLog.first()
            _lastBatch.value = null
            store.clearLastBatch()
            val message = if (failed.isEmpty()) {
                "Undid batch ${batch.batchNumber}: restored $restored app(s)."
            } else {
                "Restored $restored of ${toRestore.size} app(s). " +
                    "${failed.size} could not be restored directly " +
                    "(${failed.joinToString(", ")}): restore them from " +
                    "the removal log or Canta's Uninstalled tab."
            }
            _undoMessage.value = message
            onDone(message)
        }
    }

    /** Open the selected bridge app — the one-tap path to restart it. */
    fun openBridgeApp(): Boolean = shizuku.openBridgeApp()

    fun restoreOne(packageName: String, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = runCatching { shizuku.restore(packageName) }.getOrDefault(false)
            if (ok) {
                store.markRestored(packageName, true)
                _log.value = store.removalLog.first()
            }
            onDone(ok)
        }
    }

    fun restoreAll(onDone: (Int) -> Unit = {}) {
        viewModelScope.launch {
            val removed = _log.value.filter { !it.restored }
            var restored = 0
            for (entry in removed) {
                val ok = runCatching { shizuku.restore(entry.packageName) }.getOrDefault(false)
                if (ok) {
                    store.markRestored(entry.packageName, true)
                    restored++
                }
            }
            _log.value = store.removalLog.first()
            onDone(restored)
        }
    }

    // ---- Build 2 (v0.2.0): export / import, and deep-links. ----

    /** The removal log as JSON text, ready to save to a file. */
    fun exportLogJson(): String = buildRemovalLogJson(_log.value)

    /** The approved removal list as a Canta preset (JSON text). */
    fun exportCantaPresetJson(): String {
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        return buildCantaPresetJson(
            name = "CleanBot approved $date",
            description = "Approved for removal by CleanBot on $date. " +
                "Import in Canta: Presets > Import preset, then review " +
                "the selection before applying.",
            packages = approvedList().map { it.packageName },
            createdDateMillis = System.currentTimeMillis(),
        )
    }

    /** The approved removal list as a CleanBot preset (JSON text). */
    fun exportCleanBotPresetJson(): String =
        buildCleanBotPresetJson(
            Preset(
                name = "CleanBot approved",
                description = "Approved for removal by CleanBot. " +
                    "Re-import to pre-select the same packages.",
                packages = approvedList().map { it.packageName },
            )
        )

    /** Write text to a document the user picked. Runs off the main thread. */
    fun writeTextToUri(uri: Uri, text: String, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val ok = runCatching {
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(text.toByteArray(Charsets.UTF_8))
                    } ?: throw IllegalStateException("Could not open the file")
                }
            }.isSuccess
            onDone(ok)
        }
    }

    /** Read text from a document the user picked. Runs off the main thread. */
    fun readTextFromUri(uri: Uri, onDone: (String?) -> Unit) {
        viewModelScope.launch {
            val text = runCatching {
                withContext(Dispatchers.IO) {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                        input.bufferedReader(Charsets.UTF_8).readText()
                    }
                }
            }.getOrNull()
            onDone(text)
        }
    }

    /** Import a removal log from JSON text. Returns a user-facing message. */
    fun importLogText(text: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val imported = parseRemovalLogJson(text)
            if (imported == null) {
                onDone("That file is not a CleanBot removal log.")
                return@launch
            }
            val (merged, fresh) = mergeRemovalLogs(_log.value, imported)
            if (fresh == 0) {
                onDone("No new entries — everything in that file is already in the log.")
                return@launch
            }
            store.replaceLog(merged)
            _log.value = store.removalLog.first()
            onDone("Imported $fresh new log entr${if (fresh == 1) "y" else "ies"}.")
        }
    }

    /**
     * Import a preset from JSON text — CleanBot's own shape or Canta's.
     * Matching packages in the current scan are marked REMOVE; the rest
     * are reported as not on this phone. Returns a user-facing message.
     */
    fun importPresetText(text: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val parsed = parsePresetJson(text)
            if (parsed == null) {
                onDone("That file is not a preset — not CleanBot's shape, nor Canta's.")
                return@launch
            }
            val current = _scan.value
            if (current == null) {
                onDone("No scan yet — run the scan first, then import the preset.")
                return@launch
            }
            val onPhone = current.packages.map { it.packageName }.toSet()
            val found = parsed.packages.filter { it in onPhone }
            val missing = parsed.packages.size - found.size
            _scan.value = current.copy(
                packages = current.packages.map {
                    if (it.packageName in found && !it.isNeverRemove) it.copy(suggestion = Suggestion.REMOVE) else it
                }
            )
            val format = if (parsed.format == "canta") "Canta" else "CleanBot"
            onDone(
                "Imported “${parsed.name}” ($format): marked ${found.size} app(s) " +
                    "for removal" +
                    if (missing > 0) "; $missing listed app(s) are not on this phone." else "."
            )
        }
    }

    /** Open one app's details in App Manager. Returns a user-facing message. */
    fun openInAppManager(packageName: String): String = when (shizuku.openInAppManager(packageName)) {
        DeepLinkResult.SENT -> "Opened $packageName in App Manager."
        DeepLinkResult.TARGET_NOT_INSTALLED -> "App Manager is not installed — its install page was opened."
        DeepLinkResult.NO_HANDLER -> "App Manager could not open that app."
    }

    /**
     * Freeze one app through Hail. Direct freeze only works for an app
     * already added in Hail — see `ShizukuManager.freezeWithHail`.
     */
    fun freezeWithHail(packageName: String): String = when (shizuku.freezeWithHail(packageName)) {
        DeepLinkResult.SENT -> "Freeze sent to Hail for $packageName. " +
            "Hail only freezes apps already added in Hail — if it " +
            "reports “Package not checked”, use “Open in Hail” below " +
            "and tap Freeze there. Re-scan to see the change."
        DeepLinkResult.TARGET_NOT_INSTALLED -> "Hail is not installed — its install page was opened."
        DeepLinkResult.NO_HANDLER -> "Hail could not take that freeze request."
    }

    /** Open Hail's per-app sheet (Launch / Freeze / Unfreeze). */
    fun openInHail(packageName: String): String = when (shizuku.openInHail(packageName)) {
        DeepLinkResult.SENT -> "Opened $packageName in Hail — tap Freeze there."
        DeepLinkResult.TARGET_NOT_INSTALLED -> "Hail is not installed — its install page was opened."
        DeepLinkResult.NO_HANDLER -> "Hail could not open that app."
    }
}
