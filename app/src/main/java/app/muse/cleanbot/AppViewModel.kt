package app.muse.cleanbot

import android.app.Application
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.muse.cleanbot.data.AppStore
import app.muse.cleanbot.data.BackupChecklist
import app.muse.cleanbot.data.BundledDataLoader
import app.muse.cleanbot.data.InterviewAnswers
import app.muse.cleanbot.data.PackageRepository
import app.muse.cleanbot.data.Phase
import app.muse.cleanbot.data.Preset
import app.muse.cleanbot.data.RemovalLogEntry
import app.muse.cleanbot.data.ScannedPackage
import app.muse.cleanbot.data.ShizukuManager
import app.muse.cleanbot.data.Suggestion
import app.muse.cleanbot.data.TestChecklist
import app.muse.cleanbot.data.UsageStatsCollector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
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

    private val _testChecklist = MutableStateFlow(TestChecklist())
    val testChecklist: StateFlow<TestChecklist> = _testChecklist.asStateFlow()

    private val _log = MutableStateFlow<List<RemovalLogEntry>>(emptyList())
    val log: StateFlow<List<RemovalLogEntry>> = _log.asStateFlow()

    private val _shizukuState = MutableStateFlow(ShizukuManager.State.NOT_INSTALLED)
    val shizukuState: StateFlow<ShizukuManager.State> = _shizukuState.asStateFlow()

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
            val saved = runCatching { Phase.valueOf(store.phase.first()) }.getOrDefault(Phase.INTERVIEW)
            _phase.value = saved
        }
        refreshShizukuState()
        refreshUsageAccess()
    }

    override fun onCleared() {
        shizuku.stopListening()
        super.onCleared()
    }

    fun refreshShizukuState() {
        _shizukuState.value = shizuku.currentState()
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
                _scan.value = repository.scan { _scanProgress.value = it }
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
     * Apply the approved list in small batches, checking after each batch
     * that the launcher is still alive. Stops at the first failure batch
     * boundary so a problem is caught early.
     */
    fun applyApproved(batchSize: Int = 5) {
        val approved = approvedList()
        if (approved.isEmpty() || _applying.value) return
        _applying.value = true
        _applyResults.value = emptyList()
        viewModelScope.launch {
            val results = mutableListOf<ApplyResult>()
            val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val batch = runCatching { store.currentBatch() }.getOrDefault(0) + 1
            val logEntries = mutableListOf<RemovalLogEntry>()
            var stopped = false
            for (chunk in approved.chunked(batchSize)) {
                if (stopped) break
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
                    stopped = true
                }
            }
            if (logEntries.isNotEmpty()) {
                store.addLogEntries(logEntries)
                _log.value = store.removalLog.first()
            }
            _applying.value = false
        }
    }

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
}
