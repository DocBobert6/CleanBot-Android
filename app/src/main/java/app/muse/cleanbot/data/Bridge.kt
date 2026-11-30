package app.muse.cleanbot.data

/**
 * Build 2 (v0.2.0) — the privilege bridge. CleanBot works with EITHER
 * Shizuku OR Shevery as its bridge to ADB-level package functions.
 * Both speak the same Shizuku API: the client library binds through the
 * binder the server sends to any process that declares the Shizuku
 * provider, and the permission request goes through that binder to the
 * server, which shows its own confirmation dialog. Nothing in that path
 * depends on the manager's package name — that was verified against the
 * Shizuku-API source (dev.rikka.shizuku, `MANAGER_APPLICATION_ID` is
 * defined in `ShizukuProvider` but is not used by the client library's
 * binder or permission path) and by LinkSheet's device test with
 * Shevery 14.6.4 and no Compatibility Stub installed.
 *
 * What this means in practice:
 * - The bridge choice is only about which server app is installed and
 *   started. The scan, review, and removal code never knows the difference.
 * - Shevery's Compatibility Stubs (a fake `moe.shizuku.privileged.api`
 *   package, for apps that hardcode a check for the original Shizuku
 *   package) should NOT be needed by CleanBot, because CleanBot no
 *   longer checks for that package name. It stays as a fallback step
 *   in the UI text if the bridge never shows as running.
 * - On-device testing of the Shevery path on Robert's phone is still
 *   owed: the interop is verified from code and from LinkSheet's
 *   device test, not from CleanBot itself on a phone.
 */
enum class Bridge(
    val packageName: String,
    val displayName: String,
    val releasesUrl: String,
    val note: String,
) {
    SHIZUKU(
        packageName = "moe.shizuku.privileged.api",
        displayName = "Shizuku",
        releasesUrl = "https://github.com/thedjchi/Shizuku/releases",
        note = "thedjchi fork 13.7.0, the build for Android 17. " +
            "The original Shizuku 13.6.0 does not support Android 17.",
    ),
    SHEVERY(
        packageName = "com.hamondev.shevery",
        displayName = "Shevery",
        releasesUrl = "https://github.com/HmnDev-Tech/shevery/releases",
        note = "A fork of Shizuku with Android 16/17 support. Installs " +
            "side-by-side with Shizuku, so you can try it without " +
            "removing Shizuku first.",
    );

    companion object {
        fun fromPackageName(packageName: String): Bridge? =
            entries.find { it.packageName == packageName }

        fun fromStoredName(name: String?): Bridge? =
            entries.find { it.name == name }

        /**
         * The default when the user has never chosen: Shizuku first
         * (it is the bridge this app shipped with), then Shevery,
         * then nothing installed yet.
         */
        fun chooseDefault(installed: Set<Bridge>): Bridge? = when {
            SHIZUKU in installed -> SHIZUKU
            SHEVERY in installed -> SHEVERY
            else -> null
        }
    }
}
