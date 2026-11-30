package app.muse.cleanbot.data

import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.app.usage.UsageStatsManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.net.ConnectivityManager
import android.os.Process
import android.os.storage.StorageManager

/**
 * Build 1 (v0.2.0) — per-app size, foreground time, and data use for
 * the last 7 days.
 *
 * Sources, all on-device, none needing INTERNET:
 * - Size: StorageStatsManager (app + data + cache bytes).
 * - Battery proxy: UsageStatsManager foreground time. Android does not
 *   expose per-app background battery directly to apps; foreground
 *   time is the honest proxy, and the UI labels it as foreground
 *   time, not as a battery percentage.
 * - Data: NetworkStatsManager, mobile + Wi-Fi, rx + tx, per uid.
 *
 * All three need usage access (PACKAGE_USAGE_STATS), granted by the
 * user in Settings > Special app access > Usage access. Without it
 * every value stays -1 ("not available") and the app degrades
 * gracefully — the scan, the review table, and removal all still work.
 * Every system call is wrapped so a failure for one package never
 * fails the whole scan.
 */
data class AppUsage(
    val sizeBytes: Long = -1L,
    val foregroundMinutes: Long = -1L,
    val dataBytes: Long = -1L,
)

class UsageStatsCollector(private val context: Context) {

    companion object {
        /** Usage window: the last 7 days. */
        const val WINDOW_DAYS = 7L
    }

    private val appOps: AppOpsManager? =
        context.getSystemService(AppOpsManager::class.java)

    /** True only when the user has granted usage access to this app. */
    fun hasUsageAccess(): Boolean {
        val mode = runCatching {
            appOps?.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName,
            )
        }.getOrNull()
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /**
     * Collect usage for [targets] (package name to uid). Packages the
     * system has no data for keep -1 values. Returns an empty map when
     * usage access is not granted.
     */
    fun collectAll(targets: List<Pair<String, Int>>): Map<String, AppUsage> {
        if (!hasUsageAccess() || targets.isEmpty()) return emptyMap()
        val end = System.currentTimeMillis()
        val start = end - WINDOW_DAYS * 24L * 60L * 60L * 1000L

        val foreground = foregroundMinutesByPackage(start, end)
        val out = mutableMapOf<String, AppUsage>()
        for ((packageName, uid) in targets) {
            val size = runCatching { querySizeBytes(packageName) }.getOrDefault(-1L)
            val data = runCatching { queryDataBytes(uid, start, end) }.getOrDefault(-1L)
            out[packageName] = AppUsage(
                sizeBytes = size,
                foregroundMinutes = foreground.getOrDefault(packageName, -1L),
                dataBytes = data,
            )
        }
        return out
    }

    private fun foregroundMinutesByPackage(start: Long, end: Long): Map<String, Long> {
        val manager = context.getSystemService(UsageStatsManager::class.java)
            ?: return emptyMap()
        return runCatching {
            manager.queryUsageStats(UsageStatsManager.INTERVAL_WEEKLY, start, end)
                .orEmpty()
                .associate { it.packageName to (it.totalTimeInForeground / 60_000L) }
        }.getOrDefault(emptyMap())
    }

    private fun querySizeBytes(packageName: String): Long {
        val manager = context.getSystemService(StorageStatsManager::class.java)
            ?: return -1L
        val stats = manager.queryStatsForPackage(
            StorageManager.UUID_DEFAULT,
            packageName,
            Process.myUserHandle(),
        )
        return stats.appBytes + stats.dataBytes + stats.cacheBytes
    }

    private fun queryDataBytes(uid: Int, start: Long, end: Long): Long {
        val manager = context.getSystemService(NetworkStatsManager::class.java)
            ?: return -1L
        var total = 0L
        var any = false
        for (type in listOf(ConnectivityManager.TYPE_MOBILE, ConnectivityManager.TYPE_WIFI)) {
            val stats = runCatching {
                manager.queryDetailsForUid(type, null, start, end, uid)
            }.getOrNull() ?: continue
            any = true
            stats.use { s ->
                val bucket = NetworkStats.Bucket()
                while (s.hasNextBucket()) {
                    s.getNextBucket(bucket)
                    total += bucket.rxBytes + bucket.txBytes
                }
            }
        }
        return if (any) total else -1L
    }
}
