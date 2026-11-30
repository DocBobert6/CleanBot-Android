package app.muse.cleanbot

import app.muse.cleanbot.data.Preset
import app.muse.cleanbot.data.RemovalLogEntry
import app.muse.cleanbot.data.buildCantaPresetJson
import app.muse.cleanbot.data.buildCleanBotPresetJson
import app.muse.cleanbot.data.buildRemovalLogJson
import app.muse.cleanbot.data.isValidPackageName
import app.muse.cleanbot.data.mergeRemovalLogs
import app.muse.cleanbot.data.parsePresetJson
import app.muse.cleanbot.data.parseRemovalLogJson
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Build 2 (v0.2.0) — export / import. The Canta shape is checked
 * against Canta's own format (samolego/Canta, `PresetJson.kt`):
 * `name`, `description`, `createdDate`, `version`, `apps` as an array
 * of package-name strings, sorted. Import accepts that and the legacy
 * `{ "packageName": ... }` object form.
 */
class ExportImportTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun cantaExportHasCantasShapeAndSortedApps() {
        val text = buildCantaPresetJson(
            name = "CleanBot approved 2026-11-30",
            description = "Test",
            packages = listOf("com.example.zed", "com.example.alpha", "not a package"),
            createdDateMillis = 1764518400000L,
        )
        val root = json.parseToJsonElement(text).jsonObject
        // Keys in Canta's own order.
        val order = listOf("name", "description", "createdDate", "version", "apps")
        val positions = order.map { text.indexOf("\"$it\"") }
        assertTrue(positions.zipWithNext().all { (a, b) -> a < b })
        assertEquals("CleanBot approved 2026-11-30", root["name"]?.jsonPrimitive?.content)
        assertEquals(1764518400000L, root["createdDate"]?.jsonPrimitive?.content?.toLong())
        assertEquals("1.0", root["version"]?.jsonPrimitive?.content)
        // Sorted, and the invalid package name dropped.
        val apps = root["apps"]?.jsonArray?.map { it.jsonPrimitive.content }
        assertEquals(listOf("com.example.alpha", "com.example.zed"), apps)
    }

    @Test
    fun cantaExportRoundTripsThroughTheParser() {
        val text = buildCantaPresetJson(
            name = "Preset",
            description = "D",
            packages = listOf("com.example.one", "com.example.two"),
            createdDateMillis = 1000L,
        )
        val parsed = parsePresetJson(text)
        assertEquals("Preset", parsed?.name)
        assertEquals("canta", parsed?.format)
        assertEquals(listOf("com.example.one", "com.example.two"), parsed?.packages)
    }

    @Test
    fun parserAcceptsCantasLegacyObjectForm() {
        val text = """
            {
              "name": "Legacy",
              "description": "Old Canta export",
              "createdDate": 1753426922909,
              "version": "1.0",
              "apps": [
                { "packageName": "com.google.android.youtube" },
                { "packageName": "com.example.bad name" }
              ]
            }
        """.trimIndent()
        val parsed = parsePresetJson(text)
        assertEquals("Legacy", parsed?.name)
        assertEquals("canta", parsed?.format)
        // The invalid name is dropped.
        assertEquals(listOf("com.google.android.youtube"), parsed?.packages)
    }

    @Test
    fun parserAcceptsCleanBotPresetAndRejectsGarbage() {
        val preset = Preset(
            name = "Mine",
            description = "D",
            packages = listOf("com.example.b", "com.example.a"),
        )
        val parsed = parsePresetJson(buildCleanBotPresetJson(preset))
        assertEquals("Mine", parsed?.name)
        assertEquals("cleanbot", parsed?.format)
        assertEquals(listOf("com.example.a", "com.example.b"), parsed?.packages)

        assertNull(parsePresetJson("not json at all"))
        assertNull(parsePresetJson("""{"apps": []}""")) // name is required
        assertNull(parsePresetJson("""{"name": "No lists"}"""))
    }

    @Test
    fun packageNameValidationMatchesCantasGrammar() {
        assertTrue(isValidPackageName("com.example.app"))
        assertTrue(isValidPackageName("android")) // single segment allowed
        assertTrue(isValidPackageName("com.example.app2_x"))
        assertFalse(isValidPackageName("not a package"))
        assertFalse(isValidPackageName("com.example."))
        assertFalse(isValidPackageName(".com.example"))
        assertFalse(isValidPackageName("com..example"))
        assertFalse(isValidPackageName("1com.example"))
        assertFalse(isValidPackageName(""))
    }

    @Test
    fun removalLogRoundTripsAndMergeDedupes() {
        val entries = listOf(
            RemovalLogEntry("2026-11-30", 1, "com.example.a", "A", "reason", "low"),
            RemovalLogEntry("2026-11-30", 1, "com.example.b", "B", "reason", "low", restored = true),
        )
        val parsed = parseRemovalLogJson(buildRemovalLogJson(entries))
        assertEquals(entries, parsed)
        assertNull(parseRemovalLogJson("garbage"))

        val imported = listOf(
            RemovalLogEntry("2026-11-30", 1, "com.example.a", "A", "reason", "low"),
            RemovalLogEntry("2026-12-01", 2, "com.example.c", "C", "reason", "low"),
        )
        val (merged, fresh) = mergeRemovalLogs(entries, imported)
        assertEquals(1, fresh)
        assertEquals(3, merged.size)
        assertEquals("com.example.c", merged.last().packageName)
    }
}
