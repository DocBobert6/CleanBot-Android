package app.muse.cleanbot.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Build 2 (v0.2.0) — export and import of the removal log and presets,
 * including Canta-format preset export.
 *
 * The Canta format is verified against Canta's own source
 * (samolego/Canta, `PresetJson.kt` on main): a preset is JSON with
 * `name`, `description`, `createdDate` (epoch milliseconds), `version`
 * (`"1.0"`), and `apps` — an array of package-name strings, sorted,
 * pretty-printed. Canta's importer also accepts the legacy shape where
 * each app is an object, `{ "packageName": "..." }`, so this parser
 * accepts both; the exporter always writes the current string form.
 * `name` is required on import; `description` defaults to empty,
 * `createdDate` to 0, `version` to `"1.0"`. Package names that are not
 * syntactically valid are dropped — Canta does the same, because
 * imported names end up in shell commands.
 *
 * CleanBot's own preset format is the same idea with a different key:
 * `{ "name", "description", "packages": [...] }` — the shape of the
 * `Preset` model in Models.kt.
 *
 * Everything here is pure: no Android classes, so it is unit-tested
 * directly. Imported data is untrusted by design — nothing here runs
 * a command or touches the package manager.
 */

/** Canta's package-name grammar, copied from Canta's `PackageName.kt`. */
private val PACKAGE_NAME_REGEX =
    Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)*$")

fun isValidPackageName(name: String): Boolean = PACKAGE_NAME_REGEX.matches(name)

/**
 * NOTE: `encodeDefaults = true` is load-bearing. kotlinx.serialization
 * defaults it to false, so a property holding its default value is
 * dropped from the output — and `CantaPresetExport.version` defaults
 * to `"1.0"`, so the `version` key vanished from the export entirely
 * (caught by `ExportImportTest` on CI, 2026-11-30). Canta's own
 * exporter always writes `version`, so this must too.
 */
private val prettyJson = Json { prettyPrint = true; encodeDefaults = true }
private val lenientJson = Json { ignoreUnknownKeys = true }

/** The exact JSON Canta itself writes when it exports a preset. */
@Serializable
data class CantaPresetExport(
    val name: String,
    val description: String,
    val createdDate: Long,
    val version: String = "1.0",
    val apps: List<String>,
)

/** A preset read back from a file or pasted text, in either format. */
data class ParsedPreset(
    val name: String,
    val description: String,
    val packages: List<String>,
    /** Which format the file was in: "canta" or "cleanbot". */
    val format: String,
)

fun buildCantaPresetJson(
    name: String,
    description: String,
    packages: Collection<String>,
    createdDateMillis: Long,
): String = prettyJson.encodeToString(
    CantaPresetExport(
        name = name,
        description = description,
        createdDate = createdDateMillis,
        apps = packages.filter { isValidPackageName(it) }.sorted(),
    )
)

fun buildCleanBotPresetJson(preset: Preset): String =
    prettyJson.encodeToString(
        preset.copy(packages = preset.packages.filter { isValidPackageName(it) }.sorted())
    )

/**
 * Parse a preset from JSON text. Tries CleanBot's own shape first
 * (`packages`), then Canta's (`apps`, string or legacy-object form).
 * Returns null when the text is not a preset in either shape.
 */
fun parsePresetJson(text: String): ParsedPreset? = runCatching {
    val root = lenientJson.parseToJsonElement(text).jsonObject
    val name = root["name"]?.jsonPrimitive?.content ?: return@runCatching null

    // CleanBot's own shape: "packages" is an array of strings.
    val cleanBotPackages = root["packages"]?.let { readPackageArray(it) }
    if (cleanBotPackages != null) {
        return@runCatching ParsedPreset(
            name = name,
            description = root["description"]?.jsonPrimitive?.content ?: "",
            packages = cleanBotPackages,
            format = "cleanbot",
        )
    }

    // Canta's shape: "apps" is an array of strings (current) or of
    // { "packageName": "..." } objects (legacy).
    val cantaPackages = root["apps"]?.let { readPackageArray(it) } ?: return@runCatching null
    ParsedPreset(
        name = name,
        description = root["description"]?.jsonPrimitive?.content ?: "",
        packages = cantaPackages,
        format = "canta",
    )
}.getOrNull()

/** Read a package list from a JSON array in either Canta shape. */
private fun readPackageArray(element: kotlinx.serialization.json.JsonElement): List<String>? {
    val array = runCatching { element.jsonArray }.getOrNull() ?: return null
    val packages = mutableListOf<String>()
    for (item in array) {
        val packageName = try {
            // Current Canta form: a plain string.
            item.jsonPrimitive.content
        } catch (_: IllegalArgumentException) {
            // Legacy Canta form: { "packageName": "..." }.
            runCatching { item.jsonObject["packageName"]?.jsonPrimitive?.content }.getOrNull()
        }
        if (packageName != null && isValidPackageName(packageName)) {
            packages.add(packageName)
        }
    }
    return packages
}

/** The removal log as JSON, for export. */
fun buildRemovalLogJson(entries: List<RemovalLogEntry>): String =
    prettyJson.encodeToString(entries)

/** Parse a removal log back from JSON text. Null when it is not one. */
fun parseRemovalLogJson(text: String): List<RemovalLogEntry>? =
    runCatching { lenientJson.decodeFromString<List<RemovalLogEntry>>(text) }.getOrNull()

/**
 * Merge an imported log into the one already stored. An entry is a
 * duplicate when package, date, and batch all match — duplicates are
 * dropped, and imported entries are appended after the existing ones.
 * Returns the merged list and how many imported entries were new.
 */
fun mergeRemovalLogs(
    existing: List<RemovalLogEntry>,
    imported: List<RemovalLogEntry>,
): Pair<List<RemovalLogEntry>, Int> {
    val seen = existing.map { Triple(it.packageName, it.date, it.batch) }.toSet()
    val fresh = imported.filter { Triple(it.packageName, it.date, it.batch) !in seen }
    return (existing + fresh) to fresh.size
}
