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
 * Everything that talks to Shizuku.
 *
 * How it works:
 * - Shizuku itself is a separate app (thedjchi fork v13.7.0 for Android 17).
 *   It cannot be bundled inside this APK: it is a separate app with its own
 *   signature and it must run as its own server process. This app only
 *   carries the Shizuku client library (dev.rikka.shizuku:api 13.1.0).
 *   13.1.0 is pinned deliberately: it is the newest version whose
 *   [Shizuku.newProcess] is public (13.1.1+ made it private).
 * - When the Shizuku server is running, this app binds through the
 *   Shizuku API, asks the user for permission once (a Shizuku-managed
 *   dialog), and then runs shell package commands as the Shizuku user
 *   through [Shizuku.newProcess]. No root, no bootloader unlock, no flashing.
 * - Uninstall is always `pm uninstall --user 0`: current user only, and
 *   reversible with `cmd package install-existing --user 0`.
 * - After every reboot Shizuku must be started again (wireless debugging
 *   pairing). This app says so on the Shizuku screen and again at close-down.
 */
class ShizukuManager(private val context: Context) {

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        const val CANTA_PACKAGE = "io.github.samolego.canta"
        const val HAIL_PACKAGE = "me.hail"
        const val APP_MANAGER_PACKAGE = "io.github.muntashirakon.AppManager"

        /** Install page for the thedjchi Shizuku 13.7.0 release (Android 17). */
        const val SHIZUKU_FORK_RELEASES_URL =
            "https://github.com/thedjchi/Shizuku/releases"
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

    /** True when the Shizuku server process answers. */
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

    fun currentState(): State {
        if (!isShizukuInstalled()) return State.NOT_INSTALLED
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

    /** Open the Shizuku app so the user can start it. */
    fun openShizukuApp(): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
            ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return true
    }

    /**
     * Run one shell command as the Shizuku user and return its standard
     * output. Throws when Shizuku is not ready.
     */
    suspend fun runShell(command: String): String = withContext(Dispatchers.IO) {
        if (!isRunning() || !hasPermission()) {
            throw IllegalStateException("Shizuku is not ready")
        }
        val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
            ?: throw IllegalStateException("Shizuku could not start the command")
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
     * Full package list through Shizuku, including disabled packages and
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
