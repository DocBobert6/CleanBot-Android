package app.muse.cleanbot.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Everything that talks to the privilege bridge (Shizuku or Shevery)
 * and to the companion apps.
 *
 * How it works:
 * - The bridge is a separate app. It cannot be bundled inside this APK:
 *   it is a separate app with its own signature and it must run as its
 *   own server process. This app only carries the Shizuku client library
 *   (dev.rikka.shizuku:api 13.1.0). 13.1.0 is pinned deliberately: it is
 *   the newest version whose [Shizuku.newProcess] is public (13.1.1+
 *   made it private).
 * - Build 2 (v0.2.0): the bridge is EITHER Shizuku (thedjchi fork
 *   v13.7.0 for Android 17) OR Shevery (HmnDev-Tech/shevery). Both
 *   speak the same Shizuku API — see `Bridge.kt` for why the client
 *   code does not care which one is running. The user picks one on
 *   the Bridge screen and the choice is remembered.
 * - When the bridge server is running, this app binds through the
 *   Shizuku API, asks the user for permission once (a bridge-managed
 *   dialog), and then runs shell package commands as the bridge user
 *   through [Shizuku.newProcess]. No root, no bootloader unlock, no flashing.
 * - Uninstall is always `pm uninstall --user 0`: current user only, and
 *   reversible with `cmd package install-existing --user 0`.
 * - After every reboot the bridge must be started again (wireless
 *   debugging pairing). This app says so on the Bridge screen and
 *   again at close-down.
 */
class ShizukuManager(private val context: Context) {

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        const val SHEVERY_PACKAGE = "com.hamondev.shevery"
        const val CANTA_PACKAGE = "io.github.samolego.canta"

        /**
         * Hail's real package is `com.aistra.hail`. An earlier build
         * used `me.hail`, which matches nothing installed — the Hail
         * row always reported "Not installed" and no Hail deep-link
         * could ever resolve. Fixed in Build 2 (v0.2.0).
         */
        const val HAIL_PACKAGE = "com.aistra.hail"
        const val APP_MANAGER_PACKAGE = "io.github.muntashirakon.AppManager"

        /** Install page for the thedjchi Shizuku 13.7.0 release (Android 17). */
        const val SHIZUKU_FORK_RELEASES_URL =
            "https://github.com/thedjchi/Shizuku/releases"

        /** Install page for Shevery releases. */
        const val SHEVERY_RELEASES_URL =
            "https://github.com/HmnDev-Tech/shevery/releases"
        const val CANTA_URL = "https://github.com/samolego/Canta/releases"
        const val HAIL_URL = "https://github.com/aistra0528/Hail/releases"
        const val APP_MANAGER_URL =
            "https://github.com/MuntashirAkon/AppManager/releases"
    }

    enum class State {
        NOT_INSTALLED,
        INSTALLED_NOT_RUNNING,
        RUNNING_NO_PERMISSION,
        READY,
    }

    /** The bridge the user picked on the Bridge screen. */
    var selectedBridge: Bridge = Bridge.SHIZUKU

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        onBinderChanged?.invoke()
    }
    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        onBinderChanged?.invoke()
    }
    private val permissionListener =
        Shizuku.OnRequestPermissionResultListener { _, _ ->
            onBinderChanged?.invoke()
        }

    /** Called whenever the binder or the permission state may have changed. */
    var onBinderChanged: (() -> Unit)? = null

    fun startListening() {
        Shizuku.addBinderReceivedListener(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionListener)
    }

    fun stopListening() {
        Shizuku.removeBinderReceivedListener(binderReceivedListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
        Shizuku.removeRequestPermissionResultListener(permissionListener)
    }

    fun isInstalled(packageName: String): Boolean = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                packageName,
                PackageManager.PackageInfoFlags.of(0),
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(packageName, 0)
        }
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    fun isShizukuInstalled(): Boolean = isInstalled(SHIZUKU_PACKAGE)

    /** Which of the two bridges are installed on this phone. */
    fun installedBridges(): Set<Bridge> =
        Bridge.entries.filter { isInstalled(it.packageName) }.toSet()

    /** True when the bridge server process answers. Bridge-agnostic:
     *  the binder arrives from whichever server is running. */
    fun isRunning(): Boolean = try {
        Shizuku.pingBinder()
    } catch (_: Exception) {
        false
    }

    fun hasPermission(): Boolean = try {
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: Exception) {
        false
    }

    fun requestPermission() {
        if (!isRunning()) return
        Shizuku.requestPermission(0)
    }

    /** State of the SELECTED bridge. */
    fun currentState(): State {
        if (!isInstalled(selectedBridge.packageName)) return State.NOT_INSTALLED
        if (!isRunning()) return State.INSTALLED_NOT_RUNNING
        if (!hasPermission()) return State.RUNNING_NO_PERMISSION
        return State.READY
    }

    /** Open an install page in the browser. Nothing is downloaded by this app. */
    fun openInstallPage(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    /** Open the selected bridge app so the user can start it. */
    fun openBridgeApp(): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(selectedBridge.packageName)
            ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return true
    }

    /** Open the Shizuku app so the user can start it. Kept for callers
     *  that mean Shizuku specifically; the Bridge screen uses
     *  [openBridgeApp]. */
    fun openShizukuApp(): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
            ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return true
    }

    /**
     * Open one app's details page in App Manager. Tries the
     * SHOW_APP_INFO deep-link first, then App Manager's own
     * `app-manager://` scheme. When App Manager is not installed,
     * opens its install page instead. Never crashes.
     */
    fun openInAppManager(packageName: String): DeepLinkResult {
        for (intent in listOf(
            appManagerDetailsIntent(packageName),
            appManagerDetailsFallbackIntent(packageName),
        )) {
            if (intent.resolveActivity(context.packageManager) != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(intent) }.onSuccess {
                    return DeepLinkResult.SENT
                }
            }
        }
        if (!isInstalled(APP_MANAGER_PACKAGE)) {
            openInstallPage(APP_MANAGER_URL)
            return DeepLinkResult.TARGET_NOT_INSTALLED
        }
        return DeepLinkResult.NO_HANDLER
    }

    /**
     * Freeze one app through Hail's exported API. Sends the freeze
     * intent directly — no extra tap when it works. Two honest limits:
     * Hail only freezes an app that is already in its checked list
     * (otherwise Hail shows its own "Package not checked" error), and
     * this call cannot see whether Hail's freeze itself succeeded.
     * When Hail is not installed, its install page opens instead.
     * For an app Hail has never seen, use [openInHail]: its sheet
     * adds the app first and then freezes it.
     */
    fun freezeWithHail(packageName: String): DeepLinkResult {
        val intent = hailFreezeIntent(packageName)
        if (intent.resolveActivity(context.packageManager) == null) {
            if (!isInstalled(HAIL_PACKAGE)) {
                openInstallPage(HAIL_URL)
                return DeepLinkResult.TARGET_NOT_INSTALLED
            }
            return DeepLinkResult.NO_HANDLER
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent) }
            .fold(
                onSuccess = { DeepLinkResult.SENT },
                onFailure = { DeepLinkResult.NO_HANDLER },
            )
    }

    /**
     * Open Hail's per-app sheet for one app (Launch / Freeze /
     * Unfreeze). This is the path for an app Hail has never seen:
     * tapping Freeze there adds it to Hail's checked list first.
     */
    fun openInHail(packageName: String): DeepLinkResult {
        val intent = hailAppInfoIntent(packageName)
        if (intent.resolveActivity(context.packageManager) == null) {
            if (!isInstalled(HAIL_PACKAGE)) {
                openInstallPage(HAIL_URL)
                return DeepLinkResult.TARGET_NOT_INSTALLED
            }
            return DeepLinkResult.NO_HANDLER
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching { context.startActivity(intent) }
            .fold(
                onSuccess = { DeepLinkResult.SENT },
                onFailure = { DeepLinkResult.NO_HANDLER },
            )
    }

    /**
     * Run one shell command as the bridge user and return its standard
     * output. Throws when the bridge is not ready.
     */
    suspend fun runShell(command: String): String = withContext(Dispatchers.IO) {
        if (!isRunning() || !hasPermission()) {
            throw IllegalStateException("Bridge is not ready")
        }
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
            ?: throw IllegalStateException("Bridge could not start the command")
        val output = StringBuilder()
        BufferedReader(InputStreamReader(process.inputStream)).use { reader ->
            var line: String?
            while (reader.readLine().also { line = it } != null) {
                output.appendLine(line)
            }
        }
        process.waitFor()
        output.toString()
    }

    /**
     * Full package list through the bridge, including disabled packages and
     * packages already uninstalled for this user.
     * `pm list packages -u` lists uninstalled ones too; `-i` adds the
     * installer package name. One line looks like:
     * `package:com.example.app installer=com.android.vending`
     */
    suspend fun listAllPackagesRaw(): List<Pair<String, String>> {
        val out = runShell("pm list packages -u -i --user 0")
        val result = mutableListOf<Pair<String, String>>()
        for (line in out.lines()) {
            val trimmed = line.trim()
            if (!trimmed.startsWith("package:")) continue
            val body = trimmed.removePrefix("package:")
            val parts = body.split(" installer=")
            val name = parts[0].trim()
            val installer = if (parts.size > 1) parts[1].trim() else ""
            if (name.isNotEmpty()) result.add(name to installer)
        }
        return result
    }

    /** Packages currently disabled for this user. */
    suspend fun listDisabledPackages(): Set<String> {
        val out = runShell("pm list packages -d --user 0")
        return out.lines()
            .map { it.trim().removePrefix("package:").trim() }
            .filter { it.isNotEmpty() }
            .toSet()
    }

    /**
     * Uninstall for the current user only. The app stays on the system
     * partition, so it can be restored. Returns true on success.
     */
    suspend fun uninstall(packageName: String): Boolean {
        val out = runShell("pm uninstall --user 0 $packageName")
        return out.contains("Success", ignoreCase = true)
    }

    /**
     * Restore a package uninstalled for this user. Returns true on success.
     */
    suspend fun restore(packageName: String): Boolean {
        val out = runShell("cmd package install-existing --user 0 $packageName")
        return out.contains("Success", ignoreCase = true) ||
            out.contains("already installed", ignoreCase = true)
    }

    /** True when the default home app still resolves (launcher is alive). */
    fun isLauncherAlive(): Boolean {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolve = context.packageManager.resolveActivity(intent, 0)
        return resolve != null
    }
}
