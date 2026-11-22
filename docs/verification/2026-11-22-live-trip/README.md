# Home trip tracker and confirmations

Home shows GARBY's estimated position between the Base and Collection area. The marker and
trail follow successive wheel-travel reports while GARBY drives. It shows the latest position
during a stop or a reporting gap and reaches the endpoint on the usual arrival evidence.
Return to Base is on Home. Activity shows the last arrival, return history and readiness.
The Home prompts share the same layout and the shutdown confirmation uses red.

## Android files

- [MainDashboard.kt](../../../app/src/main/java/com/thesis/garby/MainDashboard.kt) renders the
  tracker and uses the shared Home confirmation layout for each action.
- [HomePresentation.kt](../../../app/src/main/java/com/thesis/garby/ui/HomePresentation.kt) maps
  route status, position freshness, pauses and arrivals to the card.
- [GlassVisuals.kt](../../../app/src/main/java/com/thesis/garby/ui/glass/GlassVisuals.kt) draws the
  marker and travelled path. [GlassKit.kt](../../../app/src/main/java/com/thesis/garby/ui/glass/GlassKit.kt)
  caps prompt width and supports the shutdown accent.
- [ControlsScreen.kt](../../../app/src/main/java/com/thesis/garby/ControlsScreen.kt) applies the
  red shutdown style. [ReturnScreen.kt](../../../app/src/main/java/com/thesis/garby/ReturnScreen.kt)
  removes the return request action from Activity.
- [TripProgress.kt](../../../app/src/main/java/com/thesis/garby/realtime/TripProgress.kt),
  [OperatorDb.kt](../../../app/src/main/java/com/thesis/garby/realtime/OperatorDb.kt) and
  [OperatorModels.kt](../../../app/src/main/java/com/thesis/garby/realtime/OperatorModels.kt)
  decode the optional position report. [OperatorViewModel.kt](../../../app/src/main/java/com/thesis/garby/OperatorViewModel.kt)
  no longer projects duplicate Home activity state.
- [GarbyGuide.kt](../../../app/src/main/java/com/thesis/garby/ui/GarbyGuide.kt),
  [README](../../../README.md) and [architecture](../../../SYSTEM_ARCHITECTURE.md) describe
  the tracker and return request.
- [Home presentation cases](../../../app/src/test/java/com/thesis/garby/ui/HomePresentationTest.kt)
  cover both directions, stale reports, parking and arrival. The
  [static checker](../../../tools/static_quality_check.py) checks the revised confirmation path.

## Checks

- `python3 -B tools/static_quality_check.py` passed. [Log](android-static.log)
- `GRADLE_USER_HOME=/tmp/garby-live-trip.UHhXkY/gradle bash ./gradlew --no-daemon --offline :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`
  stopped while trying to fetch Gradle 9.9.1. Network access to that download was blocked.
  The build, lint, Android unit tests and phone layout remain unverified. [Log](android-gradle.log)
- [Source hashes](sha256.txt) identify this set of changes within the Android checkout.

The [robot software](https://github.com/YAKITORIHOSHI/Garby) supplies the live progress reports
in build `TRIP-20261122`.
