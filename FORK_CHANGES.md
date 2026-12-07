# ErdibanApp: changes from MoneyBuster

ErdibanApp is a fork of [MoneyBuster](https://gitlab.com/eneiluj/moneybuster) by Julien Veyssier,
based on its `master` branch as of commit `fc5baeb` (2026-03-15). It is distributed under the same
GPLv3+ license. This file lists what the fork changes.

## Build and dependencies

| Item | MoneyBuster | ErdibanApp |
| --- | --- | --- |
| Kotlin | 2.2.0 | 2.3.20 |
| androidx.appcompat | 1.6.1 | 1.7.1 |
| androidx.core:core-ktx | 1.13.0 | 1.17.0 |
| androidx.recyclerview | 1.3.2 | 1.4.0 |
| androidx.swiperefreshlayout | 1.1.0 | 1.2.0 |
| androidx.work:work-runtime-ktx | 2.9.0 | 2.11.2 |
| com.google.android.material | 1.11.0 | 1.14.0 |
| com.google.code.gson | 2.10.1 | 2.14.0 |
| commons-codec | 1.16.0 | 1.22.0 |
| com.opencsv | 5.1 | 5.12.0 |
| desugar_jdk_libs | 2.0.4 | 2.1.5 |
| targetSdk | 36 | 34 |

- **cert4android** is vendored as a local Gradle module (`cert4android/`, commit `7814052`, GPLv3),
  because JitPack no longer serves that version. It was adapted to AGP 8 (namespace, AIDL, compileSdk 36).
- **targetSdk 34**: targeting 35+ forces edge-to-edge on Android 15+, and the existing screens draw
  under the status and navigation bars. Raising it again requires adapting every screen to window insets.
- The deprecated `kotlinOptions {}` block was removed; `jvmToolchain(21)` already sets the JVM target.
- AGP 9 and Kotlin 2.4 are not adopted yet; AppCompat 1.8 and core 1.18+ need compileSdk 36.1.

## Identity

- `applicationId` `eus.alana.erdibanapp` (dev flavor: `eus.alana.erdibanapp.dev`), app name "ErdibanApp".
- Version 0.1.0 (`versionCode` 100; scheme: major*10000 + minor*100 + patch).
- Internal sync broadcasts are restricted to the app's own package, so they do not reach MoneyBuster
  when both apps are installed.

## Features

- **Debts card** above the bill list: who owes how much to whom (optimal settlement), with member
  avatars and a "Kitatu" (settle) button that opens the settlement dialog.
- **Bills grouped by month**, with the month total (reimbursements and settlement bills excluded).
  Tap a month header to collapse or expand it; only the most recent month is expanded by default
  (search results are always expanded).
- **Debt reminders** per project (project options > Debt reminders): choose which member you are
  and when to be reminded (on a given day, every week or every month). Around 10:00 that day a
  notification on this phone lists what you owe and what you are owed, with actions to open the
  project and to share the settlement. Stored on the device only; nothing is sent to the server.
- **Delete project on the server** from the project management dialog, with confirmation.
- **Settlement sharing**: the shared text also lists every bill (date, amount, description,
  payer → owers), the total and a web link to the Cospend project.
- **Cospend links**: a link `https://<server>/index.php/apps/cospend/p/<project>` from any server
  opens the project in the app if it has been added there, otherwise it opens in the browser.
  Links can be opened with the app ("Open with", on apps that offer it) or shared to it
  (Share → ErdibanApp), which also works with any text that contains such a link. On Android 12+
  the system only opens web links directly in apps for verified domains, so sharing is the
  reliable way there. To have the links of your own server open directly, add
  `cospendHost=your.server` to `local.properties` (not committed) and rebuild; then enable the
  domain in the app's "Open by default" settings.

## User interface

- Bills shown as rounded cards with payer avatar, payer → owers, a friendly date and the amount.
- "+€" button to add a bill.
- The settle icon (two arrows) is replaced by a check mark across the app.
- Settlement dialog: short "Who?" column header, "Apply settlement" as the main action, "Close" last.
  The settlement modes explanation moved to an info button next to the mode selector.
- Navigation drawer: rounded gradient header, section titles, tinted selection, balances as colored pills.
- Project options in a Material 3 bottom sheet instead of a popup menu.
- Forms: chip-style choice buttons, rounded outlined text fields and spinners, Material 3 error state
  instead of pink backgrounds.
- Optional **Material You** colors (Android 12+), in Settings → Appearance.
- Light theme fixes for the bill cards and the settle button.

## Translations

- Complete **Basque** (`values-eu-rES`) translation and Basque store listing (`fastlane/metadata/android/eu-ES`).

## Building

See the [build section of the technical specification](https://claude.ai/artifact/U7xZXa2SCHhCJikz3nJZDp)
or, in short:

```bash
echo "sdk.dir=$HOME/android-sdk" > local.properties
./gradlew assembleDevDebug        # APK in app/build/outputs/apk/dev/debug/
```

After changing any dependency version, regenerate the dependency verification metadata once:

```bash
./gradlew --write-verification-metadata pgp,sha256 --export-keys assembleDevDebug
```
