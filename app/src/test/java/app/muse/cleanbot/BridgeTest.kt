package app.muse.cleanbot

import app.muse.cleanbot.data.Bridge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
}
