package app.muse.cleanbot.data

import android.content.Context
import android.content.pm.PackageManager
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "cleanbot")

/**
 * Persistent state: interview answers, the blocking backup checklist,
 * the removal log, and the final test checklist. Stored on-device only,
 * in DataStore. Nothing here leaves the phone.
 */
class AppStore(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    private val interviewKey = stringPreferencesKey("interview_json")
    private val backupKey = stringPreferencesKey("backup_json")
    private val logKey = stringPreferencesKey("removal_log_json")
    private val testKey = stringPreferencesKey("test_json")
    private val batchKey = stringPreferencesKey("batch_count")
    private val phaseKey = stringPreferencesKey("phase")

    /** Build 2 (v0.2.0): the bridge the user picked — "SHIZUKU" or "SHEVERY". */
    private val bridgeKey = stringPreferencesKey("bridge")

    /** Build 3 (v0.2.0): the scheduled re-scan reminder. */
    private val reminderKey = stringPreferencesKey("reminder_json")

    /** Build 3 (v0.2.0): the most recently applied batch, for undo. */
    private val lastBatchKey = stringPreferencesKey("last_batch_json")

    val bridge: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[bridgeKey]
    }

    val reminder: Flow<RescanReminder> = context.dataStore.data.map { prefs ->
        prefs[reminderKey]?.let { runCatching { json.decodeFromString<RescanReminder>(it) }.getOrNull() }
            ?: RescanReminder()
    }

    val lastBatch: Flow<LastBatch?> = context.dataStore.data.map { prefs ->
        prefs[lastBatchKey]?.let { runCatching { json.decodeFromString<LastBatch>(it) }.getOrNull() }
    }

    suspend fun saveReminder(reminder: RescanReminder) {
        context.dataStore.edit { it[reminderKey] = json.encodeToString(reminder) }
    }

    suspend fun saveLastBatch(batch: LastBatch) {
        context.dataStore.edit { it[lastBatchKey] = json.encodeToString(batch) }
    }

    suspend fun clearLastBatch() {
        context.dataStore.edit { it.remove(lastBatchKey) }
    }

    suspend fun saveBridge(bridge: Bridge) {
        context.dataStore.edit { it[bridgeKey] = bridge.name }
    }

    val interview: Flow<InterviewAnswers> = context.dataStore.data.map { prefs ->
        prefs[interviewKey]?.let { runCatching { json.decodeFromString<InterviewAnswers>(it) }.getOrNull() }
            ?: InterviewAnswers()
    }

    val backup: Flow<BackupChecklist> = context.dataStore.data.map { prefs ->
        prefs[backupKey]?.let { runCatching { json.decodeFromString<BackupChecklist>(it) }.getOrNull() }
            ?: BackupChecklist()
    }

    val removalLog: Flow<List<RemovalLogEntry>> = context.dataStore.data.map { prefs ->
        prefs[logKey]?.let { runCatching { json.decodeFromString<List<RemovalLogEntry>>(it) }.getOrNull() }
            ?: emptyList()
    }

    val testChecklist: Flow<TestChecklist> = context.dataStore.data.map { prefs ->
        prefs[testKey]?.let { runCatching { json.decodeFromString<TestChecklist>(it) }.getOrNull() }
            ?: TestChecklist()
    }

    val phase: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[phaseKey] ?: Phase.INTERVIEW.name
    }

    suspend fun saveInterview(answers: InterviewAnswers) {
        context.dataStore.edit { it[interviewKey] = json.encodeToString(answers) }
    }

    suspend fun saveBackup(checklist: BackupChecklist) {
        context.dataStore.edit { it[backupKey] = json.encodeToString(checklist) }
    }

    suspend fun saveTestChecklist(checklist: TestChecklist) {
        context.dataStore.edit { it[testKey] = json.encodeToString(checklist) }
    }

    suspend fun savePhase(phase: Phase) {
        context.dataStore.edit { it[phaseKey] = phase.name }
    }

    suspend fun currentBatch(): Int =
        context.dataStore.data.first()[batchKey]?.toIntOrNull() ?: 0

    suspend fun addLogEntries(entries: List<RemovalLogEntry>) {
        val current = removalLog.first().toMutableList()
        current.addAll(entries)
        val batch = currentBatch() + 1
        context.dataStore.edit {
            it[logKey] = json.encodeToString(current)
            it[batchKey] = batch.toString()
        }
    }

    suspend fun markRestored(packageName: String, restored: Boolean) {
        val updated = removalLog.first().map {
            if (it.packageName == packageName) it.copy(restored = restored) else it
        }
        context.dataStore.edit { it[logKey] = json.encodeToString(updated) }
    }

    /** Replace the whole log — used by log import. Does not touch the batch counter. */
    suspend fun replaceLog(entries: List<RemovalLogEntry>) {
        context.dataStore.edit { it[logKey] = json.encodeToString(entries) }
    }

    /** True when the named package was recorded as removed and not restored. */
    suspend fun isLoggedRemoved(packageName: String): Boolean =
        removalLog.first().any { it.packageName == packageName && !it.restored }
}
