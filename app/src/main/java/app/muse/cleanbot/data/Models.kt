package app.muse.cleanbot.data

import kotlinx.serialization.Serializable

/** The eight phases of a clean, plus the security audit and close-down. */
enum class Phase {
    INTERVIEW,
    BACKUP,
    SHIZUKU,
    SCAN,
    SECURITY,
    REVIEW,
    APPROVE,
    APPLY,
    RESCAN,
    LOG,
    CLOSEDOWN;

    val title: String
        get() = when (this) {
            INTERVIEW -> "1 · Interview"
            BACKUP -> "2 · Backup"
            SHIZUKU -> "3 · Bridge ready"
            SCAN -> "4 · Deep scan"
            SECURITY -> "Security audit"
            REVIEW -> "5 · Review"
            APPROVE -> "6 · Approve"
            APPLY -> "7 · Apply"
            RESCAN -> "8 · Re-scan and test"
            LOG -> "Removal log"
            CLOSEDOWN -> "Close down"
        }
}

enum class Suggestion { REMOVE, KEEP, ASK }

enum class Category {
    USER,
    GOOGLE,
    MANUFACTURER,
    CARRIER,
    THIRD_PARTY,
    SYSTEM;

    val label: String
        get() = when (this) {
            USER -> "User apps"
            GOOGLE -> "Google"
            MANUFACTURER -> "Manufacturer"
            CARRIER -> "Carrier"
            THIRD_PARTY -> "Preinstalled third party"
            SYSTEM -> "System and services"
        }
}

@Serializable
data class ScannedPackage(
    val packageName: String,
    val label: String,
    val versionName: String = "",
    val versionCode: Long = 0L,
    val installer: String = "",
    val installTime: Long = 0L,
    val enabled: Boolean = true,
    val isSystem: Boolean = false,
    val isUninstalled: Boolean = false,
    val hasLauncherIcon: Boolean = true,
    val category: Category = Category.USER,
    val suggestion: Suggestion = Suggestion.ASK,
    val reason: String = "",
    val risk: String = "",
    val udlBadge: String = "",
    val isDangerous: Boolean = false,
    val isNeverRemove: Boolean = false,
    /** Build 1 (v0.2.0): per-app usage for the last 7 days. -1 means
     *  "not available" — usage access not granted, or no data. */
    val sizeBytes: Long = -1L,
    val foregroundMinutes: Long = -1L,
    val dataBytes: Long = -1L,
)

@Serializable
data class InterviewAnswers(
    val phoneModel: String = "",
    val androidVersion: String = "",
    val whoUses: String = "",
    val usedFor: String = "",
    val dailyApps: String = "",
    val mustKeepFunctions: String = "",
    val preferredBrowser: String = "",
    val preferredSms: String = "",
    val preferredDialer: String = "",
    val accountsServices: String = "",
    val freshOrInUse: String = "",
    val problems: String = "",
    val completed: Boolean = false,
)

@Serializable
data class BackupChecklist(
    val googleBackup: Boolean = false,
    val photosBackedUp: Boolean = false,
    val whatsappBackedUp: Boolean = false,
    val manufacturerBackup: Boolean = false,
    val credentialsAtHand: Boolean = false,
) {
    val allConfirmed: Boolean
        get() = googleBackup && photosBackedUp && whatsappBackedUp &&
            manufacturerBackup && credentialsAtHand
}

@Serializable
data class RemovalLogEntry(
    val date: String,
    val batch: Int,
    val packageName: String,
    val friendlyName: String,
    val reason: String,
    val risk: String,
    val restored: Boolean = false,
)

@Serializable
data class TestChecklist(
    val outgoingCall: Boolean = false,
    val incomingCall: Boolean = false,
    val smsSent: Boolean = false,
    val smsReceived: Boolean = false,
    val mobileData: Boolean = false,
    val wifi: Boolean = false,
    val camera: Boolean = false,
    val gallery: Boolean = false,
    val alarm: Boolean = false,
    val torch: Boolean = false,
    val interviewAppsOpened: Boolean = false,
    val notificationsArrive: Boolean = false,
    val biometricUnlock: Boolean = false,
    val contactlessPayments: Boolean = false,
    val bluetooth: Boolean = false,
    val playStoreWorks: Boolean = false,
) {
    fun asList(): List<Pair<String, Boolean>> = listOf(
        "Outgoing call" to outgoingCall,
        "Incoming call" to incomingCall,
        "SMS sent" to smsSent,
        "SMS received" to smsReceived,
        "Mobile data" to mobileData,
        "Wi-Fi" to wifi,
        "Camera" to camera,
        "Gallery" to gallery,
        "Alarm" to alarm,
        "Torch" to torch,
        "Every interview-named app opened and signed in" to interviewAppsOpened,
        "Notifications arrive" to notificationsArrive,
        "Fingerprint / face unlock" to biometricUnlock,
        "Contactless payments (if used)" to contactlessPayments,
        "Bluetooth" to bluetooth,
        "Play Store downloads and updates" to playStoreWorks,
    )
}

/** One entry from the bundled never-remove list. `pattern` may end in `*`. */
@Serializable
data class NeverRemoveEntry(
    val packageName: String,
    val reason: String,
    val group: String = "",
)

/** One entry from the bundled bloat catalog. */
@Serializable
data class BloatEntry(
    val packageName: String,
    val name: String,
    val what: String,
    val type: String,
    val risk: String,
    val note: String = "",
)

/** Universal Debloat List badge for one package. */
@Serializable
data class UdlBadge(
    val packageName: String,
    val badge: String,
    val meaning: String,
)

/** One guided security-audit check. `settingsAction` is an Intent action string. */
@Serializable
data class SecurityCheck(
    val id: String,
    val title: String,
    val detail: String,
    val settingsAction: String = "",
)

@Serializable
data class SecurityAuditData(
    val checks: List<SecurityCheck> = emptyList(),
    val fakeSystemNames: List<String> = emptyList(),
    val stalkerwareSigns: List<String> = emptyList(),
)

/** Preset file shape. This is this app's own format. Canta import of a
 *  preset should be verified against a Canta export before relying on it. */
@Serializable
data class Preset(
    val name: String,
    val description: String,
    val packages: List<String> = emptyList(),
)

/**
 * Build 3 (v0.2.0): a scheduled re-scan reminder. `nextDueMillis`
 * is 0 when no reminder was ever scheduled. `lastScanMillis` is the
 * last scan, so enabling the reminder starts the count from then.
 */
@Serializable
data class RescanReminder(
    val enabled: Boolean = false,
    val intervalDays: Long = 7L,
    val nextDueMillis: Long = 0L,
    val lastScanMillis: Long = 0L,
)

/**
 * Build 3 (v0.2.0): one entry of the most recently applied batch,
 * kept so the batch can be undone. `removed` is true only when the
 * uninstall itself succeeded — only those can be restored directly.
 */
@Serializable
data class BatchPackage(
    val packageName: String,
    val friendlyName: String,
    val removed: Boolean,
)

@Serializable
data class LastBatch(
    val batchNumber: Int,
    val packages: List<BatchPackage> = emptyList(),
)
