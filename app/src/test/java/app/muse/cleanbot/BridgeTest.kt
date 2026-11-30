package app.muse.cleanbot

import app.muse.cleanbot.data.Bridge
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Build 2 (v0.2.0) — the bridge choice is pure logic: which bridge a
 * package name means, and which bridge is the default when the user
 * has never chosen.
 */
class BridgeTest {

    @Test
    fun fromPackageNameFindsBothBridges() {
        assertEquals(Bridge.SHIZUKU, Bridge.fromPackageName("moe.shizuku.privileged.api"))
        assertEquals(Bridge.SHEVERY, Bridge.fromPackageName("com.hamondev.shevery"))
        assertNull(Bridge.fromPackageName("com.example.other"))
    }

    @Test
    fun fromStoredNameRoundTrips() {
        assertEquals(Bridge.SHEVERY, Bridge.fromStoredName("SHEVERY"))
        assertEquals(Bridge.SHIZUKU, Bridge.fromStoredName("SHIZUKU"))
        assertNull(Bridge.fromStoredName("UNKNOWN"))
        assertNull(Bridge.fromStoredName(null))
    }

    @Test
    fun chooseDefaultPrefersShizukuThenShevery() {
        assertEquals(
            Bridge.SHIZUKU,
            Bridge.chooseDefault(setOf(Bridge.SHIZUKU, Bridge.SHEVERY)),
        )
        assertEquals(Bridge.SHIZUKU, Bridge.chooseDefault(setOf(Bridge.SHIZUKU)))
        assertEquals(Bridge.SHEVERY, Bridge.chooseDefault(setOf(Bridge.SHEVERY)))
        assertNull(Bridge.chooseDefault(emptySet()))
    }

    /**
     * v0.2.1 regression: the Shizuku provider authority MUST be exactly
     * "<package>.shizuku". The server delivers its binder by looking
     * the provider up by that name; v0.2.0 declared
     * "app.muse.cleanbot.shizuku.provider", the lookup found nothing,
     * the binder was never delivered, and the bridge never showed as
     * running on-device in any build. This parses the real source
     * manifest (Gradle unit tests run with the module dir as the
     * working directory), so it fails on the old authority and passes
     * on the fixed one. Do not weaken it.
     */
    @Test
    fun shizukuProviderAuthorityIsPackageDotShizuku() {
        val manifest = File("src/main/AndroidManifest.xml")
        assertTrue(
            "expected the source manifest at ${manifest.absolutePath}",
            manifest.isFile,
        )
        val doc = DocumentBuilderFactory.newInstance()
            .newDocumentBuilder().parse(manifest)
        val providers = doc.getElementsByTagName("provider")
        var found = false
        for (i in 0 until providers.length) {
            val element = providers.item(i)
            val name = element.attributes
                .getNamedItem("android:name")?.nodeValue ?: continue
            if (!name.endsWith("ShizukuProvider")) continue
            found = true
            val authorities = element.attributes
                .getNamedItem("android:authorities")?.nodeValue
            assertEquals(
                "Shizuku provider authority must be <package>.shizuku — " +
                    "the server looks the provider up by that exact name " +
                    "to deliver the binder",
                "app.muse.cleanbot.shizuku",
                authorities,
            )
        }
        if (!found) fail("no ShizukuProvider declared in AndroidManifest.xml")
    }
}
