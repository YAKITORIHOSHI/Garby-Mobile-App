# GARBY — Android operator app

The phone app for GARBY, the autonomous waste-collection robot. It shows what
the robot is doing and lets an operator request manual disposal or send it back to base from the collection point. It
talks only to Firebase; it never drives the robot directly, and GARBY's own sensors and the
Pi monitor's emergency stop always decide whether it moves.

## What it does

- **Start page.** Every start looks for a newer version of the app first. If the
  [Most Latest](https://github.com/YAKITORIHOSHI/Garby-Mobile-App/releases/tag/most-latest) release
  has one, the app downloads it, checks that it is the published file, and opens Android's installer.
  Android asks once for the permission to install and each time for a confirmation. The downloaded
  installer is deleted after the update. **Not now** goes on without it; without an answer in five
  seconds the page goes on by itself.
  Then **Start Garby** signs in (anonymously with Firebase; there is no password or service key in the
  app) and Home opens by itself. A sign-in ends every day at 5 in the morning, so each day begins here.
- **Without internet** the app says so on Home and keeps what it last knew. After eight seconds on
  screen without it, the start page opens. When the internet is back, also after the phone was locked or
  asleep, the app goes on by itself as long as the day's sign-in is valid.
- **Home** has what the daily work needs:
  - **Where GARBY is:** the hallway from above with GARBY on it, the way still ahead in blue, the part of
    the trip it is in, metres to go and about how long, as in a car's navigation. The position comes from
    the robot's wheel steps.
  - **What to do next:** the one step that fits. **Go to the Collection area** at the Base, **Return to
    Base** at the Collection area, and after the red STOP **Continue the trip**, **Go back to the
    start** or **End the trip here**. Every trip asks first. A button that cannot be used says why.
  - **Bin** and **Air near the bin:** a picture of the bin, a scale and a dial for each gas sensor, live,
    each with a word for its state, the limit GARBY uses and what is left until it. Full with 40 cm or less
    above the trash, or at 4 kg or more; gas alarm at 700 on one sensor, or with all three raised together (MQ4 400, MQ137 400,
    MQ135 500).
  - **Power** to turn GARBY off or restart it before its power switch is used.
- **Status** answers "Is GARBY OK?": one sentence with what to do, then each part in plain words with
  Works / Check / Not working, the last trips, and at the Collection area what a trip back still needs.
- **Map:** what the LiDAR sees around GARBY, front at the top, and the low things its front sensor sees,
  with a key to the colours. It is live only while the tab is open. After 10 s without a new scan it
  sleeps, and it wakes by itself.
- **Help:** how to use GARBY, one card per step, and how to reach support.
- **Developer** (password): *Live* (the robot's own report, firmware, sensor switches, raw readings, the
  ToF sweep), *Tests* (place, route tests, sensor checks, bench tests, remote nudge, RunStart), *Logs*
  (the Pi's newest 200 lines with filter, copy and clear) and *Power* (Continue, Reverse, Release, Pi
  reboot and shutdown, restart of the Pi and both controllers). While it is unlocked the Map also shows
  the robot's own words for each scan.
- The red **STOP** stands above the tabs on every page. It works only while this phone, the Pi and the
  controllers are online, and shows STOPPED only after GARBY confirmed it. It needs the internet, so
  keep a way to stop the robot at the robot. At the Base a full bin or a gas alarm releases a STOP that was
  on before it (the robot's own rule since 2026-12-03): turn GARBY off before you work on it.
- **Notifications** tell when GARBY arrives, waits, needs help or has a full bin, for as long as Android
  keeps the app running in the background. A closed app gets none.

GARBY's own checks decide every movement. The app only asks. A place or an arrival on the phone comes
from completed routes and wheel steps, not from a measured position. Metres to go need robot software
`SIDETILT-20261224`; with older software the app uses the known route lengths. See the
[GARBY robot repository](https://github.com/YAKITORIHOSHI/Garby).

The app opens fullscreen, with Android's status and navigation bars hidden. Swipe inward
from a screen edge to reveal the system controls temporarily.

## Requirements

- Android 8.0 (API 26) or newer. The glass samples the marble behind each surface and bends the
  reflections around its rounded edge. Cards, headers, controls and dialogs use the same material.
  The reduced-effects profile limits motion. Memory and CPU capacity determine
  image size limits and background concurrency.
- Android Studio 2026.1 or newer with JDK 21, and Android SDK platform 37.2 (Android Studio or
  the build downloads it).
- `app/google-services.json` for the `garby-thesis` Firebase project (checked in; a client
  configuration, not a secret). Anonymous sign-in must be enabled in that project.

## Build and run

Open this folder in Android Studio and run the `app` configuration, or from a terminal:

```bash
./gradlew :app:assembleDebug           # debug APK
./gradlew :app:testDebugUnitTest       # unit tests
./gradlew :app:lintDebug               # lint
./gradlew :app:assembleRelease         # minified release APK (this computer's debug key without the release key)
./gradlew :app:assembleBenchmark       # minified, signed local performance-test APK
```

For everyday smoothness checks in Android Studio, open **Build Variants**, select
**benchmark** for `app`, then use **Run**. The default **debug** variant includes development
instrumentation and does not represent release performance. Benchmark keeps the same app ID
and uses the supplied release key, or the local debug key when no release key is configured.
Keep the existing signing key when updating an installed app. For Windows steps and a short
phone frame-time capture, see [measuring app smoothness](docs/2026-11-17-performance-capture.md).

By default, APKs are in `app/build/outputs/apk/`. For a checkout on a network share, set
`garby.buildRoot=auto` in `local.properties`. This puts APKs under
`garby-gradle-build/<checkout-id>/app/outputs/apk/` inside `%LOCALAPPDATA%` on Windows or
your Gradle user home (`~/.gradle` by default) on Linux. You can also set `garby.buildRoot`
to an absolute local folder, with APKs under its `app/outputs/apk/`.

Gradle's configuration cache is off by default because SMB mounts can reject operations
on its generated `.gradle/configuration-cache` files. Task outputs still use the build cache.
Exclude `.gradle/`, `.kotlin/` and `build/` from file copies of this checkout. Open a local
checkout in Android Studio, or put Gradle's project cache on a local disk for a terminal build
from the share.

```bash
bash ./gradlew --no-configuration-cache \
  --project-cache-dir "$HOME/.cache/garby-mobile-app/project" :app:assembleDebug
```

**Releases.** Every push to `main` runs `.github/workflows/android.yml`: static checks, unit
tests, lint and the release APK, signed with the app's persistent release key from the
repository secrets (alias `garby-release`, certificate SHA-256 `75:3c:33:52:…:e5:d7`). The build fails
when the key is missing or different, so every published APK updates the installed app in
place. Raise `versionCode` in `app/build.gradle.kts` for each release, and name it in the release
notes as "version code **12**": installed apps read that number and the file's SHA-256 digest from the
release to decide whether to update. Before publishing, open the signed APK once on a phone or emulator with
the Play Store and install it there by hand (not with `adb install`, which can skip the scan). Google Play
Protect scans a file it has never seen for about 15 seconds; an Android 12 phone gives up after 17 and can
then show "Installing…" for an hour. Once Google knows the file, every phone installs it in seconds.
The `benchmark` APK uses the local development signing key, runs without debug instrumentation,
and is intended for phone performance checks. Installing it replaces the same app and preserves
its data when the existing signing key matches; it is not a production-signed release.

For normal use and performance measurements, install the optimized **Most Latest** APK or
select the `benchmark` build variant in Android Studio. The `debug` variant includes Compose
instrumentation and can scroll substantially more slowly; pressing Run with that variant
replaces the optimized installation with a debug build.

`python -B tools/static_quality_check.py` checks the app's security, safety and repository
boundaries without an Android SDK. This repository builds and verifies the Android app
independently. Robot source and robot verification belong to
[YAKITORIHOSHI/Garby](https://github.com/YAKITORIHOSHI/Garby).

To verify a manual-disposal build from this folder in PowerShell:

```powershell
python -B tools/static_quality_check.py
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug :app:assembleBenchmark --console=plain
```

Use the optimized `benchmark` variant for a low-end phone check.
Manual disposal also needs the matching Pi/MCU update and permission for `commands/dispose`
in the actual Firebase rules. See [FIREBASE_CONFIGURATION.md](FIREBASE_CONFIGURATION.md)
and the separate robot repository's
[deployment notes](https://github.com/YAKITORIHOSHI/Garby/blob/main/docs/manual-disposal-2026-11-13.md).

The single **Most Latest** release provides only the current installable
[GarbyMobileApp.apk](https://github.com/YAKITORIHOSHI/Garby-Mobile-App/releases/download/most-latest/GarbyMobileApp.apk).
For source builds, clone this repository separately and open it in Android Studio from a
local disk. The robot package is distributed only from the separate
[Garby release](https://github.com/YAKITORIHOSHI/Garby/releases/tag/latest).

## Project layout

| Path | Contents |
| --- | --- |
| `app/src/main/java/com/thesis/garby/` | Screens (`StartScreen`, `MainDashboard`, `StatusScreen`, `MapScreen`, `DeveloperScreen`), `MainActivity`, view models |
| `.../realtime/` | Firebase gateway and the pure, unit-tested rules: return gate and progress, executor thresholds, Pi health, freshness |
| `.../ui/glass/`, `.../ui/theme/` | Glass design system (frosted panels, bars, gauges, route track) and the dark crimson theme |
| `.../firestore/`, `.../network/`, `.../notifications/` | Anonymous sign-in and the day's end, validated-internet monitor, notifications |
| `.../update/` | The check for a new version, its download and Android's installer |
| `app/src/test/` | Unit tests |
| `design/` | Source artwork (the full-size logo); not packaged |
| `tools/static_quality_check.py` | Source-only release checks |
| `docs/` | Performance investigation and verification summaries |

## Documents

- [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md): how the app works, what it reads and writes,
  the return workflow, freshness rules and build settings.
- [FIREBASE_CONFIGURATION.md](FIREBASE_CONFIGURATION.md): Firebase project, data paths and the
  security boundaries the database rules must enforce.
- [PATCH_NOTES.md](PATCH_NOTES.md): what changed in each version.
- [docs/2026-11-15-phone-control.md](docs/2026-11-15-phone-control.md): phone control, the map,
  the bottom bar, the build workflow and the signing key.
- Robot firmware, Pi deployment and physical acceptance are maintained in the coordinated GARBY
  workspace, separately from this Android repository.
