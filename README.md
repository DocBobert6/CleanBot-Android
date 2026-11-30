# CleanBot — Muse version (Android only)

> **Archived — 2026-11-30.** This project is complete and no longer maintained. The author is done with it. The code, the releases and this document stay public for anyone to use, fork or carry forward. Issues and pull requests will not be answered. If you pick it up, the "Ideas to take it forward" section below is where the author would have gone next.

Final version: **0.2.1** (versionCode 5), released 2026-11-30.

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
- Target phone: Pixel 10a, Android 17 QPR3
- minSdk 31, targetSdk 37, compileSdk 37
- Distribution: **GitHub releases only**, numbered releases

## What's done

Final version: **0.2.1** (versionCode 5), released 2026-11-30. Every release was published only after CI was green and the APK was verified from a download of the CI artifact (package, version, signature, SHA-256, permissions).

- **v0.1.0** — the app itself: 8-phase workflow (interview → blocking backup gate → bridge ready → deep scan → explained Remove/Keep/Ask review table → approve exact list → apply in small reversible batches → re-scan + test checklist), security audit, removal log with restore, close-down. Bundled data: never_remove (84), bloat catalog (88), UDL badges (45), conservative preset (23), moderate preset (70), security audit (13 checks). Shizuku client library pinned at 13.1.0 (see below). No INTERNET permission, by design.
- **v0.2.0 Build 1** — review-table search/filter/sort by risk and size; per-app size, foreground time and data use for the last 7 days (usage access; foreground time is the battery proxy — Android exposes no per-app background battery).
- **v0.2.0 Build 2** — export/import of the removal log and presets; Canta-format preset export (verified against Canta's own `PresetJson.kt`); deep-links to App Manager details and Hail freeze; Shizuku-or-Shevery bridge choice.
- **v0.2.0 Build 3** — scheduled re-scan reminder (weekly/fortnightly/monthly; returned apps listed by name; in-app banner if notifications denied); bridge-stopped notice after reboot; backup re-confirmation before each batch; undo prompt after each batch.
- **v0.2.1** — the bridge fix: the Shizuku provider authority corrected to `app.muse.cleanbot.shizuku` (v0.2.0 shipped `.shizuku.provider`, so the server never delivered the binder and the bridge never showed as running on a real phone); honest Bridge guidance text; regression test + CI check on the authority.

What was proven on a real phone: the v0.2.1 APK installs and runs (the bridge fix is in the built APK's manifest, verified). What was NOT proven on a real phone at archive time: the Bridge screen showing Shevery (or Shizuku) as running — the binder-delivery proof is still owed by whoever picks this up. See "What isn't done".

## What isn't done

- **On-device bridge proof.** The v0.2.1 authority fix is verified in the built APK, but no one has yet confirmed the Bridge screen showing a running bridge on a real phone with this build. That is the first thing to check.
- **The phone clean itself.** The app was built to clean the author's Pixel 10a, but the full clean (interview → backup → scan → removal) was never run through the app. The October 2026 manual de-Google of that phone used Shizuku + Canta directly, not CleanBot.
- **Release APKs are not attached to releases.** The GitHub connector used for publishing returns 401 on uploads.github.com, so releases carry no APK file. The APK is in the CI `cleanbot-debug` artifact of the linked run (needs GitHub sign-in; artifacts expire).
- **Each build needs uninstall first.** Every CI run generates its own debug keystore, so each release has a different debug certificate and will not install over the previous one.
- **Canta preset import on-device untested.** The export format was verified against Canta's source; importing a CleanBot-exported preset in real Canta on a phone was never tested.
- **Shevery native API not integrated.** CleanBot talks to Shevery through the Shizuku API only. Shevery 14.6+ deprecates that API in favour of its native Shevery API; Compatibility Stubs are the fallback.
- **Bundled lists are static.** The bloat catalog and UDL badges are snapshots bundled in `assets/`; there is no update mechanism (and no INTERNET permission to fetch one).
- **iPhone mode deliberately dropped.** The original project reviewed iPhone privacy too; this fork is Android only, by decision.
- **No stable signing key.** All releases are CI debug builds. There is no release keystore, no Play Store listing.

## Ideas to take it forward

These are the author's own notes for whoever picks this up. None of them is started.

- **AI research engine (Groq, free).** Replace the static bundled lists as the research engine: after the scan, send the package list (names, labels, sizes) plus device model and Android version to a free LLM API and get back a per-app verdict with reasons, then build the same explained table and let the user confirm the exact list at the end. Groq's free tier (no card) covers `openai/gpt-oss-120b` at 30 requests/min, 1,000/day, 8,000 tokens/min, 200,000 tokens/day — a full scan runs to roughly tens of thousands of tokens, so a scan or two a day fits, falling back to the bundled lists if the cap is hit. Groq does not retain inference data by default. Design it with hard guards: the never-remove list stays a veto the AI can never override, anything the AI is unsure about goes to Ask, never Remove, and the bundled UAD data is fed to it as grounding. Bring-your-own-key: the user pastes their own free Groq key into settings (never bundle a key in the APK — it would be scraped). The real cost: the app would need the INTERNET permission, reversing this project's deliberate no-network design, and the package list would leave the phone. Alternatives with the same shape: Google Gemini free tier (widest free model list, but free-tier prompts may be used to improve Google's products) or OpenRouter `:free` models (20/min, 50/day — too thin for a full scan unless you pay $10 once for 1,000/day). An on-device model (Ollama-style) would keep everything offline, but quality and size make it a poor fit for this job.
- **Shevery native API.** Integrate Shevery's own `shevery-api` module so the bridge works natively as the Shizuku API path ages out.
- **Stable release signing.** Add a release keystore (kept out of the repo) so updates install over previous builds instead of forcing uninstall each time.
- **Attach APKs to releases.** Needs an upload path that works — the current publisher gets 401 on uploads.github.com. A maintainer with a working token, or the `gh` CLI in CI, would fix this.
- **Full UAD bundle.** Bundle the complete Universal Android Debloater list instead of the 45-badge subset, with a version stamp.
- **Backup deep-link.** Link Swift Backup / Google backup from the backup gate instead of only checking boxes.
- **Per-app battery.** UsageStats already gives foreground time; surface more of what UsageStats offers (standby buckets, last-used) in the review table.
- **Scheduled scans.** Build 3 added the reminder; the scan itself could run on a schedule and report only the diff.

## Requirements

- Android 11 or later for the on-device flow (wireless debugging).
  The app targets Android 17 on the Pixel 10a.
- **A privilege bridge: Shizuku OR Shevery.** Pick one. Shizuku, the
  thedjchi fork, version 13.7.0, is the build for Android 17. The
  original Shizuku 13.6.0 is not an option for this phone — it
  predates Android 17 and does not support it. Or use Shevery
  (HmnDev-Tech/shevery), a fork of Shizuku with Android 16/17 support
  that installs side-by-side with Shizuku. Both speak the same Shizuku
  API, so CleanBot works with whichever one is running; the choice is
  made on the Bridge screen and remembered. Install either from its
  GitHub releases page.
- Optional companion apps, each a separate install:
  - **Canta 4.1.0** — on-device remover with an Uninstalled tab to restore.
  - **Hail** — freeze / disable apps instead of uninstalling them.
  - **App Manager** — deeper package inspection (installer, version, date).

### The bridge and Canta cannot be bundled inside this APK

This matters, so it is stated plainly: the bridge (Shizuku or Shevery)
and Canta are separate apps with separate signatures, and the bridge
must run as its own server process. This app only carries the Shizuku client library
(`dev.rikka.shizuku:api`, version 13.1.0, pinned in
`gradle/libs.versions.toml`). That pin is deliberate, not the latest
published artifact: 13.1.0 is the newest version whose
`Shizuku.newProcess` is public — 13.1.1 through 13.1.5 made it
private, which breaks running shell commands (verified against the
published AARs; CI proved it). Do not upgrade past 13.1.0 without
rewriting `runShell` in `ShizukuManager.kt`. Do not confuse
the server version (13.7.0) with the client library version (13.1.0),
and do not assume the server embeds that exact client version — that
has not been verified either. None of the bridge, Canta, Hail, or App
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
3. **Bridge ready** — pick Shizuku or Shevery, then the app detects
   whether the chosen bridge is installed and running, guides pairing
   through wireless debugging (Developer options > wireless debugging >
   pairing code > start), and offers install links for Canta, Hail,
   and App Manager. Shevery support is new in Build 2: CleanBot talks
   to Shevery through the same Shizuku API. Shevery 14.6 and later
   deprecate the Shizuku API in favour of the native Shevery API — if
   the bridge never shows as running with Shevery, enable
   Compatibility Stubs in Shevery's Settings and check again. The
   Shevery path has not yet been tested on a real phone with CleanBot
   itself; the v0.2.0 claim that no stub was needed was disproved on
   the device (the fault was the provider authority, fixed in v0.2.1).
4. **Deep scan** — binds to the bridge service, requests permission,
   and lists ALL packages through bridge shell package commands:
   system, user, disabled, and previously uninstalled. The installer
   comes from the bridge; version, install date, and label come from the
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
   Each row also has deep-links: open the app in App Manager for
   details, freeze it with Hail, or open it in Hail. Hail's direct
   freeze only works for an app already added in Hail — for a new app,
   open it in Hail and tap Freeze there. The approved list can be
   exported as a preset (CleanBot's own format, or Canta's — see
   below), and a preset can be imported back to pre-select the same
   packages.
6. **Approve** — shows the final removal list only. The app proceeds
   only on an explicit yes covering exactly that list.
7. **Apply** — small batches (five at a time) through the bridge:
   uninstall for the current user only, reversible, no root, no
   bootloader unlock, no flashing. Ads and useless apps first, then
   telemetry, then the rest. After each batch the app checks the
   launcher is still alive and stops at the first failure batch.
   Successes and failures are reported with reasons. For dangerous
   items, the user is guided to revoke device admin / accessibility /
   notification access / VPN first in Settings, then remove.
8. **Re-scan and test** — after a reboot (the bridge must be re-started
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
  The log can be exported as JSON and imported back (duplicates are
  skipped). A factory reset is the last resort and is stated as such.
- **Close down** — the app prompts the user to turn wireless
  debugging off and stop the bridge.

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
  The Canta-format export (`Export as Canta preset` on the review
  screen) writes Canta's own JSON shape — `{"name", "description",
  "createdDate", "version": "1.0", "apps": ["pkg", ...]}` — verified
  against Canta's own source (`PresetJson.kt` in samolego/Canta).
  Canta's importer also accepts the older shape where each app is a
  `{"packageName": ...}` object, and CleanBot's importer accepts both.
  On-device import of a CleanBot-exported preset in real Canta is
  still to be tested on the phone.
- `security_audit.json` — the audit checklist text, fake system names,
  and stalkerware signs.

## How the bridge is used

- `data/ShizukuManager.kt` — detects the chosen bridge app
  (Shizuku `moe.shizuku.privileged.api` or Shevery
  `com.hamondev.shevery`), checks `Shizuku.pingBinder()`,
  requests permission once through the bridge-managed dialog, and
  runs shell package commands with `Shizuku.newProcess`.
- `data/Bridge.kt` — the bridge choice (Shizuku or Shevery) and why
  the client code does not care which one is running.
- Listing: `pm list packages -u -i --user 0` (all packages, including
  uninstalled, with installer) plus `pm list packages -d --user 0`
  (disabled). Version, install date, and label come from the local
  PackageManager for installed packages.
- Uninstall: `pm uninstall --user 0 <package>` — current user only.
- Restore: `cmd package install-existing --user 0 <package>`.
- After each batch, the launcher is checked by resolving the HOME intent.
- Deep-links (`data/DeepLinks.kt`, checked against the companion
  apps' own sources): App Manager details via `ACTION_SHOW_APP_INFO`
  with a `package:` URI (fallback: the `app-manager://details/`
  scheme); Hail freeze via `com.aistra.hail.action.FREEZE` with the
  package in the `"package"` extra, and Hail's per-app sheet via
  `ACTION_SHOW_APP_INFO`. Hail's package is `com.aistra.hail` — an
  earlier build used `me.hail`, which matches nothing installed, so
  the Hail rows always reported "Not installed". Fixed in Build 2.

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
- **Why does the bridge stop working after a reboot?** The bridge
  must be re-started after every reboot, through wireless debugging
  pairing — whichever bridge you use, Shizuku or Shevery.
- **Why is there no other-platform mode?** This version is Android only.

## Project layout

```text
settings.gradle.kts          rootProject.name "CleanBot"
build.gradle.kts             root build file
gradle.properties            JVM args, AndroidX, Kotlin code style
gradle/libs.versions.toml    versions, incl. Shizuku client 13.1.0 (pinned)
app/build.gradle.kts         applicationId, SDK levels, version 0.2.1 / code 5
app/proguard-rules.pro       release ProGuard rules (minify off)
app/src/main/AndroidManifest.xml   single Activity, Shizuku provider, queries, usage-access permission
app/src/main/java/app/muse/cleanbot/
  MainActivity.kt            single Activity, 11-screen phase state machine
  CleanBotApp.kt           Application class
  AppViewModel.kt            phase state, scan, apply, log, usage-access state,
                             bridge choice, export / import, deep-links (Build 2)
  data/Models.kt             phases, packages, log, presets
  data/ShizukuManager.kt     bridge detection, permission, shell commands, deep-links (Build 2)
  data/Bridge.kt             Shizuku-or-Shevery bridge choice (Build 2)
  data/ExportImport.kt       removal-log + preset export / import, Canta format (Build 2)
  data/DeepLinks.kt          App Manager + Hail intent builders (Build 2)
  data/PackageRepository.kt  scan + explained-table logic + usage enrichment
  data/BundledDataLoader.kt  bundled JSON assets
  data/AppStore.kt           DataStore: interview, backup, log, tests, bridge (Build 2)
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
app/src/test/.../BridgeTest.kt         Build 2 bridge-choice tests
app/src/test/.../ExportImportTest.kt   Build 2 export / import + Canta-format tests
app/src/test/.../DeepLinksTest.kt      Build 2 deep-link intent tests
tools/dex_guard.py           fail if any app method exceeds 255 registers
tools/check_manifest_dex.py  manifest components must resolve in the dex
tools/dexutil.py             shared dex-reading helpers for the two tools
.github/workflows/android.yml   CI: assembleDebug, unit tests, dex tools
LICENSE                      MIT, with attribution to the original project
README.md                    this file
.gitignore
```

66 files in total. Every file listed above exists in this tree; nothing
listed here is aspirational.
