package app.muse.cleanbot.data

/**
 * Build 2 (v0.2.0) — the privilege bridge. CleanBot works with EITHER
 * Shizuku OR Shevery as its bridge to ADB-level package functions.
 * Both speak the same Shizuku API: the client library binds through the
 * binder the server sends to any process that declares the Shizuku
 * provider, and the permission request goes through that binder to the
 * server, which shows its own confirmation dialog.
 *
 * The provider authority is load-bearing. The server delivers its
 * binder by looking the provider up by authority
 * `<package>.shizuku` — that exact name, per the Shizuku-API README,
 * the provider Javadoc, and the demo manifest, and every working
 * client uses it. v0.2.0 declared the provider as
 * `<package>.shizuku.provider` instead, so the server's lookup found
 * nothing, the binder was never delivered, `Shizuku.pingBinder()`
 * stayed false, and the bridge never showed as running on-device in
 * any build — all prior verification was CI + APK parsing only.
 * Fixed in v0.2.1: the authority is now `<package>.shizuku`, guarded
 * by a regression test (BridgeTest) and by tools/check_manifest_dex.py.
 * Do not rename it.
 *
 * Shevery's Compatibility Stubs: Shevery 14.6 and later deprecate the
 * Shizuku API in favour of the native Shevery API. Legacy Shizuku apps
 * need Compatibility Stubs enabled in Shevery's Settings to be served
 * the Shizuku binder at all. That is fallback guidance in the UI, not
 * a claim that the stub is unnecessary — the v0.2.0 claim that no stub
 * was needed was disproved on Robert's phone (Shevery 14.6, then 15.0,
 * running, stub enabled, CleanBot still "not running" — because the
 * authority, not the stub, was the fault).
 *
 * On-device proof is still owed: the Bridge screen showing Shevery
 * running on Robert's phone. CI cannot prove binder delivery.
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
