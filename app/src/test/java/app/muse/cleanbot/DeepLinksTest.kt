package app.muse.cleanbot

import android.content.Intent
import app.muse.cleanbot.data.HAIL_FREEZE_ACTION
import app.muse.cleanbot.data.ShizukuManager
import app.muse.cleanbot.data.appManagerDetailsFallbackIntent
import app.muse.cleanbot.data.appManagerDetailsIntent
import app.muse.cleanbot.data.hailAppInfoIntent
import app.muse.cleanbot.data.hailFreezeIntent
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Build 2 (v0.2.0) — the deep-link intents, checked against the
 * companion apps' own sources. Hail's package is `com.aistra.hail`
 * (an earlier build used `me.hail`, which matches nothing installed);
 * the freeze action is `com.aistra.hail.action.FREEZE` with the
 * package in the `"package"` extra.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DeepLinksTest {

    @Test
    fun hailPackageIsTheRealOne() {
        assertEquals("com.aistra.hail", ShizukuManager.HAIL_PACKAGE)
    }

    @Test
    fun hailFreezeIntentTargetsHailsApi() {
        val intent = hailFreezeIntent("com.example.app")
        assertEquals(HAIL_FREEZE_ACTION, intent.action)
        assertEquals("com.aistra.hail.action.FREEZE", intent.action)
        assertEquals("com.aistra.hail", intent.`package`)
        assertEquals("com.example.app", intent.getStringExtra("package"))
    }

    @Test
    fun hailAppInfoIntentCarriesThePackageExtra() {
        val intent = hailAppInfoIntent("com.example.app")
        assertEquals(Intent.ACTION_SHOW_APP_INFO, intent.action)
        assertEquals("com.aistra.hail", intent.`package`)
        assertEquals(
            "com.example.app",
            intent.getStringExtra(Intent.EXTRA_PACKAGE_NAME),
        )
    }

    @Test
    fun appManagerDetailsIntentUsesPackageUri() {
        val intent = appManagerDetailsIntent("com.example.app")
        assertEquals(Intent.ACTION_SHOW_APP_INFO, intent.action)
        assertEquals("io.github.muntashirakon.AppManager", intent.`package`)
        assertEquals("package:com.example.app", intent.data.toString())
        assertEquals(
            "com.example.app",
            intent.getStringExtra(Intent.EXTRA_PACKAGE_NAME),
        )
    }

    @Test
    fun appManagerFallbackIntentUsesAppManagerScheme() {
        val intent = appManagerDetailsFallbackIntent("com.example.app")
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertEquals("io.github.muntashirakon.AppManager", intent.`package`)
        assertEquals("app-manager://details/com.example.app", intent.data.toString())
    }
}
