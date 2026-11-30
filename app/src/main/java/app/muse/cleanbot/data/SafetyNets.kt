package app.muse.cleanbot.data

/**
 * Build 3 (v0.2.0) — the safety nets, as pure logic: what came back
 * on its own, when a re-scan reminder is due, and what an undo can
 * restore. Nothing here touches Android, so it is unit-tested
 * directly (SafetyNetsTest).
 */

/**
 * Log entries for apps that were removed, never restored, and are
 * installed again — they came back on their own after an update or a
 * sign-in. `installedPackageNames` is the set of packages the latest
 * scan found installed (not uninstalled for this user).
 */
fun findReturnedApps(
    log: List<RemovalLogEntry>,
    installedPackageNames: Set<String>,
): List<RemovalLogEntry> =
    log.filter { !it.restored && it.packageName in installedPackageNames }

/** When the next re-scan reminder falls, counting from `nowMillis`. */
fun nextReminderDueMillis(nowMillis: Long, intervalDays: Long): Long =
    nowMillis + intervalDays * 24L * 60L * 60L * 1000L

/**
 * True when the reminder is switched on and its due time has passed.
 * A due time of 0 means no reminder was ever scheduled.
 */
fun isReminderDue(reminder: RescanReminder, nowMillis: Long): Boolean =
    reminder.enabled && reminder.nextDueMillis > 0L && nowMillis >= reminder.nextDueMillis

/**
 * Packages of the last batch that an undo can actually restore: only
 * the ones whose uninstall succeeded.
 */
fun undoablePackages(lastBatch: LastBatch?): List<String> =
    lastBatch?.packages?.filter { it.removed }?.map { it.packageName } ?: emptyList()
