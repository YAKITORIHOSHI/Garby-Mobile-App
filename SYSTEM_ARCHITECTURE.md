# GARBY Android integration — 2026-11-13

In the coordinated workspace, the robot-wide architecture is authoritative for Pi/MCU behavior.
This Android repository describes its Firebase integration here and in
[FIREBASE_CONFIGURATION.md](FIREBASE_CONFIGURATION.md). Live Firebase and hardware remain
external acceptance items.

## Map, controls and arrivals — 2026-11-17

The activity-scoped AuthViewModel observes the existing process-wide validated-network
StateFlow throughout the app lifecycle. `watchSessionInternet` confirms an offline transition
for three seconds; online recovery cancels that pending action. Confirmed offline state ends
the local session, clears the registered operator/return ViewModel state, cancels a pending
sign-in and routes to Connect. The owner selected retention of the phone's approved Firebase
identity: outage handling closes the local app session without FirebaseAuth.signOut.
An explicit Sign out still uses the existing Firebase sign-out behavior. Cleanup callbacks are
registered by authenticated composition and removed on disposal. Rotation alone does not end
the session. A late auth completion is refused until a new deliberate Connect, and Connect
is disabled while Android reports no validated internet. Reconnection never auto-signs in.
This is network callback processing plus a cancellable one-shot delay, not periodic probing.
Callbacks use the delivered NetworkCapabilities rather than synchronously querying Android
inside a callback. A current-network check ignores late loss/capability events from the previous
default network during a handoff. INTERNET and VALIDATED are required; Wi-Fi alone is insufficient.

The Home trip tracker uses `RobotActivity.kt` to project the fresh
operator mirror into execution labels; it does not participate in any command gate. Pi/cloud/
phone/MCU availability is checked before displaying live activity. Confirmed emergency stop and
route fault take priority; on active routes a reported hold is Blocked, and a turn leg from
`station_mode.RouteLeg.describe()` is Turning. The explicit parking alignment message is also
Turning. Otherwise active routes show Running; IDLE and completed outbound show Idle and Parked.
Neither IDLE nor Running proves physical wheel movement or location. Unknown reports are explicit.

Home reads the optional `operator.trip` report from the existing operator listener and clock.
`HomePresentation.kt` places the latest estimate on the schematic between fixed Base and
Collection area endpoints. During a hold or after 6 seconds without a position report, the
marker is stationary and labelled with its status. When there is no position, it shows the
reported leg if available. Endpoint completion still uses confirmed arrival. Android eases
between successive reports while GARBY is running. Reduced-effects devices use the reported
position immediately. The tracker does not need the Map lease.

The Map loading area is centered in a full-width host, its text uses centered alignment, and
the Range controls use a centered wrapping FlowRow with radio selection semantics. The small
radar progress sweep is an explicit exception to still loading on reduced-effects devices,
requested by the owner. It runs only while waiting on a RESUMED Map lifecycle, with phase read
in the drawing callback and cached geometry/brushes. Live data and ten-second sleep remove it.
Range limits, map size, lease lifecycle and scroll-under-bar behavior are unchanged.

`MainDashboard` owns the Return to Base action and confirmation. `ReturnScreen` shows the
read-only return history, readiness, and system reports on Activity.

`MapScreen` limits the drawing to 320 dp without changing the 2/4/8 m ranges or the 360
returns. `drawWithCache` retains geometry only for the current frame/range/display size.
`observeMapSession` waits ten seconds for a different, valid, fresh frame; duplicates,
malformed and stale data cannot extend that wait. It then cancels the full scan collector,
clears the displayed `MapFrame`, removes the drawing/loader, and listens only to `map/frame/at`.
A new fresh timestamp reattaches the full listener. The 20 s publication lease remains active
while Map is visible so a recovering Pi can send the next scan. Screen/lifecycle cancellation
releases both listeners and the decoded frame. A listener error leaves a static retry message.

The phone stop needs a Firebase connection, phone internet and a Pi operator mirror no older
than 30 s with `connected` and `supported` true. The Pi derives `supported` from a fresh executor
operator report (7.5 s locally). The displayed button and the send gate use these conditions;
unknown/stale state disables it. Once online, stop can preempt a pending action. The Pi/MCU stop
latch and their acceptance of stop commands retain their existing behavior.

`DeviceStatus` decodes `location` (POINT_A/POINT_B/IN_TRANSIT/UNKNOWN), `locationUpdatedAt`, and
`lastArrival {point, confirmedAt}`. A completed outbound confirms point B/disposal area. The
executor's separate RETURN COMPLETE report confirms point A/station and is replayed with IDLE
after reconnect. Generic IDLE does not prove arrival. The last arrival is historical while
current location can become in transit or unknown. This is route-completion telemetry from
open-loop travel, not an independently measured physical position.

## Controls presentation — 2026-11-17

`ControlsScreen.kt` keeps the original GARBY red/rose palette for Controls and Developer,
opaque foreground text, explicit status labels, outlined insets and bright selected sections.
The UI is split into a state-bound `ControlsScreen` and previewable `ControlsContent`. The latter
receives the existing three-argument `OperatorViewModel.send` callback and notice dismissal.
Its `ControlButton` uses the same enabled/loading state and command gate as before.

Controls shares the sampled marble backdrop, refractive header and cached glass brushes with the
other tabs. Its fields, menus, sensor switches and disabled actions use the shared glass surface.
Button feedback runs on interaction. The conservative performance profile skips scale animation.
Sensor and speed selectors wrap and expose checkbox and radio semantics. Action labels can wrap.
Existing action IDs, confirmations, request payloads and motion behavior are unchanged.

Android Studio previews cover Controls, Developer and 1.5× text. A separately rendered vector
layout reference is labelled as a design reference; it is not Android runtime evidence.

## Controls gating — 2026-11-18

Every enabled/disabled decision is `operatorBlockReason` in `realtime/OperatorModels.kt`, and
each mirrors the Pi function the request reaches. Controls-section actions use the mirror's
`can*` flags. Developer tests and nudges use the Pi's `developerEnabled`, showing its
`developerBlocked` reason; RunStart uses `developerRun` the way the Pi's RunStart tab does
(Continue at start/part-way, Reverse at part-way/end, either also while the stop is latched and
`canRelease`; Discard whenever a saved list is not moving; Start run unless a list moves or
stands part-way). The editor's rows are checked by `checkRunDraft` with the Pi window's rules
and words, kept across rotation as `encodeRunDraft` text, and sent by
`OperatorViewModel.startRun` as `program`/`speed`/`accel` on `DEV_RUN_START` only. Buttons side
by side share one height (`ActionButtons`, `IntrinsicSize.Min`). `DevCancel`/`DevHoldStop` are never
held back by a pending request and may replace an unfinished `DEV_*` request
(`canReplaceOperatorCommand`). `requestFields` puts `sensors` only on `DEV_TEST_*` and `fast`
only on the four tap nudges. A Developer request is `accepted` when the Pi took it; how it went is
in `developerMessage`/`developerResult`. Tap nudges last 0.6 s. A held arrow renews one
`commands/nudge` lease every 250 ms after each write completes. The phone uses a fixed absolute
expiry for each write and clears its own session on release, cancellation, tab changes or pause.
The Pi checks the expiry before forwarding the start or a KEEP packet. Higher RunStart values
require the Pi's updated `runStartLimits` report and the matching bridge and executor builds.

## App-wide monitoring and floating navigation — 2026-11-17

`GarbyRealtimeDb.monitoringTimeMs` shares `monitoringClock` from `MonitoringFlow.kt` with
`shareWhileObserved`: one conflated one-second producer, stopped when its final observer
leaves and with replay cleared. `OperatorViewModel` and `ReturnViewModel` consume that clock;
`DeviceViewModel` selects one sample per five-second freshness bucket. Epoch ages and every
staleness/command window retain their existing limits. Return state and summary use zero
unsubscription delay/replay expiry; tracked request identity remains in SavedStateHandle.

The operator monitor subscribes to the existing validated-network StateFlow and a bounded
Firebase AuthStateListener callback flow. Its former one-second loop no longer queries Android
connectivity or the current user on the main thread. Command submission still performs the
existing current-time/network/auth checks; incoming reports and acknowledgements are not delayed.

`stopButtonStates` maps operator snapshots to the existing stop-state rules and suppresses
unchanged results. Only `FloatingOperatorDock` collects that projection. `GarbyNavHost` never
collects full operator state, so ordinary map frames and clock ticks do not invalidate navigation.
The overlay dock's measured height is supplied by `LocalFloatingDockInset`; GlassScaffold (the
Controls frame is one too) adds it to content padding while backgrounds fill the whole page. The dock's
outer box is transparent; only its rounded glass container and controls paint a background.
The original red/rose palette and control command contracts are preserved.

Map and Controls/Developer apply that padding after `verticalScroll` in their modifier
chain. It therefore scrolls with the content instead of shrinking the viewport before the
header or dock. Content can pass behind both floating glass bars; the initial/final padding
still leaves the first and last items reachable. Home and Activity use lazy content padding
for the same behavior. Neither the bars' hit targets nor their control gates change.

These changes remove known shared work across device brands. They do not establish a new
frame rate without a fresh release-build trace on a phone. Implementation follows the official
[Compose guidance on scoped state reads](https://developer.android.com/develop/ui/compose/performance/bestpractices)
and [coroutine sharing lifecycle](https://kotlinlang.org/api/kotlinx.coroutines/kotlinx-coroutines-core/kotlinx.coroutines.flow/-sharing-started/-companion/-while-subscribed.html).

## Responsibilities

Android authenticates through Firebase, shows what GARBY reports, marks old data
stale, and asks GARBY to start a confirmed manual disposal or return to base. It cannot grant GO, clear an obstacle,
steer a wheel, release an emergency stop, or substitute cached values for sensor
clearance.

| Area | Source |
| --- | --- |
| Firebase gateway (listeners, disposal and return writes) | `realtime/GarbyRealtimeDb.kt` |
| Pure rules, unit tested | `realtime/ReturnLogic.kt`, `Thresholds.kt`, `PiHealth.kt`, `SensorFreshness.kt`, `Models.kt` |
| Dashboard state | `realtime/DeviceViewModel.kt` (screen-scoped, lifecycle-aware) |
| Return workflow | `ReturnViewModel.kt` (activity-scoped, `SavedStateHandle`) |
| Screens | `StartScreen.kt`, `MainDashboard.kt`, `ReturnScreen.kt` |
| Glass design system | `ui/glass/GlassKit.kt`, `ui/glass/GlassVisuals.kt`, `ui/theme/` |

## What the dashboard shows

- **Robot state** from `devices/<id>/status/robotState`, as the Pi maps the executor's lines:
  IDLE (stationary, location confirmed separately), OUTBOUND (driving to the collection point), AT_DESTINATION (waiting there),
  RETURNING, FAULT (`[ROUTE FAULT]` or `[RETURN REJECTED]`), UNKNOWN (controllers restarting or
  BLE down). A route track shows base, collection point and the robot's position by state.
- **Presence** from the Pi heartbeat (`lastSeen`, every 30 s): live up to 90 s, then the state is
  shown as "Last known". This is re-evaluated every 5 s, so a silent Pi cannot stay "online".
- **Bin and air**, with the executor's own thresholds (`MAIN_EXECUTOR_CODE`): load trigger 4.0 kg
  (two filtered readings), 20 kg plausibility; MQ4/MQ137 normal < 400 ≤ warning < 700 ≤ danger;
  MQ135 clean < 300 ≤ moderate < 500 ≤ poor < 700 ≤ very poor; the danger rule (any top band, or
  all three second bands, three packets in a row). Weight is reported only while idle at base.
  Bin distance is the sensor board's raw ultrasonic reading; its fill direction is not assumed.
- **System health** reported by the Pi: heartbeat, BLE link, LiDAR, sensor board, CPU
  temperature (warning at 80 °C like the Pi) and decoded `get_throttled` flags (undervoltage,
  throttling, now or since boot), plus the phone's internet and the cloud connection. Values the
  Pi reported before its heartbeat went stale are labelled "Last known".

## Return workflow

1. Home enables **Return to Base** only when all hold: with robot software
   `JANITOR-20261119` or later, the fresh operator mirror's `route.canReturn` (the Pi takes a
   return from the executor's OUTBOUND COMPLETE and, since 2026-11-19 evening, from an idle robot
   at the remembered Collection area, after an emergency stop, a release or a power cycle; it
   refuses others before sending anything); with older robot software (no `route` object), the
   Pi's `isReadyToReturn` **and**, when published, `robotState` AT_DESTINATION; the heartbeat is
   fresh; BLE and LiDAR are healthy; Firebase is connected; the phone has validated internet; no
   earlier request is still waiting or returning. **Go to the Collection area** (the manual
   disposal request) additionally needs `route.canGo` (only from the remembered Base). Both show
   the Pi's own reason (`goBlocked`, `returnBlocked`) when greyed.
2. After the operator confirms, `requestReturn()` waits for the Firebase connection, purges stale
   writes, then **re-reads the server's status and the current command** and re-applies the same
   gate. A request that fails here is reported as "Nothing was sent".
3. It writes `devices/garby-bin-01/commands/reset` with server `requestedAt`, the anonymous
   operator UID as `requestedBy`, `pending`, and cleared prior outcome fields, then reads back the
   server timestamp. That identity is kept in `SavedStateHandle`, so leaving the screen,
   rotating or backgrounding the app does not lose the request. A write that cannot be confirmed
   is reported as "Delivery not confirmed".
4. Progress comes only from the Pi's transitions of that exact request: **pending** (the Pi
   accepts requests up to 120 s old; the screen counts this down), **ack** (the executor accepted
   and is returning), **done** (matching completion), **failed** with the Pi's reason in words
   (`operator_emergency_stop`, `return_already_in_progress`,
   `controller_rejected_or_route_incomplete`, `completion_unverified`,
   `stale_or_future_reset_request`, `missing_reset_timestamp`). Unknown reasons are shown as-is.
5. Pending beyond 135 s reads "Not accepted"; accepted beyond 15 min 15 s reads "No arrival
   report". These change wording only; ages use Firebase's server-time offset because
   `requestedAt` is server time. A newer request from anyone marks the tracked one as replaced.

The obsolete `APP/isReadyToReset` flag is no longer read. A route fault or interrupted outbound
requires supervised physical recovery, never another app request: after carrying GARBY, the
Developer section's **Where GARBY is** sets the remembered place (`DEV_PLACE_BASE` /
`DEV_PLACE_COLLECTION`), and **Test a route** runs A -> B or B -> A from a place it sets first
(`DEV_ROUTE_TO_COLLECTION` / `DEV_ROUTE_TO_BASE`).

## Home for janitors (2026-11-19 evening)

The trip tracker shows the most recent route report and the last confirmed place from
`operator.route.place` or the older status record. The next card offers the one action
that fits the place (`ui/HomePresentation.kt`: Go at the Base, Return at the Collection area,
Release stop while the emergency stop is on, wait while on the way, ask the supervisor when not
known). Bin, air and the supervisor's system details follow.

Since 2026-11-20 (owner) the **i** is at the top of Controls and opens **How to use GARBY**
(`ui/GarbyGuideSheet.kt`, words in `ui/GarbyGuide.kt`): a full-screen page (`GlassFullScreenDialog`)
with a heading per part, one card per step, numbered or bulleted short lines and a colour key.
The Controls tab's Developer section opens with a password (`realtime/DeveloperLock.kt`, only its
SHA-256 digest in the app; `OperatorViewModel.developerUnlocked`, open until the app is closed or
Lock). It is a convenience lock: the database rules and the Pi still decide every request.

Cards keep their size while their words change (owner, 2026-11-20): changing values sit in rows
that are always shown with a fixed number of lines (`InfoLine(lines)`, `ReasonSlot`, the Home first
card's two-line note, the Map's Held by / Zones / Walls), the Controls "Last request" box is always
there, and a request in flight is shown by the pressed button's spinner, not by new text.

## Freshness and startup

### Manual disposal

The dashboard adds a static **Manual disposal** card and scrollable confirmation dialog.
`DisposalLogic.kt` requires internet/cloud, fresh Pi and 15-second executor eligibility,
explicit IDLE, BLE and a loaded command record. Bin level, gas, load and obstacle readings
do not authorize or prevent the request: the controllers retain all movement gates. A
pending/dispatching/unknown command and a submission already in progress disable the action.

`DeviceViewModel` collects one new conflated `commands/dispose` listener inside the existing
visible-screen coroutine scope. It detaches on backgrounding; no timer or thread pool is
added. Submission and snapshot decoding use `GarbyDispatchers.background`, with Firebase
Tasks/callbacks suspending. Existing bitmap limits, lazy grid, reduced effects and no-blur
rendering remain intact; no dependency or Android permission is added.

After confirmation, the ViewModel rechecks readiness, then the gateway re-reads device status
and the command before an atomic compare-and-set transaction. A random request ID and
server timestamp identify the request. Competing or unresolved requests abort replacement;
speculative local transaction events are disabled. Timeout/cancellation purges pending
writes and reports uncertainty when transmission may have happened. A committed write is
displayed as pending until the Pi records the matching executor ACK (`accepted`), rejection
(`failed`) or missing result (`unconfirmed`). Acceptance does not claim arrival. Server
command state remains available after rotation/process death; there is no automatic resend.

The Pi claims each request durably before one START; recovery only queries the recorded
controller ID. `commands/reset` and its existing return rules do not change. Rules preparation
is in `FIREBASE_CONFIGURATION.md`; `DisposalLogicTest.kt` is prepared for the Windows test run.

Dashboard values expire after 90 s, with 30 s future-clock tolerance. Unknown values remain
unavailable rather than synthetic zeros; the Pi's 999 cm and -1 sentinels show as unavailable.
Firebase fields are read with type-safe getters, so one malformed field cannot fail a stream.
Listeners attach only while a screen is visible (`repeatOnLifecycle`, `WhileSubscribed`).

## Glass design

The activity and confirmation dialogs use immersive fullscreen: Android status/navigation
bars are hidden using the shared `ui/Fullscreen.kt` window policy. An edge swipe reveals
transient system controls; focus restoration reapplies the policy. Compose dialogs own a
separate window and a disposable focus listener. Insets still protect display cutouts;
hidden bars no longer reserve the normal status/navigation space.

Launcher foreground is a vector traced from the retained official GARBY wordmark/cart,
centered inside the 66 dp adaptive safe circle. The print-only ring and tagline are omitted
for small-size legibility. The themed foreground uses the same silhouette. Regenerate the
vector from `design/garby_logo_source_2000x1467.webp` with
`design/generate_launcher_mark.py` (Python + Pillow); the original artwork is unchanged.

Shared `glassSurface` samples the softly filtered marble in screen coordinates. A stronger
magnification bends the image around the bevel on floating controls and overlays. The reduced
profile uses the body sample and reflective rim on scrolling cards. Translucent tints and cool
and rose reflections define the surface. Dialogs and Logs use denser glass for reading. Controls
uses red, rose and amber section accents.
The dock and Controls section picker share one selection capsule per tab group. Two spring
positions let it stretch and settle between tabs, with both positions read in the draw phase.
The Controls section picker stacks its tabs when the labels need more room. Circular press
feedback stays inside each tab group. The incoming dock page slides in the direction of the
selected tab, and capable devices also crossfade the pages.
Status colours come with an icon or a word. Text uses the Android sans serif, and the GARBY
wordmark keeps the bundled display face.

All five tabs share one crimson marble backdrop. The visible image uses a 640 px sampling
cap and cached shading. Its matching blur is a bundled 235 × 418 px WebP. Pane placement
updates the texture offset in the draw phase as the content scrolls, including on older Android
versions. Small dialogs can sample the activity's backdrop from their own window.
The Logs pane uses dense white-accent glass to keep its white, amber and red lines readable.
Its top bar has Copy (the shown lines, as plain
text, through `LocalClipboard`) and Clear. Clear is local to the phone: `OperatorViewModel`
keeps a `LogClearMark` (the Pi run's `launcher.startedAt` and the newest line number) and
`linesAfterClear` hides lines up to it; a mark from another Pi run, or above every line
received, hides nothing. Nothing is written to the database for either.

Category dividers combine a stable icon/accent, a concise description and an independent
status summary. `ui/DashboardIndicators.kt` derives summaries from fresh, valid readings and
the same levels used by the system tiles. Positive sensor counts require cloud and phone
connectivity plus valid timestamps; current gas warnings remain visible if another sensor
is missing. These summaries only describe telemetry and never affect robot control or the
return gate. Headings merge their accessible descriptions, and status capsules wrap below
the title when needed. Metric-card status has its own row, avoiding competition with the icon
on narrow cards. All new decoration is static.

The adaptive metric grid scales its minimum card width with the user's font scale. Larger
text therefore selects fewer columns instead of squeezing the readings and units. Cards
share a 264 dp minimum height at the default font size; explanatory update text can wrap.

Large bitmaps live in `res/drawable-nodpi` so they are not density-scaled at decode (the old
`drawable/` placement turned the 2000 px logo into an ~80 MB bitmap on a 420 dpi phone). The
launcher icon is adaptive with a themed (monochrome) layer; the original 2000 px logo is kept as
source art in `design/`.

### Low-end rendering and background work (2.0.1)

The 2026-11-17 follow-up removes blocking font loads: the three bundled Montserrat resources
use `FontLoadingStrategy.Async`, with fallback text until loading completes. The Connect page
uses three keyed lazy sections, retaining its scroll access and spacing without `BoxWithConstraints`.
On the conservative profile, authentication and loaded/skeleton content render directly rather
than using `AnimatedContent` with empty transitions; tab icons omit their scale animation state
and graphics layer. Return/operator ViewModels are created only inside authenticated content
and retain activity ownership across tabs. This adds no polling or background worker.

The owner reports lag before connecting and confirms Android Studio Run/Debug. No robot-data
listener is active on that screen. Debug overhead is a likely contributor, not a measured sole
cause. The existing optimized `benchmark` variant and Windows capture instructions are documented
in [the measurement guide](docs/2026-11-17-performance-capture.md). A fresh on-phone optimized
trace is required before claiming the remaining lag resolved; historical results are unchanged.

`performance/DevicePerformance.kt` selects a stable process-wide profile from Android's low-RAM
flag, total RAM (up to 6 GiB), heap class (up to 192 MiB), or CPU count (up to four). No brand/model
conditions are used. Both profiles draw the same glass texture and animate the dock selection.
The reduced profile uses a short incoming tab slide and immediate gauge updates.
Loading spinners still indicate active work.

All app-owned background CPU work uses one shared `Dispatchers.Default.limitedParallelism`
view: one worker at a time on reduced-effects devices, two otherwise. This does not resize the
global coroutine pool or Firebase's own network threads. Firebase Tasks suspend instead of
blocking workers. Callback channels conflate before snapshot decoding as well as at the output,
so bursts replace queued obsolete telemetry; unchanged decoded states are suppressed. The
dashboard and return workflow share connection/status listeners. The last subscriber detaches
them; replay expires on stop, and errors still reach each consumer. Existing screen lifecycle
and return-workflow subscription timeouts remain in force.

Bundled artwork is decoded on that background dispatcher with power-of-two sampling. The
glass backdrop limits the sampled dimension to 640 px and reuses a small blurred texture.
The logo uses a 512 px limit on
reduced-effects devices and 1024 px on capable devices.
The shared decoded cache is
byte-bounded (4 MiB reduced, 16 MiB otherwise), serialized against duplicate decodes, and cleared
on memory pressure/background trim. Active images are never forcibly recycled. At the new
backdrop limit, the bundled 941 × 1672 px image samples to about 235 × 418 px.
The control write, server readiness re-read and freshness deadlines are unchanged.

The return ViewModel also moves its clock-driven readiness/progress combination upstream of
`flowOn(GarbyDispatchers.background)`. Return submission performs server queries/response
decoding on that same bounded dispatcher, then updates `SavedStateHandle` and visible
submission state on the main dispatcher. All Firebase Tasks still suspend; no worker blocks
on network I/O and no new thread pool or timing gate is added.

Device observations and verification are described in `docs/2026-11-14-low-end-performance.md`.
App evidence is retained under this repository's `docs/verification/` directory.
Before/after phone acceptance is a separate step from source changes and successful builds.

## Notifications

FCM registers app instances by Firebase Installation ID (`firebase_messaging_installation_id_enabled`);
the deprecated registration-token API is not used. After sign-in the app publishes its ID at
`devices/<id>/fcmInstallationId`. This repository supplies no FCM sender; the receiver accepts the
existing `isRunningToPointB` / `isReadyToReturn` events. The small icon is the monochrome cart glyph.

## Build

AGP 9.5.1, Gradle 9.9.1 (wrapper pinned by SHA-256), Kotlin 2.4.21, Compose BOM 2026.09.00,
Firebase BoM 35.2.0, compileSdk 37.2, targetSdk 37, minSdk 26, Java 21. Android 17 target-only
changes (local-network permission, certificate transparency, background audio, widgets) do not
affect this Firebase-only app.

For a checkout on a network share, the build machine can set an absolute `garby.buildRoot` in
`local.properties` to put build outputs on its local disk. Gradle's project cache is a separate
directory. Use `--project-cache-dir` to move that cache to local storage. The project disables
the configuration cache by default because GVFS SMB can reject operations on
`.gradle/configuration-cache/…/entry.bin`. Task-output caching remains enabled, and local builds
can opt in with `--configuration-cache`. Daemon memory is 3 GB heap and 1 GB metaspace.

The Android repository runs its own unit tests, assembly and lint. Optional interoperability
checks in the separate robot repository can use an external app checkout. Here,
`python -B tools/static_quality_check.py` checks release invariants without an Android SDK.
Release assembly is signed with the persistent release key (alias `garby-release`) when
`GARBY_KEYSTORE_FILE` supplies it, as the CI workflow does from repository secrets, and is
unsigned otherwise; no build makes up a release key.

`:app:assembleBenchmark` creates an installable, non-debuggable, R8-minified build signed with
the local development key, for performance checks on the phone. It uses the same application
ID and data as the app; obtain approval before replacing the phone installation. This is a local
verification artifact, not production signing. Use release-equivalent builds for performance
comparisons because Compose debug instrumentation adds substantial overhead.

## Manual-disposal outcome reconciliation

Local uncertain-delivery notices carry their generated request ID. A known server stage for
that exact ID clears the local warning and displays the authoritative request status. This
also handles the listener arriving before the write callback. A report for another ID or an
unknown stage cannot resolve the uncertainty, and a write receipt cannot replace a newer
request or downgrade an outcome already delivered by the listener. This adds no listener,
timer or network retry. Acceptance still describes route intent, separately from arrival.
