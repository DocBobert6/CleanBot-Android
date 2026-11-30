# CleanBot — Muse version (Android only)

Repo: **DocBobert6/CleanBot-Android**. App name: **CleanBot**.
This is a fork of Mingo07-dev/Clean_your_phone, renamed to
CleanBot-Android. The app in this repo is a new Android app, not the
original skill — see below.

An Android phone-cleanup app: interview, backup gate, deep scan through
Shizuku, an explained Remove / Keep / Ask table, explicit approval,
reversible removal in small batches, re-scan and testing, and a removal
log with restore. Kotlin + Jetpack Compose (Material 3), single Activity.

This is the Muse (Meta) version, adapted from that original project
(MIT). See `LICENSE` for attribution. Android only. There is no
other-platform mode in this app.

- App name: **CleanBot**
- App ID: `app.muse.cleanbot`
- Version: **0.2.0-build1** (versionCode 2) — Build 1 of v0.2.0:
  review-table search / filter / sort and per-app size, foreground
  time, and data use. v0.1.0 shipped 2026-11-30 (release v0.1.0).
- Target phone: Pixel 10a, Android 17 QPR3
- minSdk 31, targetSdk 37, compileSdk 37
- Distribution: **GitHub releases only**, numbered releases
- Status: **v0.2.0-build1 is in development — no release yet.** A release is
  published only after CI is green and the APK is verified from a
  download of the release artifact. Do not treat this README as
  evidence the app is built or released.

## Requirements

- Android 11 or later for the on-device flow (wireless debugging).
  The app targets Android 17 on the Pixel 10a.
- **Shizuku, the thedjchi fork, version 13.7.0.** This is the build for
  Android 17. The original Shizuku 13.6.0 is not an option for this
  phone — it predates Android 17 and does not support it.
  Install it from the thedjchi Shizuku releases page on GitHub.
- Optional companion apps, each a separate install:
  - **Canta 4.1.0** — on-device remover with an Uninstalled tab to restore.
  - **Hail** — freeze / disable apps instead of uninstalling them.
  - **App Manager** — deeper package inspection (installer, version, date).

### Shizuku and Canta cannot be bundled inside this APK

This matters, so it is stated plainly: Shizuku and Canta are separate
apps with separate signatures, and Shizuku must run as its own server
process. This app only carries the Shizuku client library
(`dev.rikka.shizuku:api`, version 13.1.0, pinned in
`gradle/libs.versions.toml`). That pin is deliberate, not the latest
published artifact: 13.1.0 is the newest version whose
`Shizuku.newProcess` is public — 13.1.1 through 13.1.5 made it
private, which breaks running shell commands (verified against the
published AARs; CI proved it). Do not upgrade past 13.1.0 without
rewriting `runShell` in `ShizukuManager.kt`. Do not confuse
the server version (13.7.0) with the client library version (13.1.0),
and do not assume the server embeds that exact client version — that
has not been verified either. None of Shizuku, Canta, Hail, or App
Manager is bundled in this APK: each is a separate app with its own
signature and its own install.

## The workflow

The app has 8 numbered phases, plus a security audit between the scan
and the review, and a log and a close-down step at the end — 11 screens
in `MainActivity`, in this order. The numbering below matches the
titles in `data/Models.kt`, not 0–8.

1. **Interview** — one question at a time, then a summary.
   Phone make, model, and version are filled in automatically from the
   device (`Build.MANUFACTURER`, `Build.MODEL`, Android release / API
   level) and the user only corrects the line. Who uses the phone and
   for what, apps used every day, functions that must not disappear
   (camera, gallery, alarm, calculator, torch, FM radio, recorder,
   notes, calendar, contactless payments / NFC, smartwatch or earbuds,
   Android Auto, accessibility), preferred browser / SMS app / dialer,
   accounts and services used, fresh vs in-use phone, and specific
   problems (ads, notifications, slowness, battery, unknown apps,
   suspected scam or stalkerware). The interview cannot be confirmed
   until the phone and the daily apps are named.
2. **Backup gate (blocking)** — Google backup current, photos and videos
   backed up, WhatsApp chat backup, manufacturer backup if present, and
   2FA / authenticator codes plus banking / ID credentials at hand.
   No progress to scan or removal until every item is confirmed.
3. **Shizuku ready** — detects whether Shizuku is installed and running,
   guides pairing through wireless debugging (Developer options >
   wireless debugging > pairing code > start), and offers install links
   for Canta, Hail, and App Manager.
4. **Deep scan** — binds to the Shizuku service, requests permission,
   and lists ALL packages through Shizuku shell package commands:
   system, user, disabled, and previously uninstalled. The installer
   comes from Shizuku; version, install date, and label come from the
   local PackageManager and are present only for installed packages —
   uninstalled packages show no version and no install date. Shows
   counts and progress. When usage access is granted (Settings >
   Special app access > Usage access), the scan also collects each
   app's size, foreground time, and data use for the last 7 days;
   without it those rows say "not available" and the scan still works.
- **Security audit** (between scan and review, unnumbered) — guided
  checklist, because Canta does not do this: device admins, device /
  profile owner, accessibility services, notification listeners,
  overlay permission, install-unknown-apps permission, usage access,
  sideloaded apps by installer, VPN / always-on VPN / private DNS,
  user CA certificates, default apps and roles, Play Protect on/off,
  security patch level. Plus stalkerware signs: apps with no launcher
  icon holding accessibility or admin rights, fake system names
  ("System Service", "Update Service", "Wi-Fi", "Sync Services",
  "Battery Optimizer") that are not system packages, and cleaners /
  boosters / free-VPN / flashlight apps with many permissions.
  Findings go to the top of the review table.
5. **Review (explained table)** — Remove / Keep / Ask per package,
   grouped by category (User apps, Google, Manufacturer, Carrier,
   Preinstalled third party, System and services), dangerous or
   suspicious items at the top, with what each app is, why to keep or
   remove it, and the risk if removed. Unknown packages are Ask, never
   guessed. Ratings come from the bundled Universal Debloat List badge
   data and the bundled bloat catalog. Nothing is decided from a preset
   alone. Search by app name or package, filter by category and by
   decision, and sort by risk (flagged first, then Remove, Ask, Keep),
   by size (largest first), or by name. Each row also shows size,
   foreground time, and data use for the last 7 days when usage access
   is granted — foreground time is the battery-use proxy, because
   Android does not let apps read per-app background battery directly.
6. **Approve** — shows the final removal list only. The app proceeds
   only on an explicit yes covering exactly that list.
7. **Apply** — small batches (five at a time) through Shizuku:
   uninstall for the current user only, reversible, no root, no
   bootloader unlock, no flashing. Ads and useless apps first, then
   telemetry, then the rest. After each batch the app checks the
   launcher is still alive and stops at the first failure batch.
   Successes and failures are reported with reasons. For dangerous
   items, the user is guided to revoke device admin / accessibility /
   notification access / VPN first in Settings, then remove.
8. **Re-scan and test** — after a reboot (Shizuku must be re-started
   after every reboot), re-scan and show only the differences: apps
   that came back after sign-in or updates, new items, and confirmation
   that everything named in the interview is still present. Final test
   checklist: outgoing and incoming call, SMS sent and received,
   mobile data and Wi-Fi, camera, gallery, alarm, torch, every
   interview-named app opened and signed in, notifications arrive,
   fingerprint / face unlock, contactless payments if used, Bluetooth,
   Play Store downloads and updates.
- **Removal log** (after re-scan) — persistent in-app removal log
  (date, batch, package, friendly name, reason, risk, restored or
  not) and an Uninstalled list with restore-one and restore-all.
  A factory reset is the last resort and is stated as such.
- **Close down** — the app prompts the user to turn wireless
  debugging off and stop Shizuku.

## Ground rules

- No removal without explicit approval.
- Reversible methods only.
- When in doubt, keep or ask.
- Never guess.
- Never change the user's security settings for convenience.
- Never enter passwords, PINs, or bank data for the user.

## Privacy

- No INTERNET permission. All reference data is bundled in `assets/`.
  Install links open in the browser through an intent.
- Usage access (`PACKAGE_USAGE_STATS`) is optional and granted by the
  user in Settings, only to read per-app size, foreground time, and
  data use on the device. No usage data leaves the device.
- Package lists stay on the device. The removal log and interview
  answers are stored on-device only (DataStore).
- Sharing a package list with Muse means that list is in the
  conversation. Scans are not sent to any other service.

## Bundled data (`app/src/main/assets/`)

- `never_remove.json` — packages that must never be removed, in the
  app's own words, with package names kept exact. Includes a
  Pixel-specific note: keep the Pixel launcher, dialer, and messaging
  app when they are the default; keep Tensor / Qualcomm telephony and
  IMS services, Play Services, WebView, and the providers.
- `bloat_catalog.json` — known bloat with what it is, its type
  (ads / telemetry / duplicate / optional), risk, and notes.
- `udl_badges.json` — Universal Debloat List badges
  (Recommended / Advanced / Expert / Unsafe) per package.
- `preset_conservative.json`, `preset_moderate.json` — presets in this
  app's own format: `{"name": ..., "description": ..., "packages": [...]}`.
  Conservative = only the safest cross-brand items (hidden Meta
  services, vendor ad / telemetry services, lock-screen ad magazines,
  silent-installer / carrier junk, partner-app stubs). Moderate =
  conservative plus optional Google and vendor apps that are safe to
  remove only if unused. Each item is still decided per-item in the
  review table, and both presets are filtered through the never-remove
  list and the Universal Debloat List — never through any per-user
  history. There is no preset built from any earlier kept or removed
  list: everything comes from a fresh full scan and a fresh interview.
  Canta import of a preset should be verified against a Canta export
  before relying on it.
- `security_audit.json` — the audit checklist text, fake system names,
  and stalkerware signs.

## How Shizuku is used

- `data/ShizukuManager.kt` — detects the Shizuku app
  (`moe.shizuku.privileged.api`), checks `Shizuku.pingBinder()`,
  requests permission once through the Shizuku-managed dialog, and
  runs shell package commands with `Shizuku.newProcess`.
- Listing: `pm list packages -u -i --user 0` (all packages, including
  uninstalled, with installer) plus `pm list packages -d --user 0`
  (disabled). Version, install date, and label come from the local
  PackageManager for installed packages.
- Uninstall: `pm uninstall --user 0 <package>` — current user only.
- Restore: `cmd package install-existing --user 0 <package>`.
- After each batch, the launcher is checked by resolving the HOME intent.

## Build

Build in Android Studio or through the GitHub workflow below.

```text
gradle assembleDebug
gradle testDebugUnitTest
```

CI uses the `gradle` command through `gradle/actions/setup-gradle`,
not `./gradlew`, because no wrapper jar is staged in this project.

## FAQ

- **Does this void the warranty?** No root, no bootloader unlock, no
  flashing. Removal is per-user and reversible.
- **Is removal reversible?** Yes. Uninstalling for the current user
  leaves the app on the system partition. Restore one app, or restore
  them all, from the removal log.
- **An app came back after an update or sign-in.** That happens: some
  apps return after a Google sign-in or a system update. Re-scan, and
  decide the returned app again in the review table.
- **What if the phone will not boot?** Restore the last batch first.
  A factory reset is the last resort: it restores everything, and it
  wipes the phone.
- **Why does Shizuku stop working after a reboot?** Shizuku must be
  re-started after every reboot, through wireless debugging pairing.
- **Why is there no other-platform mode?** This version is Android only.

## Project layout

```text
settings.gradle.kts          rootProject.name "CleanBot"
build.gradle.kts             root build file
gradle.properties            JVM args, AndroidX, Kotlin code style
gradle/libs.versions.toml    versions, incl. Shizuku client 13.1.0 (pinned)
app/build.gradle.kts         applicationId, SDK levels, version 0.2.0-build1 / code 2
app/proguard-rules.pro       release ProGuard rules (minify off)
app/src/main/AndroidManifest.xml   single Activity, Shizuku provider, queries, usage-access permission
app/src/main/java/app/muse/cleanbot/
  MainActivity.kt            single Activity, 11-screen phase state machine
  CleanBotApp.kt           Application class
  AppViewModel.kt            phase state, scan, apply, log, usage-access state
  data/Models.kt             phases, packages, log, presets
  data/ShizukuManager.kt     Shizuku detection, permission, shell commands
  data/PackageRepository.kt  scan + explained-table logic + usage enrichment
  data/BundledDataLoader.kt  bundled JSON assets
  data/AppStore.kt           DataStore: interview, backup, log, tests
  data/ReviewFilters.kt      review-table search / filter / sort, byte + minute formatting (Build 1)
  data/UsageStatsCollector.kt  per-app size / foreground time / data use, last 7 days (Build 1)
  ui/                        11 screen files + Common.kt (Interview,
                             Backup, Shizuku, Scan, SecurityAudit, Review,
                             Approve, Apply, Rescan, Log, CloseDown)
app/src/main/assets/         never_remove, bloat_catalog, udl_badges,
                             preset_conservative, preset_moderate,
                             security_audit (6 JSON files, see above)
app/src/main/res/            launcher icons, strings, theme
app/src/test/.../MainActivityTest.kt   Robolectric startup test
app/src/test/.../ReviewFiltersTest.kt  Build 1 filter / sort / formatting / usage-access tests
tools/dex_guard.py           fail if any app method exceeds 255 registers
tools/check_manifest_dex.py  manifest components must resolve in the dex
tools/dexutil.py             shared dex-reading helpers for the two tools
.github/workflows/android.yml   CI: assembleDebug, unit tests, dex tools
LICENSE                      MIT, with attribution to the original project
README.md                    this file
.gitignore
```

60 files in total. Every file listed above exists in this tree; nothing
listed here is aspirational.
