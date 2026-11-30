package app.muse.cleanbot.data

/**
 * Build 1 (v0.2.0) — review-table search, filter, and sort, plus the
 * per-app usage numbers shown on each row. All of this is pure: no
 * Android framework calls, so it is unit-tested without Robolectric.
 *
 * Sort meanings:
 * - RISK: flagged-for-review first, then REMOVE, then ASK, then KEEP;
 *   ties break by label, so the riskiest rows sit at the top.
 * - SIZE: largest app first; apps with no size data (-1) go last.
 * - NAME: label A–Z.
 *
 * A usage value of -1 means "not available": usage access was not
 * granted, or the system had no data for that package. The UI shows
 * "not available" for those, never a guessed number.
 */
enum class ReviewSort { RISK, SIZE, NAME }

data class ReviewFilter(
    val query: String = "",
    val category: Category? = null,
    val suggestion: Suggestion? = null,
    val sort: ReviewSort = ReviewSort.RISK,
)

/** Risk rank: lower sorts first. Never-remove rows are KEEP by
 *  construction, so they land last with the other KEEPs. */
fun riskRank(pkg: ScannedPackage): Int = when {
    pkg.isDangerous -> 0
    pkg.suggestion == Suggestion.REMOVE -> 1
    pkg.suggestion == Suggestion.ASK -> 2
    else -> 3
}

fun applyReviewFilter(
    packages: List<ScannedPackage>,
    filter: ReviewFilter,
): List<ScannedPackage> {
    val query = filter.query.trim().lowercase()
    val filtered = packages.filter { pkg ->
        (filter.category == null || pkg.category == filter.category) &&
            (filter.suggestion == null || pkg.suggestion == filter.suggestion) &&
            (query.isEmpty() ||
                pkg.label.lowercase().contains(query) ||
                pkg.packageName.lowercase().contains(query))
    }
    return when (filter.sort) {
        ReviewSort.RISK -> filtered.sortedWith(
            compareBy<ScannedPackage> { riskRank(it) }
                .thenBy { it.label.lowercase() }
        )
        ReviewSort.SIZE -> filtered.sortedWith(
            compareByDescending<ScannedPackage> { it.sizeBytes >= 0 }
                .thenByDescending { it.sizeBytes }
                .thenBy { it.label.lowercase() }
        )
        ReviewSort.NAME -> filtered.sortedBy { it.label.lowercase() }
    }
}

/** Human-readable byte count: 512 B, 1.5 KB, 12.3 MB, 2.0 GB. */
fun formatBytes(bytes: Long): String {
    if (bytes < 0) return "not available"
    if (bytes < 1024) return "$bytes B"
    val units = arrayOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble() / 1024.0
    var unit = 0
    while (value >= 1024.0 && unit < units.size - 1) {
        value /= 1024.0
        unit++
    }
    val text = if (value >= 100) value.toInt().toString() else String.format(java.util.Locale.US, "%.1f", value)
    return "$text ${units[unit]}"
}

/** Human-readable minutes: 45 min, 2 h 5 min. */
fun formatMinutes(minutes: Long): String {
    if (minutes < 0) return "not available"
    if (minutes < 60) return "$minutes min"
    val hours = minutes / 60
    val rest = minutes % 60
    return if (rest == 0L) "$hours h" else "$hours h $rest min"
}

/** One row of per-app usage, for the last 7 days. All three are -1
 *  when usage access is not granted or the system has no data. */
fun usageLine(pkg: ScannedPackage): String {
    val size = if (pkg.sizeBytes >= 0) "Size: ${formatBytes(pkg.sizeBytes)}" else null
    val foreground = if (pkg.foregroundMinutes >= 0) {
        "Foreground (7 days): ${formatMinutes(pkg.foregroundMinutes)}"
    } else {
        null
    }
    val data = if (pkg.dataBytes >= 0) "Data (7 days): ${formatBytes(pkg.dataBytes)}" else null
    val parts = listOfNotNull(size, foreground, data)
    return if (parts.isEmpty()) {
        "Size, battery use, and data use not available — grant usage access in Settings to see them."
    } else {
        parts.joinToString(" · ")
    }
}
