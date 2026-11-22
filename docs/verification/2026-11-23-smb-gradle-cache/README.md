# Gradle configuration cache on SMB

The reported GVFS SMB path ends in a generated Gradle configuration-cache entry. The project
now disables the configuration cache by default. Task-output caching remains enabled, and
local builds can opt in with `--configuration-cache`. The existing cache entry was left in place.
[Gradle configuration cache documentation](https://docs.gradle.org/current/userguide/configuration_cache.html)

## Edited files

- [gradle.properties](../../../gradle.properties) sets the cache defaults for shared checkouts.
- [README](../../../README.md) describes the local project cache option and folders to exclude
  when copying the checkout.
- [SYSTEM_ARCHITECTURE.md](../../../SYSTEM_ARCHITECTURE.md) records the difference between
  project cache and build output locations.

## Checks

| Check | Result |
| --- | --- |
| `python3 -B tools/static_quality_check.py` | [Passed](static.log). |
| Java `Properties.load` on `gradle.properties` | [Passed](properties.log). Configuration cache resolves to false and task-output caching to true. |
| `GRADLE_USER_HOME=/tmp/garby-gradle-cache.BPhIwo/gradle-home bash ./gradlew --no-daemon --offline --project-cache-dir /tmp/garby-gradle-cache.BPhIwo/project-cache :app:assembleDebug` | [Blocked](gradle.log) with exit code 1 at the Gradle 9.9.1 distribution download. |

The local cache entry's size, mode and modification time matched before and after. The GVFS
mount was unavailable for a build check in this session. [Source hashes](sha256.txt)

This is an Android build configuration change. MCU upload requirement is **None**. Earlier
trip-tracker deployment is separate.
