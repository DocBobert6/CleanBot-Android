package app.muse.cleanbot.data

import android.content.Intent
import android.net.Uri

/**
 * Build 2 (v0.2.0) — deep-links out to the companion apps. Every intent
 * here was checked against the companion app's own source, not guessed:
 *
 * - App Manager (MuntashirAkon/AppManager): `AppDetailsActivity` reads
 *   the package from the intent's data URI (`package:<name>`, via
 *   `SelfUriManager`) or from the `android.intent.extra.PACKAGE_NAME`
 *   extra, and its `AppInfoActivity` alias handles
 *   `ACTION_SHOW_APP_INFO`. The `app-manager://details/<name>` VIEW
 *   URI is the documented fallback.
 * - Hail (aistra0528/Hail, package `com.aistra.hail`): the exported
 *   `ApiActivity` handles `com.aistra.hail.action.FREEZE` with the
 *   package in the `"package"` extra (`HailData.KEY_PACKAGE`), and
 *   `ACTION_SHOW_APP_INFO` with `android.intent.extra.PACKAGE_NAME`,
 *   which opens Hail's per-app sheet with Launch / Freeze / Unfreeze.
 *
 * Two corrections landed with this file:
 * - Hail's package is `com.aistra.hail`, not `me.hail` — the old value
 *   never matched an installed app, so the Hail rows always reported
 *   "Not installed". Fixed in `ShizukuManager.HAIL_PACKAGE` and in
 *   the manifest `<queries>`.
 * - Hail's direct freeze only works for an app that is already in
 *   Hail's checked list: `ApiActivity` throws "Package not checked"
 *   otherwise. The UI says so plainly, and the SHOW_APP_INFO sheet
 *   is the path that adds the app first and then freezes it.
 */
enum class DeepLinkResult {
    /** The intent was sent to the companion app. */
    SENT,
    /** The companion app is not installed; the install page was opened. */
    TARGET_NOT_INSTALLED,
    /** No activity would take the intent. */
    NO_HANDLER,
}

/** Hail's freeze API: action + the extra that carries the package. */
const val HAIL_FREEZE_ACTION = "com.aistra.hail.action.FREEZE"
const val HAIL_PACKAGE_EXTRA = "package"

/** Open an app's details page in App Manager. */
fun appManagerDetailsIntent(packageName: String): Intent =
    Intent(Intent.ACTION_SHOW_APP_INFO, Uri.parse("package:$packageName")).apply {
        setPackage(ShizukuManager.APP_MANAGER_PACKAGE)
        putExtra(Intent.EXTRA_PACKAGE_NAME, packageName)
    }

/** Fallback for App Manager details, via its `app-manager://` scheme. */
fun appManagerDetailsFallbackIntent(packageName: String): Intent =
    Intent(Intent.ACTION_VIEW, Uri.parse("app-manager://details/$packageName")).apply {
        setPackage(ShizukuManager.APP_MANAGER_PACKAGE)
    }

/** Freeze one app through Hail's exported API activity. */
fun hailFreezeIntent(packageName: String): Intent =
    Intent(HAIL_FREEZE_ACTION).apply {
        setPackage(ShizukuManager.HAIL_PACKAGE)
        putExtra(HAIL_PACKAGE_EXTRA, packageName)
    }

/**
 * Open Hail's per-app sheet (Launch / Freeze / Unfreeze). Unlike the
 * direct freeze, this works for an app Hail has never seen: tapping
 * Freeze there adds it to Hail's checked list first.
 */
fun hailAppInfoIntent(packageName: String): Intent =
    Intent(Intent.ACTION_SHOW_APP_INFO).apply {
        setPackage(ShizukuManager.HAIL_PACKAGE)
        putExtra(Intent.EXTRA_PACKAGE_NAME, packageName)
    }
