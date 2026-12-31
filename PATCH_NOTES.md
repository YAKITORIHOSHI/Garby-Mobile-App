# GARBY Mobile App - Patch Notes

## Updates that do not hang — 2026-12-31 (versionCode 12)

Owner: "There was an issue, the installation takes MINUTES."

- **Why.** Google Play Protect had never seen the new file and scanned it for 15 seconds. The phone (Android 12)
  waits 17 seconds, then left the update standing at "Installing…" and carried it out only after about an hour
  of use. The second try took seconds, because Google knew the file by then.
- **Releases** are now scanned once before they are published, so no phone is the first (README, Releases).
- **The installer has its own window.** It lay over GARBY, so a hanging installation also hid STOP. GARBY's icon
  now always opens GARBY, and **Install the new version** there replaces the window that hangs. The start page
  says so.

## The supervisor's page in the middle — 2026-12-31 (versionCode 11)

Owner, about the locked Developer page: "Make this center and fix the eye toggle too."

- The password card stands in the middle between the header and the tabs, with its words centred. While the
  keyboard is open it moves up, so the field and **Unlock** stay in sight.
- The eye that shows the password is a plain icon inside the field. It was a glass ball as tall as the field and
  lay over its border.

## Start Garby, simple tabs, hallway navigation and updates — 2026-12-24 (versionCode 10)

Owner's list of 2026-12-24.

- **Back after a locked phone.** The app stayed on "offline" after the phone had slept. The network state
  came from one callback that a sleeping phone can miss, the old connection was not opened again at once,
  and a report listener the server had ended never came back. All three recover by themselves now, and an
  outage counts only while the app is on screen.
- **Start page with an update check.** Every start asks the Most Latest release for a newer version,
  downloads it, compares its SHA-256 digest and signer, and opens Android's installer. The installer file
  is deleted after the update. Home opens by itself when the check and the sign-in are done. The button is
  called **Start Garby** (was Connect to Garby).
- **The sign-in ends every day at 5 in the morning.** The phone's approved ID stays the same. It also stays
  after **Sign out** now; before, the phone had to be approved again.
- **Where GARBY is.** Home draws the hallway from above, as a car's navigation does: walls, a scale in
  metres, both places, and GARBY with its wheels and light, pointing where it drives. The way ahead is blue
  with arrows. Under it stand the five parts of the trip (Leave, Turn, Hallway, Turn, Park), the metres to go
  and the time left, by how far the wheels have taken it. A sign on GARBY shows when it waits or was
  stopped, and a "?" when its place is not known.
- **Tabs for janitors:** Home, Status, Map, Help and Developer. Home has the trips, the choices after the
  red STOP, the bin, the air and power. Status says in one sentence whether GARBY is OK. Help is the guide.
  The words are plain; technical values moved to Developer.
- **Developer** has four pages: Live, Tests, Logs and Power. New there: both controllers' firmware, the raw
  sensor cards and the robot's own words on the Map.
- **Sensors to read at a glance** (owner, 2026-12-31: "it was too plain"). Home draws the bin with its trash
  and the line where it counts as full, a scale with its hand, and a dial for each of the three gas sensors.
  Each shows the live value, a word for it ("Has room", "Nearly full", "Raised"), the limit the robot itself
  uses and what is left until it: level 40 cm, weight 4 kg, gas 700 on one sensor or MQ4 400, MQ137 400 and
  MQ135 500 together. A level deeper than the bin says "Check the bin". A sensor without a new reading says
  so with its last value; before, the old weight looked live while the controllers were off. The gas cards
  under Developer have the same limits.
- **The "Full" line makes sense and the level holds still** (owner, 2026-12-31: "why is it there? And why
  everytime it keeps vanishing and not stable"). The robot's limit is 40 cm again. At 90 cm the line lay almost on
  the floor, and a bin with 66 cm of room said "Full". The bin has a coloured scale beside it now, with the zone in
  which it counts as full. Robot software `BINLEVEL-20261231` sends the middle of the echoes of the last 15
  seconds; older software sends each single echo, and the trash then jumps and vanishes.
- **STOP at the Base, said plainly.** Help promised that the red STOP "keeps it stopped". At the Base the robot
  itself releases a STOP that was on before a full bin or a gas alarm, and leaves after the alarm (owner's rule,
  2026-12-03). Help and Home say so now, and to turn GARBY off before working on it.
- **LiDAR on Status.** It said "check" while the Map was fine. With robot software `SIDETILT-20261224` it
  follows the scans.
- **Seen on rendered pages and corrected:** "Developer" broke in two in the dock, a stopped trip was marked
  "Waiting", Home offered a trip while GARBY was silent, the Map said nothing was ahead beside drawn
  points, and the start page did not fit during a download.
- Gradle 9.9.4, Kotlin 2.5.0, Compose BOM 2026.12.00, Activity 1.13.1, Fragment 1.9.2, Firebase BoM 35.3.0
  and newer workflow actions. Lint reports no errors and no warnings; two fonts nothing used are gone.

## ToF map points and steady card widths — 2026-12-04

- The Map draws what GARBY's front sensor mapped while it stood (robot `TOFMAP-20261204`)
  as cyan squares on the radar and the ToF map, filled for a chair foot or a leg. The legend
  lists them.
- Controls cards, their loading placeholders and the columns that reveal them fill the
  width. They were as wide as their words, and narrowed as the words changed (owner: "the
  width suddenly goes lower"). The Map legend keeps its rows whatever the ToF state.

## Frosted glass refresh — 2026-11-22

- The dock and headers use brighter edge reflections over softened crimson marble. A single
  selection capsule moves between dock tabs. Cards use quieter rims, with denser glass for
  confirmations and Logs.
- Controls uses the shared header and a segmented section picker. The emergency stop and
  shutdown confirmation use red. Home's route marker uses the new glass material.
- Screen text uses the system sans serif. The welcome wordmark keeps its display face.
- Cached gradients and sampled artwork render the glass. The reduced-effects profile snaps the
  dock selection into place and skips elevation.

## Sensor checks as a list, buttons that look available — 2026-11-20

Owner: rework "1. Sensors GARBY obeys during a test" as a list, and redesign buttons when they are
available ("the Danger Buttons were not noticeable when available").
- **1. Sensor checks during a test** (Developer): one row per sensor (LiDAR, Gyro (MPU), Sonar)
  with an icon, what it does and a switch with ON/OFF; the whole row toggles. Green while the
  check is on, amber while it is left out. The same sensor selection is sent as before.
- **Available vs unavailable buttons** (all Controls tabs): an available button now glows in its
  tab's colour (tinted fill, coloured rim and icon). An unavailable one is flat and dark with a
  faint rim, dimmer text and the lock, with the reason underneath as before.
- **Danger tab**: Reboot Raspberry Pi and Restart Pi and controllers are solid amber when
  available, and Shut down Raspberry Pi is solid red. Each still asks first and still needs the
  emergency stop.
**Checked here**: `:app:testDebugUnitTest`, `:app:lintDebug` (no issues),
`tools/static_quality_check.py` PASS. **Not yet seen on a phone.**

## Contact Customer Support — 2026-11-20

Owner: a customer service email, garby039@gmail.com, shown as **Contact Customer Support**. The
button is on the **Start** screen under Connect and in **How to use GARBY** under Getting help (its
own "Customer support" card before Got it). A tap opens the phone's email app: the default one at
once, or Android's list of email apps if none is chosen. The new email is addressed to support
with the subject "GARBY support". On a phone with no email app, the address is copied and a
message says so. The address is in `ui/GarbySupport.kt`, the button in `ui/ContactSupportButton.kt`.
**Checked here**: `GarbySupportTest` (2 tests) with the rest of `:app:testDebugUnitTest`, `:app:lintDebug`
(no issues), `tools/static_quality_check.py` PASS. **Not yet tapped on a phone.**

## Keyboard leaves the tabs below, the stop floats above it — 2026-11-20

Owner (screenshot of Controls → Developer → RunStart "Steps" with the number pad open): the whole
dock had been lifted above the keyboard. Now the **tabs stay on the bottom edge** under an open
keyboard, and **EMERGENCY STOP floats alone just above the keyboard** in its own glass. As the
keyboard closes, the stop rides back down and sits on top of the tabs in one dock again.
While the keyboard is open, the page ends above the floating stop, so the field being typed in
scrolls into view instead of hiding behind it. The dock ignores the keyboard
(`ui/BottomBar.kt`: system bars and cutout only), and the activity uses `adjustResize`, so the window never
pans. **Checked here**: `:app:testDebugUnitTest` and `:app:lintDebug` (no issues), `tools/static_quality_check.py`
PASS. **Not yet seen on a phone.**

## Guide page, Developer password, plain messages, cards that stay still — 2026-11-20 (not built yet)

Owner's requests of 2026-11-20:
- **Activity and Logs** have no back button any more (the dock and the phone's Back go between tabs).
- **How to use GARBY** is a full page instead of a cramped dialog: a heading per part (Every day,
  If something happens, Getting help), one card per step with an icon, numbered steps where the
  order matters, short lines, the red STOP's three choices as labelled options, a colour key with
  real colour dots and reminders in a note box. Its **i** moved from Home's top bar to the top of
  Controls. Words in `ui/GarbyGuide.kt`, page in `ui/GarbyGuideSheet.kt`.
- **Developer password** (the owner's, 2026-11-20): Controls → Developer shows a password box first; it stays
  open until the app is closed or **Lock developer tools**. Only the SHA-256 digest is in the app
  (`realtime/DeveloperLock.kt`). A convenience lock, not security: what a phone may ask GARBY is
  still decided by the database rules and the Pi.
- **Plain messages**: no more "approved phone ID", "operator list", "the owner adds it in the
  Firebase console" or raw Firebase errors. Offline: "No internet connection. Connect this phone to
  the internet, then press Connect." A phone not set up: "This phone cannot control GARBY yet …
  Ask the supervisor to set it up." The phone's ID moved from Controls → System to Developer →
  Developer access.
- **Cards that stay still**: "GARBY now" always shows all its rows (Report, State, Emergency stop,
  Route step, Held by, In view, Zones, Controllers) with fixed lines; Bench status likewise; the
  "Last request" box is always at the top of Controls; reasons under buttons have a reserved slot
  and the moment a request is in flight no longer adds text (the button's spinner shows it), so the
  Developer pad no longer jumps when an arrow is pressed. The same on Home's first card and action
  card, the Map's "In view" card and the Activity checklist. The Controls top-bar status is one line.
- **Checked here**: 88 plain-Kotlin model tests (kotlinc 2.4.21, JUnit 4.13.2), among them the new
  `GarbyGuideTest` and `DeveloperLockTest` (its own test word: the real password is in no file);
  `tools/static_quality_check.py` PASS (52 Kotlin files);
  the robot repository's contract test 21 OK. **Not built**: every Compose file is uncompiled here
  (no Android SDK); build and lint on the Windows PC.

## Janitor layout, place-aware Go and Return, Developer place and route tests — 2026-11-19 evening (not built yet)

- **Where GARBY is** (owner: "if garby was on the disposal/collection area, the return to base was
  not available yet the status says that garby was at collection area"): the robot software
  `JANITOR-20261119` publishes `operator.route` (`realtime/RouteStatus.kt`): the remembered
  place (kept through shutdown) and whether **Go to the Collection area** and **Return to Base**
  may be asked for now, with plain reasons. Return to Base is now offered whenever GARBY is idle
  at the Collection area, also after an emergency stop, a release or a power cycle; Go only from
  the Base. Without the `route` object (older robot software) the old destination rule applies.
- **Home for janitors**: "WHERE GARBY IS" and "WHAT IT IS DOING" in plain words on the first
  card, then one main action for the place (Go / Return / Release stop / wait / ask the
  supervisor) with its reason when greyed, then the bin and air, then "System details · for the
  supervisor". The separate activity card is folded into the first card.
- **i** at the end of the Home top bar: "How to use GARBY" (`ui/HomeInstructions.kt`, one file
  to edit): the two places, sending GARBY, changing the bag with a shutdown, bringing it back,
  the red STOP and its three choices, colours, waiting for a clear way, when to call the
  supervisor.
- **Controls**: "After the red STOP", "Sensors · for the supervisor"; Developer starts with
  **Where GARBY is** (At the Base / At the Collection area, `DEV_PLACE_BASE`,
  `DEV_PLACE_COLLECTION`: nothing moves) and **Test a route** (Base → Collection area /
  Collection area → Base, `DEV_ROUTE_TO_COLLECTION`, `DEV_ROUTE_TO_BASE`: the Pi sets the start
  place, then runs the whole route with every normal check). Place buttons need only the Pi;
  route tests need the stop released.
- The activity card recognises the Pi's new step text for every route turn (" · turn: only the
  spin circle and moving objects hold it"); return check texts say "Collection area".
- Firebase rules example: the four new actions in `commands/operator`. Publish them with the APK.
- Done by Codex (the owner's chosen subagent) until its usage limit, finished and reviewed line by
  line by Claude against the real signatures.
- **Checked here**: 83 plain-Kotlin model tests compiled with kotlinc 2.4.21 and run with JUnit
  4.13.2, among them the new `RouteStatusTest` (8) and `HomePresentationTest` (4).
  `OperatorModelsTest` (its wire-name list now has the four actions), `RobotLocationTest` and
  `DashboardIndicatorsTest` need Compose and did not run. `tools/static_quality_check.py` PASS
  (2026-11-20; its Home confirmation markers now name "Go to the Collection area?" and "Return to
  Base?" instead of the old "Start manual disposal?"). **Not built**: `:app:compileDebugKotlin`,
  `:app:testDebugUnitTest` and `:app:lintDebug` are to do on the Windows PC; every Compose file
  is uncompiled.

## Route line direction and arrow, robot alerts — 2026-11-19 (not built yet)

- **Home route line** (owner: "if it was going back the line should Collection point going to
  Base and Base to Collection point, make the dot into arrow"): while GARBY returns, the line
  reads **Collection point → Base**; otherwise **Base → Collection point**. A travelling robot is
  an **arrow** pointing where it is going (`RouteTrack`, `ArrowMarkerShape`); parked at either end
  it keeps the round GARBY marker, and a robot stopped mid-route without a known direction keeps
  the round "!" marker. Reverse to start used to be drawn as "to base" always; it now follows the
  Pi's route step (`reverseTowardBase`): an interrupted return drives back to the collection
  point, an interrupted outbound back to base, and an unreported one is drawn without a direction.
- **Alerts** (owner: "Add notification for Blocked, Reached Points, and Other important
  matters"): `realtime/RobotAlerts.kt` decides them from the operator mirror and the Pi's
  `status/lastArrival`; `notifications/RobotAlertWatcher.kt` posts them for as long as a user is
  signed in, whichever screen is open, one slot per kind. **Blocked** (a route held 10 s, with
  the Pi's reason and step; removed when it moves on), **Reached the collection point** / **Back
  at base** (the executor's completed routes), **Back at the start** (reverse to start),
  **On its way / Returning**, **Emergency stop on** (removed on release), **Route fault**,
  **Controllers stopped reporting** (link down 10 s during a route), **Pi stopped reporting**
  (no status for 30 s during a route, only while this phone is online). The first report after
  the app starts or after a silent Pi only sets what is true now, so a Pi restart's own stop
  latch is not announced. Android can still stop a backgrounded app; a closed app gets nothing
  until a Pi-sent push exists.
- The activity card still says **Turning** for the turn at the hallway centre: Pi
  `PARKCLOSE-20261119` adds " · centre turn, ..." to that step's text.
- **Not built or tested here** (no Android SDK on the Pi; the owner builds on Windows):
  `RobotAlertsTest` (12 tests) and two new checks in `RobotLocationTest` / `RobotActivityTest`
  are written but have not run; `:app:compileDebugKotlin`, `:app:testDebugUnitTest`,
  `:app:lintDebug` and `tools/static_quality_check.py` are still to do.

## Logs glass container, Copy and Clear, Controls on the marble — 2026-11-19

- **Logs**: the lines now sit inside a white-accent liquid-glass container (owner: "add container
  for the background of logs, make it white accent liquid glassmorphism"). The filter pills stay
  above it and the note about the 200 lines below it; the lines scroll inside the glass and still
  follow new lines unless scrolled up. Reduced-effects phones keep the frost and rim, without the
  highlight and glow.
- **Copy and Clear** in the Logs top bar (owner: "Add copy and clear logs on Logs TAB"). Copy puts
  the lines on screen (after the filter) on the clipboard as plain text, oldest first; Android 13+
  confirms it itself, older phones show "Copied N lines". Clear hides the lines received so far
  **on this phone only**: nothing is written, the Pi's slots and its `~/garby-logs` file are
  unchanged, new lines keep appearing, and "N earlier lines cleared on this phone · Show" brings
  them back. A clear belongs to one Pi run (`launcher.startedAt` plus the line number); after a Pi
  restart the numbering starts again, so an old clear hides nothing. It lasts until the app closes.
- **Controls** uses the same marble backdrop as Home, Map, Activity and Logs (owner: "the control
  background was different ... make the default ... the original marble"), through the shared
  `GlassScaffold`. Its red/rose panels, sections and commands are unchanged.
- Checked on Windows with the Android SDK: `:app:compileDebugKotlin` with no Kotlin warnings,
  `:app:testDebugUnitTest` 113 tests passed (3 new in `PartsAndLogsTest` for Clear and Copy),
  `:app:lintDebug` "No issues found", Gradle `--warning-mode all` printed no deprecations;
  `tools/static_quality_check.py` PASS. Not yet seen on a phone.

## General status, Logs tab, map in the middle — 2026-11-19

- **Activity → General status** (owner: "on Activity TAB please add a section at the bottom for
  the general status ... and remove the others that may cause redundancy"): RasPi (LiDAR, level
  and gas sensor) and MCU (SIM module, MPU, motor drivers, load cell), each with the Pi's state
  and words from the operator mirror's `parts`; a stale mirror shows "Last known: ..." as
  Unknown, and the MCU group says when the Bluetooth link is down. Home's Robot link, LiDAR and
  Sensor board tiles were removed as duplicates. Display only.
- **Logs tab**: the Pi's newest 200 lines, All / Warnings / Errors, following new lines unless
  scrolled up. Leased like the map (`commands/logs`, every 20 s while open).
- **Dock order**: Home · Controls · Map · Activity · Logs (owner: "the map tab was on the
  center"). Tab labels use the small label size so five fit on a narrow phone.
- Needs robot software `STATUS-20261119` (Pi) for both, executor `STATUS-20261119` for the SIM
  module and load cell rows, and the updated example rules (`commands/logs`, `logs`).
- Checked: `tools/static_quality_check.py` PASS. `RobotParts.kt`, `PiLog.kt`, `PiHealth.kt`,
  `OperatorModels.kt` and the new `PartsAndLogsTest` compiled with Kotlin 2.4.21 on the Pi and
  the 5 tests pass. The Compose screens (`LogsScreen`, the Activity section, the dock) were not
  compiled: there is no Android SDK on the Pi. Build and run the unit tests before installing.

## Danger section on the Controls screen — 2026-11-18

- A third section, **Danger** (amber), beside Controls and Developer (owner: "Danger TAB:
  ShutDown RasPi and Reboot RasPi -> 'sudo systemctl'", "Move the reset MCU on the danger TAB").
  It holds **Reboot Raspberry Pi** (`PI_REBOOT`), **Shut down Raspberry Pi** (`PI_SHUTDOWN`) and
  **Restart Pi and controllers** (`REBOOT`, moved from Controls → System).
- They are offered when the Pi says so (`canPowerPi`): the emergency stop on, confirmed by the
  controllers while they are connected; without a controller link the Pi latches the stop
  itself, so these two do not need the link. Older robot software without the field never
  offers them and says to update it.
- Each asks first. The Reboot question says whether the robot software starts again by itself
  (`launcher.bootStart`); Shut down says to wait about 20 s before switching the power off.
  A panel shows the stop, the controller link, startup at boot, the software and the Pi's message.
- Needs robot software `DANGER-20261118` and the updated example rules (two new actions). The
  Pi side, `sudo` rule and boot startup are in the robot repository,
  `docs/danger-tab-startup-2026-11-18.md`.
- Checked: `tools/static_quality_check.py` PASS; wire names, the Pi's action lists and the rules
  regex compared by script. Not compiled or unit-tested here (no JDK on the Pi): build and run
  `OperatorModelsTest` before release.

## Every Controls-tab control checked against the Pi — 2026-11-18

- Each control was traced to the Pi function its request reaches and now behaves as the Pi
  monitor's Controls tab / Developer window does. Full table:
  [robot repository, `docs/phone-controls-rundown-2026-11-18.md`](https://github.com/YAKITORIHOSHI/Garby).
- Ordinary requests (Release, Continue, Reverse, sonar, read-only, restart) no longer carry
  the `sensors`/`fast` fields; only bench tests carry the sensor selection and only nudges
  Normal/Fast. The example rules refuse unknown fields, which would have refused every one of
  them as "not on GARBY's operator list".
- Developer controls follow the Pi's own readiness (`developerEnabled`) and show its reason
  (`developerBlocked`), the running/last test (`developerMessage`) and the result. Stop test and
  Stop are available while a test or nudge runs, and may overtake the developer request they
  stop. Sensor chips lock while a test runs; turns are offered only with the gyro ticked.
  Bench-test confirmations list the sensors obeyed/ignored and the floor warning for turns.
- Remote drive is **Tap = short nudge** (owner's choice): each arrow tap drives 0.6 s, timed
  and stopped by the Pi, about 18 cm Normal / 36 cm Fast; no sensor checks, as on the Pi.
- RunStart shows the list saved on the robot (steps, done/current marks, place, speed and
  acceleration). Continue run / Reverse to start follow the Pi's RunStart tab, including after
  an emergency stop (the Pi releases it first); Discard saved works whenever a list is saved
  and not moving.
- RunStart editor (owner's follow-up): numbered rows with what each step does and a steps
  field, a bin per row, Add step (up to 20), Copy saved list, Max speed and Acceleration fields
  (2351 and 4800 by default) and Start run. The rows are checked with the Pi window's rules
  and words; Start run stays locked with that reason until they pass, and the confirmation
  lists the steps. The rows lock while a list moves or stands part-way, as on the Pi.
- Buttons side by side are now one height whatever their labels wrap to, with a shared reason
  shown once underneath; the nudge pad is five identical cells. RunStart uses the Pi window's
  short names (Start run, Continue run, Reverse to start, Discard saved). Long confirmations
  scroll inside the dialog.
- Developer outcomes say "taken by GARBY's Pi" instead of "confirmed by the controllers".
  `firebase/manual-disposal.rules.example.json` lists all 32 actions and the optional
  `sensors`, `fast`, `program`, `speed` and `accel` fields; it was not published.
- Lint: `MapScreen.kt` read `Locale.getDefault()` in a composable (NonObservableLocale, a lint
  error from the earlier map change); it now reads `LocalConfiguration`.
- Needs robot software `PHONEDEV-20261118`; with older Pi software the RunStart group says to
  update it. JVM unit tests (104), Kotlin compilation, Android lint and the static checker pass
  on Windows; nothing was run on a phone or the robot. MCU upload: None.

## Home activity, centered map and inspection cleanup — 2026-11-17

- Added app-wide internet session handling using the existing Android validated-network
  callbacks. A three-second confirmed outage cancels sign-in/local workflow tracking and
  returns to Connect from any tab while retaining the approved anonymous Firebase identity,
  as the owner selected. A brief network handoff cancels the pending session closure.
  Connect is disabled offline; recovery requires a deliberate Connect tap.
  Late completion of a cancelled authentication task cannot reopen a closed session. No
  HTTP polling, new worker pool or robot command is introduced.
  Network callbacks now consume their delivered capabilities and track the current default
  network; loss of an old network during handoff cannot overwrite the replacement's state.
- Home adds a Current activity section: Running, Blocked, Turning, Idle, Parked, Emergency
  stopped or Route fault. It uses the existing operator mirror; no extra database listener
  or polling loop. Holds override route-leg turns, emergency stop dominates, and absent,
  stale or disconnected reports show activity unavailable. The card observes a distinct
  projection so unchanged clock/map updates do not redraw the grid. Idle does not prove location.
- Centered the map's loading viewport, wrapped waiting text and Range group. Range choices
  can wrap at larger text sizes and expose the selected radio state to accessibility services.
- The 84 dp radar progress sweep now rotates on every performance profile while Map is
  resumed and waiting. It reads animation phase only in drawing and caches brushes/geometry.
  It pauses when backgrounded/leaving the tab and is removed on live data or ten-second sleep.
  The user explicitly requested this active loader; decorative motion remains reduced.
- Removed an unused dashboard import and the unreferenced RingGauge/GlassDock helpers with
  exclusive imports. Map decimal formatting now supplies the device locale explicitly.
  No inspection rules were disabled or warnings broadly suppressed. The configured Firebase
  registration APIs were checked against current official documentation and retained.
- Inspection results from the Windows IDE are not available in this environment; an actual
  Problems export/list is still needed to account for every reported warning/error. Existing
  static checks and source evidence are recorded in `docs/verification/2026-11-17-inspection-map/`.
  Compilation, JVM tests and Android lint cannot start here without the Gradle/SDK toolchain.
  MCU upload and Pi deployment: None for these Android changes.

## Map/Controls content behind floating bars — 2026-11-17

- Moved Map and Controls/Developer scaffold padding inside their scrolling content. Their
  viewport now extends behind the floating top bar and bottom tabs/emergency-stop container,
  matching Home and Activity. Previously outer padding stopped content at the bars and
  exposed a solid-looking background strip. End spacing still lets the last item scroll clear
  of the dock. Red/rose colors, glass surfaces, command gates and polling are unchanged.
- Source/static checks recorded in `docs/verification/2026-11-17-floating-scroll/`. Android
  compilation/layout cannot run on this host without Gradle/SDK access; rebuild the existing
  benchmark variant on Windows for the visual check. MCU upload/Pi deployment: None.

## Connect-screen rendering and debug-build diagnosis — 2026-11-17

- The owner confirms lag before connecting and use of Android Studio Run/Debug. Live-data
  polling does not explain lag on that screen; release-equivalent measurement is required.
  The existing `benchmark` variant already provides R8 optimization without debug
  instrumentation. The README now points Windows users to it and to a scoped frame capture.
- Bundled Montserrat fonts load asynchronously instead of blocking first text composition.
  The same fonts, red/rose palette and glass visuals remain; fallback text can reflow once.
- The conservative profile bypasses authentication/loading `AnimatedContent` entirely and
  avoids the tab icon's idle animation state/graphics layer. The Connect screen uses a lazy
  list instead of constraint-time subcomposition and an eager scrolling column. Operator and
  return ViewModels are created after authentication, retaining their activity scope across tabs.
- Source changes need a fresh build on Windows. No new phone frame-rate improvement is claimed;
  this host has no Android SDK/ADB or cached Gradle distribution. MCU upload and Pi deployment:
  None for this follow-up. Earlier arrival-related Executor/Pi requirements remain separate.

## App-wide monitoring, floating dock and original palette — 2026-11-17

- Navigation no longer collects complete operator state on every clock tick/map frame. The
  small dock observes a distinct stop-button projection; genuine stop/link/status changes
  still reach it immediately.
- Operator, return and dashboard monitoring share one foreground clock. Dashboard freshness
  keeps its five-second cadence; operator/return age checks keep their one-second cadence.
  Authentication and internet status use callbacks instead of per-second main-thread polls.
  Return sharing stops immediately when unobserved and clears its live-state replay.
- Tabs/emergency stop overlay the full-size page inside their glass container, without a solid
  external strip. Measured dock height pads page content so the last action stays reachable.
  The conservative profile skips dock color/scale transitions as well as other reduced effects.
- Restored the original GARBY red/rose Controls/Developer palette, retaining glass rims,
  stronger contrast and explicit enabled/disabled labels. No manufacturer/model branches.
- Virtual-clock/sharing and dock-projection regressions were added. Static, source-scope and
  contrast checks pass; Android compilation/tests/lint cannot start on this host because the
  Gradle distribution is uncached and downloads are denied. No new phone frame-rate result
  or APK is claimed. Windows project/SDK/build paths are unchanged. MCU upload: None for this
  app-only change; the earlier Executor/Pi arrival deployment requirement remains separate.

## Controls and Developer glass redesign — 2026-11-17

- Controls uses cyan and Developer uses violet over a navy glass backdrop, with separate
  section tiles, reflective rims, deeper surfaces, bright opaque text and clearer headings.
- Action buttons keep readable labels when disabled, with lock icons and the existing reason.
  Sensor gates explicitly show ON/OFF, with checkbox/radio semantics; sensor mode cards show
  CHECKS ON, READ ONLY, OFF or UNKNOWN. Speed chips wrap on narrow screens.
- The directional pad uses available width instead of fixed button widths. Stop/cancel actions
  remain red, separated from the cyan/violet selection colors. Press feedback is brief; the
  conservative profile retains its no-animation path. No live blur, shaders or new bitmaps.
- Existing action bindings, operator gates, confirmations, sensor mask and send arguments are
  retained. All styling is scoped to ControlsScreen.kt; other screens keep their design.
- Includes normal, Developer and enlarged-text Android Studio previews plus a labelled design
  reference. Static/scope/contrast checks passed; full Android compile/lint could not start
  because this host cannot download uncached Gradle. Device appearance remains unverified.
  Windows directory/SDK/build paths are unchanged. MCU upload: None for this UI-only task.

## Operator ViewModel compilation correction — 2026-11-17

- Both lifecycle observers use Unit block bodies, preventing a last `launch` from becoming
  the function's Job return value. Flow collection imports and callback types are explicit.
- The map-session helper now lives in the existing `realtime/OperatorDb.kt`; the separate
  `MapSession.kt` is removed. The same database file supplies `mapTimestamp`, an ordinary
  three-argument `send`, and the five-argument configured developer `send`.
- Update `OperatorViewModel.kt` and `OperatorDb.kt` together. The static checker detects old
  companion files, absent map APIs and duplicate map-session definitions. A JVM API contract
  test checks the actual observer return signatures and the consumer method references.
- Static checks and negative source-contract checks passed. Gradle Kotlin compilation, JVM
  tests and lint could not start on this host because Gradle is not cached and network sockets
  are denied. Windows folder, SDK and build paths are unchanged. This app-only follow-up
  requires no MCU upload; the previous Executor arrival change remains a separate requirement.

## Compact map, Activity controls and route arrivals — 2026-11-17

- Map display capped at 320 dp; 2/4/8 m ranges and scan detail retained. Scan geometry is cached.
  After 10 s without a new usable scan, the full frame listener detaches, decoded scan and
  drawing data are released, and the loader stops. A scalar timestamp listener and the small
  publication lease allow automatic wake on fresh data. Leaving Map clears the scan immediately.
- Removed the floating Home return dock. Send back to base is an inline card in Activity,
  with the existing confirmation, readiness checks and correlated return progress.
- Phone emergency stop requires an online phone/cloud, a fresh Pi mirror, BLE connection and
  fresh MCU support. It can still preempt a pending action once those conditions hold.
- Displays completed outbound arrival at point B/disposal area and return arrival at point A/
  station from Pi status. Generic IDLE no longer claims station arrival. Activity retains the
  last completed arrival independently of current travel/unknown status.
- Windows local.properties, SDK/build paths, settings and the project folder are unchanged.
  Source/static checks are recorded in docs/verification/2026-11-17-map-route/. Gradle unit
  tests, Kotlin compilation and lint could not start: no cached Gradle distribution and this
  host denies network sockets. No APK was built or published for these changes.

## Phone control and the LiDAR map — 2026-11-15

- **Bottom navigation:** Home, Map, Controls, Activity, with an emergency stop button above the
  tabs on every screen. Screen changes slide the way the bar moves and settle with a spring;
  cards show moving glass skeletons until their data arrives; the map has a radar-sweep loader.
  All motion is off on the conservative performance profile.
- **Controls:** Release stop, Continue run, Reverse to start, obstacle sonar, front/rear LiDAR
  read-only and restart, enabled from the Pi's confirmed state and sent through the Pi's own
  gate. Needs robot software `PHONE-20261114` and controller firmware `REVERSE-20261114` for
  Reverse.
- **Map:** the Pi's LiDAR frame with likely people (red), moving objects (amber) and objects
  between the walls (orange). Published by the Pi only while the tab is open.
- **Operator list:** only listed phones may send requests or open the map lease. A phone that is
  not listed is told so on Controls and on Map, and Controls shows its ID for the list.
- **Robot state:** "Driving back to the start" for the new reversing state.
- **Build:** a GitHub Actions workflow on `main` runs the static checker, the unit tests and
  lint, and builds the release APK signed with the app's persistent release key (alias
  `garby-release`, certificate SHA-256 `753c3352…f818e5d7`). It fails rather than sign with any other key. That
  key is new: the first APK signed with it does not install over the earlier
  development-signed APK, so uninstall the old app once; later releases update in place.
- Version code 7, "Most Latest · Phone Control". Not yet run on a phone against the robot.

## GarbyMostLatest-Test2 — 2026-11-14

- Integrates the confirmed manual-disposal feature below. A late matching cloud report now
  replaces a local timeout notice; a callback arriving before the timeout result cannot have
  its accepted/rejected outcome hidden. Another request cannot resolve this request's warning.
- Android: 64 passing unit tests, lint with no issues, optimized development-signed APK and
  unsigned release APK built on Windows. Physical phone performance was not retested.
- The mobile repository contains Android source and app evidence only. Its single
  **Most Latest** release distributes only `GarbyMobileApp.apk`. Robot source and the
  preserved Test1/Test2 ZIPs remain in the separate
  [Garby repository](https://github.com/YAKITORIHOSHI/Garby).
- [Review, exact changes and verification limits](docs/2026-11-14-integration-review.md).

## Most Latest · Manual Disposal (versionCode 6)

2026-11-13 — Confirmed manual disposal for end-of-school collection.

- Dashboard button and confirmation send an idle GARBY to the collection point before
  bin/gas/load thresholds are met. Obstacles, heading and emergency stop still gate motion.
- Transactional, expiring requests cannot replace unresolved requests; sent and controller
  acceptance are separate. Unconfirmed delivery never shows as success or auto-resends.
- Reuses existing reduced effects, lazy dashboard, bounded background dispatcher and
  lifecycle-owned listeners. No new dependency, image, animation, phone polling or thread pool.
- Source static checks run in the coordinated workspace. Android tests, lint and assembly now
  pass on Windows; low-end phone performance remains unmeasured for this feature. Matching Pi/MCU deployment
  and an explicit disposal Firebase rule are required.

## Most Latest

2026-11-14 — Dashboard categories, indicators and fullscreen experience.

- Android's status and navigation bars are hidden on all app screens and confirmation
  dialogs. Swipe from an edge to reveal system controls temporarily; immersive mode is
  restored when the app or dialog regains focus. Cutout padding remains respected.
- Replaced the padded bitmap launcher foreground with a centered vector traced from the
  official GARBY wordmark and cart. Round, rounded-square and themed icons share the same
  recognizable mark inside Android's safe area, without the print-only ring and tiny tagline.
- Bin, Air and System now have inset category dividers with distinct icons, subtle accent
  rules, concise descriptions and summaries of the readings below them.
- Live counts, gas bands, dispatch weight and system issues use words and icons as well as
  colour. Missing, invalid, stale or disconnected telemetry cannot produce an all-clear.
- Metric cards give their status a separate row so longer labels fit narrow cards. Stale
  sensors use neutral icon accents and a clock indicator. System tiles use status symbols.
- Larger system text selects fewer grid columns, metric cards share a consistent minimum
  height, and explanatory update text wraps instead of being cut off.
- Status capsules use quieter borders, tinted text and static dot halos. Category titles
  remain accessible headings, and their status wraps when space or font size requires it.
- The app's displayed version name and this release title are **Most Latest**. Android keeps
  a numeric build code internally for upgrade ordering.
- Audited Firebase subscriptions and background work. Return-state calculations and server
  response handling now use the existing bounded background dispatcher; saved request state
  stays on the main thread. Database paths, readiness gates and robot commands are unchanged.
- Verification: 53 unit tests, lint with no issues, static checks and debug/release/optimized
  builds. Headless Compose layouts cover 320–400 dp widths and text scales up to 200%.
- Installed and checked the exact optimized APK on the authorized test phone. In a fixed
  scroll comparison against its debug installation, janky frames fell from 57.1% to 20.0%,
  P90 frame time from 81 to 36 ms, and PSS from 153.3 to 61.1 MiB. This includes the build-type
  change; some jank remains and only one phone was measured. Fullscreen/dialog/resume and
  blocked return-screen navigation passed without sending a robot command.
- **MCU upload: None; Pi deployment: None.** Only the Android app changes.

Fullscreen, icon and runtime implementation/verification are recorded in
[the fullscreen report](docs/2026-11-14-fullscreen.md).

## 2026-11-14 Device-wide rendering and memory performance (2.0.1)

- Removed live blur/Haze layers and continuous decorative animations on every device, including
  mid-range phones. Smoked glass, readable status words and all controls remain. Short finite
  transitions remain on capable devices.
- Capacity-based profiles use RAM, heap class and CPU count only, with smaller images, immediate
  navigation/gauges and fewer glows/shadows on constrained devices. No brand/model special cases.
- Reuses one bounded coroutine dispatcher view (one background CPU task at a time on reduced
  devices, two otherwise), without adding custom executors or changing Firebase's worker pools.
- Snapshot bursts conflate before decoding; unchanged telemetry is suppressed. Connection and
  robot-status listeners are shared between the dashboard and return workflow, with replay
  cleared after the last observer leaves and errors delivered to every observer.
- Background image decoding, sampled artwork and a byte-limited cache reduce main-thread work
  and bitmap memory. Memory-trim callbacks drop cached off-screen artwork safely.
- Added a development-key-signed `benchmark` build with release optimizations for phone checks.
  Production release signing stays external. Readiness, freshness and robot protocols are unchanged.
- After installation on the connected test phone, sampled median scrolling frame time changed
  from 300 ms to 26 ms, and process PSS from 200.6 MiB to 58.5 MiB. This includes a debug-to-optimized
  build change; some jank remains and other physical devices were not measured. All 43 unit tests,
  lint, static checks and APK builds passed. Details:
  [performance report](docs/2026-11-14-low-end-performance.md).
  **MCU upload: None; Pi deployment: None.**

## 2026-11-13 Glass redesign, current robot protocol, toolchain update (2.0.0)

Current behaviour is described in [SYSTEM_ARCHITECTURE.md](SYSTEM_ARCHITECTURE.md).

- Redesigned in glassmorphism (Haze 2.1 backdrop blur on Android 12+, opaque smoked glass
  below): start, dashboard and return screens; floating glass top bar and dock.
- Shows the robot state the Pi publishes (idle, outbound, at the collection point, returning,
  route fault, controllers unknown) with a route track, and heartbeat-based presence that turns
  "Last known" after 90 s. Previously the online label could stay ONLINE after the Pi went silent.
- Bin and gas cards use the executor's thresholds (4 kg load trigger; MQ135 four bands; the gas
  danger rule). The old 0.7/1.0 kg and single 400/700 ppm bands were out of date.
- Return: readiness checklist; the server status and command are re-read immediately before the
  write; the Pi's ACK, completion and failure reason are shown; the request survives leaving the
  screen or the app. The screen no longer locks the operator in for 15 minutes.
- Fixed: bin distance above 300 cm displayed as 300; malformed boolean/string fields failed a
  whole stream; launch FCM write before sign-in; white window flash; navigation bar force-hidden;
  notification small icon rendered as a white disc; logo/backgrounds density-scaled to ~80 MB;
  device-to-device transfer of the anonymous session on Android 12+.
- FCM moved from deprecated registration tokens to Firebase Installation IDs
  (`devices/<id>/fcmInstallationId`).
- Toolchain: AGP 9.5.1, Gradle 9.9.1 (checksum-pinned), Kotlin 2.4.21, Compose BOM 2026.09.00,
  Firebase BoM 35.2.0, navigation 2.10.2, compileSdk 37.2, targetSdk 37. Unused WorkManager
  removed; adaptive launcher icon added.
- Cleanup (2026-11-14): new [README.md](README.md); Firebase note rewritten with the app's
  read/write paths; launcher label "GARBY". Removed the Pi compatibility launcher
  (`final_w_serial.py`; run `RasPi/final_w_serial.py`), a May Gradle debug log, template-only
  `proguard-rules.pro` and example tests, and stale `.kotlin/`, `build/` and Gradle 9.6.1
  caches. Older audit, validation and startup-plan reports moved to `docs/history/`.

## 2026-10-31 Firebase client configuration review

- Synced `app/google-services.json` from `RasPi/Firebase/google-services.json`.
  Both files currently match byte-for-byte and register `com.thesis.garby`.
- Kept the existing anonymous-authentication flow. The provided Admin SDK
  private key and plaintext account password were not copied into Android.
- See [Firebase configuration](FIREBASE_CONFIGURATION.md) for the project and
  database consistency checks and credential handling.

## 2026-10-02 coordinated repair

See [release notes](../RELEASE_NOTES.md) and [current architecture](../SYSTEM_ARCHITECTURE.md).
Return uses exact server-issued IDs and actual MCU ACK/DONE/FAILED, fresh live
readiness gates, and a 15-minute completion window. The obsolete APP flag is no
longer written with commands. Historical sections below describe earlier releases.

## 2026-08-11 deployed-database integration

- Mapped each dashboard metric to the exact legacy path in the supplied
  `GARBY-DATABASE.json`, while retaining the newer `/devices/{id}/sensors/...`
  path as the preferred rolling-upgrade source.
- Replaced five whole-database sensor subscriptions with narrow listeners for
  only the relevant device and legacy sensor nodes.
- Narrowed robot-status, reset-status, and return-readiness listeners as well,
  so sensor writes no longer resend/reparse the entire RTDB tree in unrelated
  app streams.
- Removed ambiguous numeric-child guessing that could mistake `updatedAt` for
  a sensor value; deployed value-field names are now explicit and tested.
- Made the structured reset command and `/APP/isReadyToReset` compatibility
  flag one atomic multi-location write.
- Fixed a reset race where `APP/isReadyToReset = false` could incorrectly turn
  a fresh structured `pending`/`ack` command into a displayed completion.
- Batched the three FCM-token compatibility writes and stopped logging the
  registration token value.
- Added an optional system-health line for Pi temperature/throttling and
  BLE/LiDAR/sensor-board connectivity; older database snapshots remain fully
  compatible because absent fields are hidden.
- Added schema and reset-compatibility unit tests.

## Security

- Removed embedded Firebase login credential.
- Removed legacy Basic-Auth direct-Pi client and trust-all TLS/hostname bypass.
- Disabled app backup and cleartext traffic.
- Removed unnecessary network-state mutation permission.
- Authentication uses Firebase anonymous auth with no embedded password or
  service credential; Firebase SDK owns token refresh. Anonymous auth must be
  enabled for this Firebase project, and RTDB rules must still restrict writes
  to authenticated clients and the intended reset paths.

## Reset/control safety

- Added explicit confirmation dialog.
- Added `ResetViewModel` so reset state survives recomposition/configuration.
- Requires authenticated UID, validated Android internet, and Firebase connected state before send.
- Disabled Firebase disk persistence to avoid persisted control-write replay.
- Purges outstanding writes around failed reset transmission.
- Correlates completion with a newer request marker and requester identity.
- Unknown/timeout status is presented as unknown; the app never claims completion without matching `done`.

## Monitoring correctness

- Missing sensor values no longer default to zero.
- Added finite-value and timestamp validation.
- Added periodic stale detection.
- Added explicit robot online/offline/stale status separate from Firebase cloud connection.
- Battery `null` is no longer displayed as `0%`.

## Reliability/performance

- Replaced singleton Firebase listener lifecycle with collector-owned callback Flows.
- Retry only transient RTDB failures with bounded exponential backoff/jitter.
- Conflated latest-value monitoring streams.
- Removed leaked process coroutine scope from network monitor.
- Removed dead unbounded thread pools and double gauge animation.
- Pruned unused libraries/plugins.
- Enabled release minification/resource shrinking.
- Reduced font and drawable payload substantially.
- Debug unit tests, Android lint, debug assembly, and R8 release assembly all
  pass in the current workspace.

## Compatibility note

Reset field names/status strings are unchanged. `requestedBy` now contains the authenticated Firebase UID instead of the previous constant Android label. Verify the Raspberry Pi does not require an exact literal value.

## Deployment order

1. Rotate any credential that was exposed by an older application build.
2. Enable Firebase anonymous auth and verify RTDB rules.
3. Confirm Pi compatibility with UID-valued `requestedBy`.
4. Build/test the Android app with the real Android SDK/Gradle environment.
5. Run wheels-lifted reset/STOP integration tests.
6. Sign and deploy the mobile app only after those checks pass.
