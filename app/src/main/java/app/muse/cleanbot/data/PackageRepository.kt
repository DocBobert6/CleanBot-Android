package app.muse.cleanbot.data

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Builds the explained review table from a Shizuku scan plus the bundled
 * reference data. Nothing is decided from a preset alone: presets only
 * pre-select candidates, and every row is still decided per item in the
 * review table. Unknown packages are ASK, never guessed.
 */
class PackageRepository(
    private val context: Context,
    private val shizuku: ShizukuManager,
    private val bundled: BundledDataLoader,
    private val usage: UsageStatsCollector = UsageStatsCollector(context),
) {

    private val packageManager: PackageManager = context.packageManager

    /** Fake system names used by unwanted apps. A real system package never
     *  needs a name like these; a user package wearing one is flagged. */
    private val fakeSystemNames = listOf(
        "System Service",
        "Update Service",
        "Wi-Fi",
        "Sync Services",
        "Battery Optimizer",
    )

    data class ScanResult(
        val packages: List<ScannedPackage>,
        val total: Int,
        val systemCount: Int,
        val userCount: Int,
        val uninstalledCount: Int,
        val dangerousCount: Int,
    )

    /** Run the full scan. Progress is reported as a fraction 0..1. */
    suspend fun scan(onProgress: (Float) -> Unit = {}): ScanResult =
        withContext(Dispatchers.Default) {
            val neverRemove = bundled.neverRemove()
            val catalog = bundled.bloatCatalog().associateBy { it.packageName }
            val badges = bundled.udlBadges().associateBy { it.packageName }

            val raw = shizuku.listAllPackagesRaw()
            val disabled = runCatching { shizuku.listDisabledPackages() }.getOrDefault(emptySet())
            onProgress(0.25f)

            val installed = installedInfoMap()
            onProgress(0.5f)

            // Build 1 (v0.2.0): per-app size / foreground time / data
            // use, when usage access is granted. Empty map otherwise —
            // every row then shows "not available" instead of a number.
            val usageByPackage = runCatching {
                usage.collectAll(
                    raw.mapNotNull { (name, _) ->
                        installed[name]?.applicationInfo?.uid?.let { name to it }
                    }
                )
            }.getOrDefault(emptyMap())

            val out = mutableListOf<ScannedPackage>()
            val total = raw.size.coerceAtLeast(1)
            raw.forEachIndexed { index, (name, installer) ->
                val info = installed[name]
                val isSystem = info?.let {
                    it.applicationInfo?.flags?.and(ApplicationInfo.FLAG_SYSTEM) != 0
                } ?: true
                val isUninstalled = info == null
                val label = info?.let {
                    runCatching { packageManager.getApplicationLabel(it.applicationInfo!!).toString() }.getOrNull()
                } ?: name
                val hasIcon = runCatching {
                    packageManager.getLaunchIntentForPackage(name) != null
                }.getOrDefault(false)

                val never = bundled.isNeverRemove(name, neverRemove)
                val entry = catalog[name]
                val badge = badges[name]?.badge ?: ""

                var suggestion = Suggestion.ASK
                var reason = "Unknown package. Ask — never guessed."
                var risk = "Unknown. Keep it until it is identified."
                if (never != null) {
                    suggestion = Suggestion.KEEP
                    reason = "Never remove: ${never.reason}"
                    risk = "Removing it can break calls, sign-in, updates, or booting."
                } else if (entry != null) {
                    suggestion = Suggestion.REMOVE
                    reason = "${entry.what} (${entry.type}). ${entry.note}".trim()
                    risk = when (entry.risk.lowercase()) {
                        "low" -> "Low risk. Restorable for this user."
                        "medium" -> "Medium risk. Check the interview first."
                        else -> "Restorable for this user."
                    }
                }

                val looksFakeSystem = !isSystem && fakeSystemNames.any {
                    label.equals(it, ignoreCase = true)
                }
                val dangerous = looksFakeSystem || (!hasIcon && !isSystem && looksSuspiciousName(name))
                if (dangerous && never == null) {
                    suggestion = Suggestion.ASK
                    reason = "Flagged for review: " +
                        if (looksFakeSystem) "it wears a fake system name (\"$label\") but is not a system package."
                        else "it has no launcher icon and an unusual name."
                    risk = "Do not remove until it is identified. " +
                        "Revoke admin / accessibility access in Settings first if it holds any."
                }

                out.add(
                    ScannedPackage(
                        packageName = name,
                        label = label,
                        versionName = info?.versionName ?: "",
                        versionCode = versionCodeOf(info),
                        installer = installer,
                        installTime = info?.firstInstallTime ?: 0L,
                        enabled = name !in disabled,
                        isSystem = isSystem,
                        isUninstalled = isUninstalled,
                        hasLauncherIcon = hasIcon,
                        category = categorize(name, isSystem),
                        suggestion = suggestion,
                        reason = reason,
                        risk = risk,
                        udlBadge = badge,
                        isDangerous = dangerous,
                        isNeverRemove = never != null,
                        sizeBytes = usageByPackage[name]?.sizeBytes ?: -1L,
                        foregroundMinutes = usageByPackage[name]?.foregroundMinutes ?: -1L,
                        dataBytes = usageByPackage[name]?.dataBytes ?: -1L,
                    )
                )
                if (index % 50 == 0) onProgress(0.5f + 0.5f * index / total)
            }
            onProgress(1f)

            // Dangerous items first, then the rest grouped by category.
            val sorted = out.sortedWith(
                compareByDescending<ScannedPackage> { it.isDangerous }
                    .thenBy { it.category.ordinal }
                    .thenBy { it.label.lowercase() }
            )
            ScanResult(
                packages = sorted,
                total = out.size,
                systemCount = out.count { it.isSystem && !it.isUninstalled },
                userCount = out.count { !it.isSystem && !it.isUninstalled },
                uninstalledCount = out.count { it.isUninstalled },
                dangerousCount = out.count { it.isDangerous },
            )
        }

    /** Local metadata for installed packages. Uninstalled ones are absent. */
    private fun installedInfoMap(): Map<String, android.content.pm.PackageInfo> {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getInstalledPackages(
                    PackageManager.PackageInfoFlags.of(0)
                ).associateBy { it.packageName }
            } else {
                @Suppress("DEPRECATION")
                packageManager.getInstalledPackages(0).associateBy { it.packageName }
            }
        }.getOrDefault(emptyMap())
    }

    private fun versionCodeOf(info: android.content.pm.PackageInfo?): Long {
        if (info == null) return 0L
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode
        else @Suppress("DEPRECATION") info.versionCode.toLong()
    }

    private fun categorize(packageName: String, isSystem: Boolean): Category {
        return when {
            packageName.startsWith("com.google.") ||
                packageName.startsWith("com.android.") -> if (isSystem) Category.SYSTEM else Category.GOOGLE
            packageName.startsWith("com.samsung.") ||
                packageName.startsWith("com.sec.") ||
                packageName.startsWith("com.miui.") ||
                packageName.startsWith("com.xiaomi.") ||
                packageName.startsWith("com.oplus.") ||
                packageName.startsWith("com.coloros.") ||
                packageName.startsWith("com.oppo.") ||
                packageName.startsWith("com.heytap.") ||
                packageName.startsWith("com.huawei.") ||
                packageName.startsWith("com.motorola.") -> Category.MANUFACTURER
            packageName.startsWith("com.tmobile.") ||
                packageName.startsWith("com.verizon.") ||
                packageName.startsWith("com.att.") ||
                packageName.startsWith("com.vodafone.") ||
                packageName.startsWith("com.orange.") ||
                packageName.startsWith("com.digitalturbine.") ||
                packageName.startsWith("com.ironsource.") ||
                packageName.startsWith("com.aura.") -> Category.CARRIER
            isSystem -> Category.SYSTEM
            packageName.startsWith("com.facebook.") ||
                packageName.startsWith("com.amazon.") ||
                packageName.startsWith("com.netflix.") ||
                packageName.startsWith("com.spotify.") ||
                packageName.startsWith("com.microsoft.") -> Category.THIRD_PARTY
            else -> Category.USER
        }
    }

    private fun looksSuspiciousName(packageName: String): Boolean {
        val lower = packageName.lowercase()
        return listOf("cleaner", "booster", "optimizer", "antivirus", "vpn", "flashlight")
            .any { lower.contains(it) }
    }

    /** Apply a preset as pre-selection only: never-remove entries are
     *  always filtered out, and every selected row still needs approval. */
    fun applyPreset(
        scanned: List<ScannedPackage>,
        preset: Preset,
    ): List<ScannedPackage> {
        val neverRemove = bundled.neverRemove()
        val wanted = preset.packages.toSet()
        return scanned.map { pkg ->
            if (pkg.packageName in wanted &&
                bundled.isNeverRemove(pkg.packageName, neverRemove) == null
            ) {
                pkg.copy(suggestion = Suggestion.REMOVE)
            } else {
                pkg
            }
        }
    }
}
