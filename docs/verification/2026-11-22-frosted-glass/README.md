# Frosted glass refresh

The updated Android material uses soft crimson marble, translucent surfaces and cool and
rose edge reflections. The floating dock carries a single sliding selection capsule.
Reading cards have quieter rims, and dense text and confirmations sit on a thicker surface.
The material hierarchy takes inspiration from Apple's [materials guidance](https://developer.apple.com/design/human-interface-guidelines/materials).

## Edited files

- [GlassKit.kt](../../../app/src/main/java/com/thesis/garby/ui/glass/GlassKit.kt) defines the
  shared surface tiers, controls, header, dialogs and sampled backdrop.
- [BottomBar.kt](../../../app/src/main/java/com/thesis/garby/ui/BottomBar.kt) draws the floating
  dock, selects the active tab and includes a narrow, large-text Compose preview.
- [GlassVisuals.kt](../../../app/src/main/java/com/thesis/garby/ui/glass/GlassVisuals.kt) applies
  the material to the logo and trip marker.
- [ControlsScreen.kt](../../../app/src/main/java/com/thesis/garby/ControlsScreen.kt) uses the shared
  header, segmented section picker and frosted buttons. The shutdown accent and confirm action are red.
- [MapScreen.kt](../../../app/src/main/java/com/thesis/garby/MapScreen.kt) and
  [LogsScreen.kt](../../../app/src/main/java/com/thesis/garby/LogsScreen.kt) style the range
  and filter chips. Logs uses a thick reading pane with a white rim.
- [Type.kt](../../../app/src/main/java/com/thesis/garby/ui/theme/Type.kt) uses the Android sans
  serif for UI text and the bundled display face for the wordmark.
- [README](../../../README.md), [architecture](../../../SYSTEM_ARCHITECTURE.md) and
  [patch notes](../../../PATCH_NOTES.md) describe the material and its rendering profile.

## Verification

| Command | Result |
| --- | --- |
| `python3 -B tools/static_quality_check.py` | [Passed](static.log) with exit code 0. |
| `python3 -B docs/verification/2026-11-22-frosted-glass/check-palette.py` | [Passed](contrast.log) with exit code 0. Contrast was calculated from the source colours using the lightest gradient stops and a white underlay. |
| `GRADLE_USER_HOME=/tmp/garby-glass.f7V4vX/gradle bash ./gradlew --no-daemon --offline :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` | [Blocked](gradle.log) with exit code 1 when the wrapper tried to download Gradle 9.9.1. Android tests, lint, APK build and device rendering remain unverified. |

The scope check compared the stop-state function and confirmation actions with their pre-edit
source. Both matched. [Source hashes](sha256.txt) identify this app revision.
Deployment applies to the Android app. The MCU upload requirement for this visual change is
**None**. The earlier trip-tracker deployment is separate.
