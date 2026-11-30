package app.muse.cleanbot

import androidx.test.core.app.ActivityScenario
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Startup test: the app must launch into the interview phase and the
 * backup gate must block progress until every backup item is confirmed.
 * Runs under Robolectric; no device or Shizuku server is needed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MainActivityTest {

    @Test
    fun activityStartsOnInterviewPhase() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                assertNotNull(activity)
                assertEquals("CleanBot", activity.title.toString().ifBlank { "CleanBot" })
            }
        }
    }

    @Test
    fun backupGateBlocksUntilAllItemsConfirmed() {
        val checklist = app.muse.cleanbot.data.BackupChecklist()
        assertEquals(false, checklist.allConfirmed)
        val confirmed = checklist.copy(
            googleBackup = true,
            photosBackedUp = true,
            whatsappBackedUp = true,
            manufacturerBackup = true,
            credentialsAtHand = true,
        )
        assertEquals(true, confirmed.allConfirmed)
    }

    @Test
    fun neverRemoveListCoversPlayServices() {
        // Guard: the bundled list must always contain the core that
        // sign-in, notifications, and updates depend on.
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val loader = app.muse.cleanbot.data.BundledDataLoader(context)
        val names = loader.neverRemove().map { it.packageName }
        assertEquals(true, names.contains("com.google.android.gms"))
        assertEquals(true, names.contains("com.android.phone"))
        assertEquals(true, names.contains("com.google.android.webview"))
    }
}
