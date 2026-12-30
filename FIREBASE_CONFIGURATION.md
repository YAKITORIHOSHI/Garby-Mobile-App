# Android Firebase configuration

Updated 2026-11-14.

## Client configuration

`app/google-services.json` registers package `com.thesis.garby` in project `garby-thesis`.
The database URL must agree with `realtime/Constants.kt` and the independently deployed
backend. Backend implementation and optional cross-repository contract checks belong to
[Garby](https://github.com/YAKITORIHOSHI/Garby), not this Android repository.

## Credential boundaries

- The app signs in with Firebase **anonymous authentication** (`firestore/AuthViewModel.kt`). It
  contains no password and no service-account key.
- Backend Admin credentials belong only on the robot's supervisor and must never enter the
  Android repository or APK.
- `google-services.json` is client configuration, not an Admin credential. Access control comes
  from Authentication settings, database rules and any API-key restrictions.

## What the app reads

| Path | Use |
| --- | --- |
| `.info/connected`, `.info/serverTimeOffset` | Cloud connection; server clock for return ages |
| `devices/garby-bin-01/status` | Heartbeat `lastSeen`, `robotState`, `isReadyToReturn`, BLE/LiDAR/sensor links, CPU temperature, throttle flags |
| `RASPI/STATES` | Legacy fallback for the heartbeat and ready flag |
| `devices/garby-bin-01/sensors/{level,weight,mq135,mq137,mq4}` | Readings with `updatedAt` |
| `RASPI/VALUES/...` | Legacy sensor paths, read only while a device record is absent |
| `devices/garby-bin-01/commands/reset` | The latest return request and the Pi's outcome |
| `devices/garby-bin-01/commands/dispose` | Latest manual-disposal request and matching executor acceptance/rejection |
| `devices/garby-bin-01/operator` | The Pi's mirror of its Controls tab: confirmed stop state, what is allowed, sonar, read-only, hold reason, route step, `updatedAt` |
| `devices/garby-bin-01/commands/operator` | The latest operator request and the Pi's outcome (`claimed`, `accepted`, `failed`, `unconfirmed`, `reason`) |
| `devices/garby-bin-01/map/frame` | One LiDAR frame (360 distances, markers, zones), only while a phone holds the map lease |
| `devices/garby-bin-01/map/frontRange` | Stationary VL53L1X sweep for the current lease, with version, session ID, newest bin, report time and `[bin, mm, ageMs]` rows. The optional `profile` object supplies `at`, `bin` and `p` for the 4° readings. |
| `devices/garby-bin-01/map/frame/frontRange` | Route and idle optical overlay inside the leased LiDAR frame. The optional `p` list gives 15 millimetre values from −70° to +70° in 10° steps alongside the seven-value `mm` field. Zero means no return and −1 means unknown. |
| `devices/garby-bin-01/operator/route` | Where GARBY is and which route may start (robot software `JANITOR-20261119`): `place` (`POINT_A` Base, `POINT_B` Collection area, `IN_TRANSIT`, `UNKNOWN`), `placeName`, `placeSource`, `placeAt`, `canGo`/`goBlocked`, `canReturn`/`returnBlocked`, `canSetPlace`/`setPlaceBlocked`. Request gating only; absent on older robot software |
| `devices/garby-bin-01/operator/parts` | The parts on the Status tab: `pi/{lidar,sensors}`, `mcu/{link,sim,mpu,motors,loadCell}`, each `{state: ok\|caution\|fault\|unknown, detail}` (robot software `STATUS-20261119`) |
| `devices/garby-bin-01/operator/{trip,automation,launcher}` | The running trip (`position` 0-999 and, since robot software `SIDETILT-20261224`, `stepsCm`, the length of each route step), why a full bin does or does not start a trip (`alarm`, `waiting`, `scale`), and what the Pi can restart with each controller's firmware (`launcher.boards`) |
| `devices/garby-bin-01/logs/lines/0..199` | The Pi's newest log lines `{seq, level: I\|W\|E, text}`, only while a phone holds the log lease |

The bin distance record at `sensors/level` may include `noEchoAt`. A value of
`999` with a fresh `updatedAt` that matches `noEchoAt` is an explicit **No echo**
report. Measured distances display in centimetres on a 100 cm bar. Older Pi
records without `noEchoAt` continue to display measured distances and **No data**.

## What the app writes

| Path | When |
| --- | --- |
| `devices/garby-bin-01/commands/reset/{requestedAt, requestedBy, status, ackAt, doneAt, failedAt, reason}` | One operator-confirmed return: server-timestamp `requestedAt`, the operator's anonymous UID, `pending`, prior outcome fields cleared |
| `devices/garby-bin-01/commands/dispose` | One confirmed transaction: `version: 1`, random 32-hex `requestId`, server `requestedAt`, authenticated UID `requestedBy`, `status: pending`; refuses replacing unresolved requests |
| `devices/garby-bin-01/commands/operator` | One operator action in a transaction: `version: 1`, random 32-hex `requestId`, server `requestedAt`, `requestedBy`, `action`, `status: pending`. It never replaces a request the Pi is still handling, except with an emergency stop |
| `devices/garby-bin-01/commands/map` | `{leaseAt: server time, by: uid}` every 20 s while the Map tab is open |
| `devices/garby-bin-01/commands/frontRangeMap` | `{id, by, expiresAt}` for a stationary sweep in Developer. The app renews its 3.5 s lease while the test is active |
| `devices/garby-bin-01/commands/logs` | `{leaseAt: server time, by: uid}` every 20 s while Developer → Logs is open |
| `devices/garby-bin-01/fcmInstallationId`, `fcmInstallationIdUpdatedAt` | After sign-in: the Firebase Installation ID used by FCM |

The app no longer writes `APP/fcmToken`, `devices/<id>/fcmToken` or `RASPI/fcmToken` (FCM
registration tokens are deprecated), and no longer reads `APP/isReadyToReset`. The Pi writes
everything else with the Admin SDK, which bypasses database rules.

## Database rules

The deployed rules are not in this repository and have not been verified. They should allow
authenticated reads and only the writes above, and should make the return command a fresh,
self-attributed pending request. A starting point, **not tested against the live project**:

```json
{
  "rules": {
    ".read": "auth != null",
    "devices": {
      "$device": {
        "commands": {
          "reset": {
            ".write": "auth != null && newData.child('requestedBy').val() === auth.uid && newData.child('status').val() === 'pending' && newData.child('requestedAt').val() === now"
          }
        },
        "fcmInstallationId": { ".write": "auth != null && newData.isString()" },
        "fcmInstallationIdUpdatedAt": { ".write": "auth != null" }
      }
    }
  }
}
```

Test any rule change with the Firebase emulator or the Rules Playground before deploying: a rule
that rejects the return write shows in the app as "Delivery not confirmed" or "Nothing was sent".

## Manual disposal rules preparation — 2026-11-13

The new path needs an explicit rule when your existing rules only allow `commands/reset`.
[`firebase/manual-disposal.rules.example.json`](firebase/manual-disposal.rules.example.json)
is a **disposal-only merge example**, not a replacement for the project's full rules. It retains
the app's existing authenticated-operator model, requires a new random identity and a fresh
server timestamp, blocks replacement of pending/dispatching requests, and only lets clients
write the five request fields with status `pending`. The Pi Admin SDK alone records
`dispatching`, controller identity, claim time and the terminal result. Parent rules must not
already grant broader writes, because a child rule cannot revoke such permission.

The example has been JSON-checked only; its Firebase rule semantics, deployed permissions and
multi-client transactions require Emulator/Rules Playground acceptance before deployment.
Test: authenticated valid request allowed; unauthenticated, reused identity, old timestamp,
extra claim/result fields, invented accepted status, and replacing unresolved requests denied.
Test a normal request after each terminal result (accepted/failed/unconfirmed) as well.
No live rules or database records were changed by this task.

Status now includes `manualDisposalReady` and `manualDisposalUpdatedAt`, written by the Pi from
fresh executor eligibility. The app requires explicit IDLE and expires eligibility after
15 seconds. Bin/gas/load readings are not prerequisites. The Pi rejects pending requests
over 30 seconds old or more than 5 seconds in the future and claims each one before queuing
one START. A restart only queries the controller ID recorded in the claim. A matching MCU
ACK means `accepted`, not arrival; after 15 seconds without confirmation the claim becomes
`unconfirmed`. Return requests retain their separate path and behavior.

## Logs lease — 2026-11-19

`commands/logs` follows the map lease's rule (operators only, `leaseAt` = server `now`, `by` =
caller). `logs` is read-only and readable by operators only: the log can name ports, Bluetooth
addresses and request IDs. Publish the updated example rules before using Developer → Logs; until
then the lease is refused and the tab says this phone is not an operator.

## Optical range sweep — 2026-11-30

Merge the `commands/frontRangeMap` and `map/frontRange` rules into the deployed rules. An
operator can start when the previous lease has expired, extend that operator's own active
session and remove it when finished. The Pi writes the read-only sweep frames. Verify that
the parent paths enforce the intended restrictions. [Rules example](firebase/manual-disposal.rules.example.json)

## Operator control rules — 2026-11-15

Sign-in is anonymous, and the APK is public. Without an allow-list anyone who installs the app
could stop, release or restart the robot. `firebase/manual-disposal.rules.example.json` therefore
allows writes to `commands/operator` and `commands/map` only when
`operators/<uid>` is `true`, validates every field of a request (the action must be one of the
34 the Pi knows, `requestedAt` must be the server's `now`, `requestedBy` must be the
caller), makes `operator` and `map/frame` read-only for clients, and lets a phone read only its
own entry under `operators`.

2026-11-18: the action list adds sides read-only and the Developer actions (`DEV_TEST_*`,
`DEV_CANCEL`, `DEV_RUN_*`, `DEV_HOLD_*`) and optional fields: `sensors` (0..7, bench tests
only), `fast` (boolean, nudges only) and, for `DEV_RUN_START` only, `program` (up to 20 entries,
each from 1 to 650,000 steps), `speed` (2351..10000) and `accel` (100..8500). Any other field is still
refused, which is why the app sends each only with its action. If the earlier eleven-action rules are published,
publish this file again or side read-only and every Developer control are refused. The status
mirror `operator` also carries `developerMessage`, `developerBlocked` and `developerRun`
(written by the Pi; read-only for phones).

Hold-to-drive uses `commands/nudge`. The authorized phone starts one session with its selected
direction and speed, then extends a 1.5-second absolute expiry while the arrow is held. The
rules constrain expiry, keep the session identity and settings fixed, and let the owner clear
the lease. Publish the updated example rules alongside the matching Pi and controller sources.

2026-11-18: two more actions, `PI_REBOOT` and `PI_SHUTDOWN` (no extra fields),
and two more mirror fields written by the Pi: `canPowerPi` and `launcher.bootStart`. Publish
this file again, or **Turn GARBY off**, **Restart GARBY** and the Developer tab's Reboot / Shut down
Raspberry Pi are refused as "not on
GARBY's operator list"; the rest of the app keeps working.

To add a phone: open its **Developer** tab (developer password), read "This phone's ID" at the bottom of
**Live**, and add
`operators/<that id>: true` in the Firebase console. An anonymous account's ID changes when the
app is uninstalled or its data is cleared, so it then has to be added again. Signing out keeps it since
version code 10.

These rules were prepared and JSON-checked here. They were **not deployed or tested against the
live database**. Manual disposal and the return request keep their existing rules, which accept
any signed-in account.


## Route endpoint reports — 2026-11-17

The Pi writes these fields under `devices/garby-bin-01/status`; the app only reads them:

| Field | Meaning |
| --- | --- |
| `location` | `POINT_B` after completed outbound, `POINT_A` after explicit completed return, `IN_TRANSIT` during motion, otherwise `UNKNOWN` when unconfirmed |
| `isAtStation` | True only for current `POINT_A`; generic IDLE is insufficient |
| `locationUpdatedAt` | Epoch milliseconds when the current location report changed |
| `lastArrival` | `{point, name, confirmedAt, source}` for the last completed route endpoint; retained during travel/unknown state |

The existing read permission for the status subtree covers these fields. No new client write
permission is needed. Neither these fields nor a return-request acknowledgement grant motion.
The phone stop is enabled only with fresh Pi/MCU status and the phone/cloud connection up.

## Place-aware Go and Return, Developer place and route tests — 2026-11-19 evening

`commands/operator` accepts four more actions: `DEV_PLACE_BASE`, `DEV_PLACE_COLLECTION` (set
the Pi's remembered place; nothing moves) and `DEV_ROUTE_TO_COLLECTION`, `DEV_ROUTE_TO_BASE`
(the Pi sets the start place and runs that route through its ordinary start). Publish the
updated `firebase/manual-disposal.rules.example.json`, or those requests are rejected by the
rules. The return request (`commands/reset`) is unchanged; the Pi now also takes it from an idle
robot at the remembered Collection area and refuses it elsewhere with `already_at_base`,
`stopped_on_the_way`, `place_unknown` or `robot_not_ready`. A refused Go (`commands/dispose`)
names `at_collection_area`, `stopped_on_the_way` or `place_unknown`.
