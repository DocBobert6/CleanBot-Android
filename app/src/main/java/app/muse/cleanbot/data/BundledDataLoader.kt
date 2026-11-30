package app.muse.cleanbot.data

import android.content.Context
import kotlinx.serialization.json.Json

/**
 * Loads the reference data bundled in assets/. Everything in here ships
 * inside the APK, so the scan and the review table work with no network.
 * Package names are kept exact; the descriptions are written for this app.
 */
class BundledDataLoader(context: Context) {

    private val assets = context.assets
    private val json = Json { ignoreUnknownKeys = true }

    private fun readAsset(name: String): String =
        assets.open(name).bufferedReader().use { it.readText() }

    fun neverRemove(): List<NeverRemoveEntry> =
        json.decodeFromString(readAsset("never_remove.json"))

    fun bloatCatalog(): List<BloatEntry> =
        json.decodeFromString(readAsset("bloat_catalog.json"))

    fun udlBadges(): List<UdlBadge> =
        json.decodeFromString(readAsset("udl_badges.json"))

    fun securityAudit(): SecurityAuditData =
        json.decodeFromString(readAsset("security_audit.json"))

    fun preset(name: String): Preset =
        json.decodeFromString(readAsset(name))

    fun conservativePreset(): Preset = preset("preset_conservative.json")

    fun moderatePreset(): Preset = preset("preset_moderate.json")

    /** True when [packageName] is on the never-remove list, honoring `*` suffixes. */
    fun isNeverRemove(packageName: String, list: List<NeverRemoveEntry>): NeverRemoveEntry? {
        for (entry in list) {
            val pattern = entry.packageName
            if (pattern.endsWith("*")) {
                if (packageName.startsWith(pattern.dropLast(1))) return entry
            } else if (packageName == pattern) {
                return entry
            }
        }
        return null
    }
}
