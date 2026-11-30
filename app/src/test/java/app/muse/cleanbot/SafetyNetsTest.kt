package app.muse.cleanbot

import app.muse.cleanbot.data.LastBatch
import app.muse.cleanbot.data.BatchPackage
import app.muse.cleanbot.data.RemovalLogEntry
import app.muse.cleanbot.data.RescanReminder
import app.muse.cleanbot.data.findReturnedApps
import app.muse.cleanbot.data.isReminderDue
import app.muse.cleanbot.data.nextReminderDueMillis
import app.muse.cleanbot.data.undoablePackages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Build 3 (v0.2.0) — the safety nets are pure logic: what came back
 * on its own, when a re-scan reminder is due, and what an undo can
 * restore.
 */
class SafetyNetsTest {

    private fun logEntry(packageName: String, restored: Boolean = false) =
        RemovalLogEntry(
            date = "2026-11-30",
            batch = 1,
            packageName = packageName,
            friendlyName = packageName,
            reason = "test",
            risk = "low",
            restored = restored,
        )

    @Test
    fun findReturnedAppsFindsOnlyRemovedAndBackAndNotRestored() {
        val log = listOf(
            logEntry("com.example.back"),           // removed, back now
            logEntry("com.example.gone"),           // removed, still gone
            logEntry("com.example.restored", restored = true), // restored, back
        )
        val installed = setOf("com.example.back", "com.example.restored", "com.example.other")
        val returned = findReturnedApps(log, installed)
        assertEquals(listOf(logEntry("com.example.back")), returned)
    }

    @Test
    fun findReturnedAppsEmptyWhenNothingCameBack() {
        val log = listOf(logEntry("com.example.gone"))
        assertTrue(findReturnedApps(log, setOf("com.example.other")).isEmpty())
        assertTrue(findReturnedApps(emptyList(), setOf("com.example.back")).isEmpty())
    }

    @Test
    fun nextReminderDueMillisAddsWholeDays() {
        val now = 1_700_000_000_000L
        assertEquals(now + 7L * 24 * 60 * 60 * 1000, nextReminderDueMillis(now, 7))
        assertEquals(now + 30L * 24 * 60 * 60 * 1000, nextReminderDueMillis(now, 30))
    }

    @Test
    fun isReminderDueNeedsEnabledAndPastDueTime() {
        val now = 1_700_000_000_000L
        assertTrue(isReminderDue(RescanReminder(enabled = true, nextDueMillis = now - 1), now))
        assertTrue(isReminderDue(RescanReminder(enabled = true, nextDueMillis = now), now))
        assertFalse(isReminderDue(RescanReminder(enabled = true, nextDueMillis = now + 1), now))
        assertFalse(isReminderDue(RescanReminder(enabled = false, nextDueMillis = now - 1), now))
        // A due time of 0 means no reminder was ever scheduled.
        assertFalse(isReminderDue(RescanReminder(enabled = true, nextDueMillis = 0), now))
    }

    @Test
    fun undoablePackagesAreOnlyTheOnesThatWereRemoved() {
        val batch = LastBatch(
            batchNumber = 2,
            packages = listOf(
                BatchPackage("com.example.a", "A", removed = true),
                BatchPackage("com.example.b", "B", removed = false),
                BatchPackage("com.example.c", "C", removed = true),
            ),
        )
        assertEquals(listOf("com.example.a", "com.example.c"), undoablePackages(batch))
        assertTrue(undoablePackages(null).isEmpty())
        assertTrue(undoablePackages(LastBatch(batchNumber = 3)).isEmpty())
    }
}
