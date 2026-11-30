package app.muse.cleanbot

import androidx.test.core.app.ApplicationProvider
import app.muse.cleanbot.data.Category
import app.muse.cleanbot.data.ReviewFilter
import app.muse.cleanbot.data.ReviewSort
import app.muse.cleanbot.data.ScannedPackage
import app.muse.cleanbot.data.Suggestion
import app.muse.cleanbot.data.UsageStatsCollector
import app.muse.cleanbot.data.applyReviewFilter
import app.muse.cleanbot.data.formatBytes
import app.muse.cleanbot.data.formatMinutes
import app.muse.cleanbot.data.usageLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Build 1 (v0.2.0) — the review-table search / filter / sort, the
 * byte and minute formatting, and the usage-access graceful
 * degradation. The filter, sort, and formatting are pure functions;
 * the collector test proves that without usage access nothing is
 * collected and nothing crashes.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReviewFiltersTest {

    private fun pkg(
        name: String,
        label: String,
        suggestion: Suggestion = Suggestion.ASK,
        dangerous: Boolean = false,
        size: Long = -1L,
        category: Category = Category.USER,
    ) = ScannedPackage(
        packageName = name,
        label = label,
        suggestion = suggestion,
        isDangerous = dangerous,
        sizeBytes = size,
        category = category,
    )

    private val sample = listOf(
        pkg("com.example.zebra", "Zebra", Suggestion.KEEP, size = 100L),
        pkg("com.example.alpha", "Alpha", Suggestion.REMOVE, size = 500L),
        pkg("com.example.mike", "Mike", Suggestion.ASK, dangerous = true, size = -1L),
        pkg("com.google.maps", "Maps", Suggestion.ASK, size = 300L, category = Category.GOOGLE),
        pkg("com.example.beta", "Beta", Suggestion.REMOVE, size = 200L),
    )

    @Test
    fun searchMatchesLabelCaseInsensitively() {
        val out = applyReviewFilter(sample, ReviewFilter(query = "ALP"))
        assertEquals(listOf("Alpha"), out.map { it.label })
    }

    @Test
    fun searchMatchesPackageName() {
        val out = applyReviewFilter(sample, ReviewFilter(query = "google.maps"))
        assertEquals(listOf("Maps"), out.map { it.label })
    }

    @Test
    fun searchTrimsAndEmptyQueryShowsAll() {
        val out = applyReviewFilter(sample, ReviewFilter(query = "  "))
        assertEquals(5, out.size)
    }

    @Test
    fun categoryFilterKeepsOnlyThatCategory() {
        val out = applyReviewFilter(sample, ReviewFilter(category = Category.GOOGLE))
        assertEquals(listOf("Maps"), out.map { it.label })
    }

    @Test
    fun suggestionFilterKeepsOnlyThatDecision() {
        val out = applyReviewFilter(sample, ReviewFilter(suggestion = Suggestion.REMOVE))
        assertEquals(setOf("Alpha", "Beta"), out.map { it.label }.toSet())
    }

    @Test
    fun sortRiskPutsFlaggedFirstThenRemoveAskKeep() {
        val out = applyReviewFilter(sample, ReviewFilter(sort = ReviewSort.RISK))
        assertEquals(
            listOf("Mike", "Alpha", "Beta", "Maps", "Zebra"),
            out.map { it.label },
        )
    }

    @Test
    fun sortSizeLargestFirstUnknownLast() {
        val out = applyReviewFilter(sample, ReviewFilter(sort = ReviewSort.SIZE))
        assertEquals(
            listOf("Alpha", "Maps", "Beta", "Zebra", "Mike"),
            out.map { it.label },
        )
    }

    @Test
    fun sortNameIsAlphabeticalByLabel() {
        val out = applyReviewFilter(sample, ReviewFilter(sort = ReviewSort.NAME))
        assertEquals(
            listOf("Alpha", "Beta", "Maps", "Mike", "Zebra"),
            out.map { it.label },
        )
    }

    @Test
    fun filterAndSortCompose() {
        val out = applyReviewFilter(
            sample,
            ReviewFilter(query = "a", suggestion = Suggestion.REMOVE, sort = ReviewSort.SIZE),
        )
        assertEquals(listOf("Alpha", "Beta"), out.map { it.label })
    }

    @Test
    fun formatBytesUnits() {
        assertEquals("0 B", formatBytes(0L))
        assertEquals("512 B", formatBytes(512L))
        assertEquals("1.0 KB", formatBytes(1024L))
        assertEquals("1.5 KB", formatBytes(1536L))
        assertEquals("150 KB", formatBytes(150L * 1024L))
        assertEquals("1.0 MB", formatBytes(1024L * 1024L))
        assertEquals("11.8 MB", formatBytes(12_345_678L))
        assertEquals("2.0 GB", formatBytes(2L * 1024L * 1024L * 1024L))
        assertEquals("not available", formatBytes(-1L))
    }

    @Test
    fun formatMinutesUnits() {
        assertEquals("0 min", formatMinutes(0L))
        assertEquals("45 min", formatMinutes(45L))
        assertEquals("1 h", formatMinutes(60L))
        assertEquals("2 h 5 min", formatMinutes(125L))
        assertEquals("not available", formatMinutes(-1L))
    }

    @Test
    fun usageLineShowsValuesWhenPresent() {
        val p = pkg("com.example.app", "App", size = 1024L * 1024L)
            .copy(foregroundMinutes = 45L, dataBytes = 512L)
        assertEquals(
            "Size: 1.0 MB · Foreground (7 days): 45 min · Data (7 days): 512 B",
            usageLine(p),
        )
    }

    @Test
    fun usageLineSaysNotAvailableWhenNothingKnown() {
        assertTrue(usageLine(pkg("com.example.app", "App")).contains("not available"))
    }

    @Test
    fun usageLineShowsOnlyKnownValues() {
        val p = pkg("com.example.app", "App", size = 2048L)
        assertEquals("Size: 2.0 KB", usageLine(p))
    }

    @Test
    fun usageAccessDeniedMeansNothingCollected() {
        // Robolectric's AppOps shadow defaults every op to ALLOWED, so
        // deny the usage-stats op explicitly — this is the state a real
        // phone is in before the user grants usage access in Settings.
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val appOps = context.getSystemService(android.app.AppOpsManager::class.java)
        org.robolectric.Shadows.shadowOf(appOps).setMode(
            android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            context.packageName,
            android.app.AppOpsManager.MODE_IGNORED,
        )
        val collector = UsageStatsCollector(context)
        assertFalse(collector.hasUsageAccess())
        assertTrue(collector.collectAll(listOf("com.example.app" to 1000)).isEmpty())
    }

    @Test
    fun scannedPackageUsageDefaultsToUnknown() {
        val p = pkg("com.example.app", "App")
        assertEquals(-1L, p.sizeBytes)
        assertEquals(-1L, p.foregroundMinutes)
        assertEquals(-1L, p.dataBytes)
    }
}
