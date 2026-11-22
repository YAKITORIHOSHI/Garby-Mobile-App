package com.thesis.garby

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thesis.garby.performance.LocalPerformanceProfile
import com.thesis.garby.realtime.DeveloperRun
import com.thesis.garby.realtime.OperatorAction
import com.thesis.garby.realtime.RobotLocation
import com.thesis.garby.realtime.OperatorStatus
import com.thesis.garby.realtime.RunDraftCheck
import com.thesis.garby.realtime.RunDraftRow
import com.thesis.garby.realtime.RunLimits
import com.thesis.garby.realtime.RunPlace
import com.thesis.garby.realtime.RunProgram
import com.thesis.garby.realtime.RunStep
import com.thesis.garby.realtime.checkRunDraft
import com.thesis.garby.realtime.decodeRunDraft
import com.thesis.garby.realtime.encodeRunDraft
import com.thesis.garby.realtime.isFresh
import com.thesis.garby.realtime.markerSummary
import com.thesis.garby.realtime.operatorBlockReason
import com.thesis.garby.realtime.operatorOutcomeText
import com.thesis.garby.realtime.requestFields
import com.thesis.garby.realtime.runStartLimitsBlock
import com.thesis.garby.ui.glass.Backdrop
import com.thesis.garby.ui.glass.GlassButtonStyle
import com.thesis.garby.ui.glass.GlassDialog
import com.thesis.garby.ui.glass.GlassIconButton
import com.thesis.garby.ui.glass.GlassPanel
import com.thesis.garby.ui.glass.GlassScaffold
import com.thesis.garby.ui.glass.GlassShapes
import com.thesis.garby.ui.glass.GlassTier
import com.thesis.garby.ui.glass.GlassTopBar
import com.thesis.garby.ui.glass.IconOrb
import com.thesis.garby.ui.glass.glassInsetFill
import com.thesis.garby.ui.glass.glassSelectionFill
import com.thesis.garby.ui.glass.glassSurface
import com.thesis.garby.ui.glass.glassTab
import com.thesis.garby.ui.glass.glassTabRail
import com.thesis.garby.ui.glass.RevealWhenLoaded
import com.thesis.garby.ui.glass.SkeletonCard
import com.thesis.garby.ui.glass.widthCap
import com.thesis.garby.ui.GarbyGuideSheet
import com.thesis.garby.ui.theme.GarbyColors
import com.thesis.garby.ui.theme.GarbyTheme

/**
 * Three sections for robot controls: Standard Operational Controls, Developer Bench Tests, and
 * Danger (owner, 2026-11-18): shutting down or restarting GARBY's computers.
 */
private enum class ControlsSection(val label: String, val accent: Color, val icon: ImageVector) {
    Control("Controls", GarbyColors.EmberGlow, Icons.Rounded.Tune),
    Developer("Developer", GarbyColors.Rose, Icons.Rounded.Build),
    Danger("Danger", GarbyColors.Caution, Icons.Rounded.Warning)
}

/** Opaque text and substantial glass fills keep controls legible over either backdrop glow. */
private object ControlGlass {
    val ButtonTop = Color(0xFF513641)
    val ButtonBottom = Color(0xFF30222C)
    val Text = Color(0xFFF8FAFC)
    val Secondary = Color(0xFFF1D8DE)
    val Muted = Color(0xFFD8BAC2)
    val OnAccent = GarbyColors.Night
    val DisabledText = Color(0xFFB9A3AA)
    val Enabled = GarbyColors.Ok
    val Attention = GarbyColors.Caution
    val Stop = GarbyColors.Crimson
}

private val LocalControlsSection = staticCompositionLocalOf { ControlsSection.Control }

/** What the operator is asked before an action that lets the robot move or restarts it. */
private data class Confirmation(val title: String, val body: String, val confirm: String)

/** The developer sensor selection, as the Pi's Developer window names it. */
private val SENSOR_GATES = listOf(1 to "LiDAR", 2 to "Gyro (MPU)", 4 to "Sonar")

/**
 * The question before an action that moves GARBY, restarts it or weakens a check: the same
 * questions as the Pi's own windows, with the current sensor selection and RunStart place.
 */
private fun confirmationFor(
    action: OperatorAction,
    sensorMask: Int,
    status: OperatorStatus?,
    runProgram: RunProgram? = null
): Confirmation? =
    when (action) {
        OperatorAction.Release -> Confirmation(
            "Release the stop?",
            "The stopped route ends. GARBY stays at idle and needs a new deliberate start.",
            "Release"
        )
        OperatorAction.Continue -> Confirmation(
            "Continue run?",
            "Release the emergency stop and let GARBY finish the stopped route from where it stopped.\n\n" +
                "Only continue if GARBY has not been moved by hand. Obstacle detection, the heading " +
                "check and the emergency stop remain active.",
            "Continue"
        )
        OperatorAction.Reverse -> Confirmation(
            "Reverse to start?",
            "Release the emergency stop and let GARBY drive back to where this route started. It turns " +
                "around, drives forward along the way it came and faces its starting direction again.\n\n" +
                "Only do this if GARBY has not been moved by hand. It returns only as exactly as its " +
                "wheels repeat their steps. Obstacle detection, the heading check and the emergency " +
                "stop remain active.",
            "Reverse"
        )
        OperatorAction.Reboot -> Confirmation(
            "Restart GARBY?",
            "Restarts the Raspberry Pi, the BLE bridge and the motor controller. The emergency stop " +
                "stays latched; afterwards release it and start again. This app loses GARBY for about a " +
                "minute. The separate bin/gas sensor board is not restarted.\n\n${comesBack(status)}",
            "Restart"
        )
        OperatorAction.PiReboot -> Confirmation(
            "Reboot the Raspberry Pi?",
            "Runs sudo systemctl reboot on GARBY's Pi. The robot software stops and this app loses " +
                "GARBY for about a minute. The emergency stop stays latched; afterwards release it and " +
                "start again. The motor controllers and the bin sensor board keep running; Restart Pi " +
                "and controllers restarts them too.\n\n${comesBack(status)}",
            "Reboot"
        )
        OperatorAction.PiShutdown -> Confirmation(
            "Shut down the Raspberry Pi?",
            "Runs sudo systemctl poweroff on GARBY's Pi. The robot software stops and this app loses " +
                "GARBY until the Pi is switched on again: switch the robot's power off and on. The " +
                "emergency stop stays latched.\n\nWait about 20 seconds before switching the power " +
                "off. The motor controllers and the bin sensor board stay powered until then.",
            "Shut down"
        )
        OperatorAction.SonarOff -> Confirmation(
            "Disable the obstacle sonar?",
            "The low front sonar is the only sensor that sees chair legs, boxes and feet. With it off, " +
                "GARBY relies on the LiDAR at chest height. The servo stays at its default view.",
            "Disable"
        )
        OperatorAction.FrontReadOnlyOn, OperatorAction.BackReadOnlyOn -> Confirmation(
            "Set these LiDAR checks to read-only?",
            "The distances are still shown, but they no longer stop GARBY in that direction. Side " +
                "clearance, missing scans and the emergency stop still do. It is switched back on when " +
                "the robot software restarts.\n\n$READ_ONLY_ROUTE_NOTE",
            "Set read-only"
        )
        OperatorAction.SideReadOnlyOn -> Confirmation(
            "Set side LiDAR checks to read-only?",
            "The distances are still shown, but they no longer stop GARBY beside its body. Front and rear " +
                "clearance, the spin check, missing scans and the emergency stop still do. It is " +
                "switched back on when the robot software restarts.\n\n$READ_ONLY_ROUTE_NOTE",
            "Set read-only"
        )
        // "Where GARBY is" and the A <-> B route tests (owner, 2026-11-19 evening).
        OperatorAction.DevPlaceBase -> Confirmation(
            "GARBY is at the Base?",
            "Sets where GARBY is to the Base. Do this only when it really stands parked at the Base, " +
                "for example after it was carried there. Nothing moves. Go to the Collection area is " +
                "offered from there.",
            "Set to Base"
        )
        OperatorAction.DevPlaceCollection -> Confirmation(
            "GARBY is at the Collection area?",
            "Sets where GARBY is to the Collection area. Do this only when it really stands parked " +
                "there. Nothing moves. Return to Base is offered from there.",
            "Set to Collection area"
        )
        OperatorAction.DevRouteToCollection -> Confirmation(
            "Test Base → Collection area?",
            "GARBY will drive by itself from the Base to the Collection area. Make sure it is really " +
                "parked at the Base and the way is clear. The place is set to the Base first. Every " +
                "obstacle check and the emergency stop work as on a normal trip.",
            "Start the test"
        )
        OperatorAction.DevRouteToBase -> Confirmation(
            "Test Collection area → Base?",
            "GARBY will drive by itself from the Collection area to the Base. Make sure it is really " +
                "parked at the Collection area and the way is clear. The place is set to the Collection " +
                "area first. Every obstacle check and the emergency stop work as on a normal trip.",
            "Start the test"
        )
        OperatorAction.DevRunStart -> runProgram?.let { program ->
            Confirmation(
                "Start this list?",
                program.steps.mapIndexed { index, step -> "${index + 1}. ${step.name} ${step.steps} steps" }
                    .joinToString("\n") +
                    "\n\nMax speed ${program.speed} steps/s, acceleration ${program.accel} steps/s².\n\n" +
                    "No LiDAR, sonar or gyro checks: GARBY drives exactly these steps. Keep its way " +
                    "clear. EMERGENCY STOP stops it at once.",
                "Start run"
            )
        }
        OperatorAction.DevRunContinue, OperatorAction.DevRunUndo -> runConfirmation(action, status)
        OperatorAction.DevRunClear -> Confirmation(
            "Discard the saved list?",
            "GARBY forgets where the list stopped, so Continue run and Reverse to start are no longer " +
                "possible for it. Nothing moves.",
            "Discard"
        )
        // Check sensors does not move; the Pi's window asks nothing for it either.
        OperatorAction.DevTestSensors -> null
        else -> if (action.isBenchTest) benchTestConfirmation(action, sensorMask) else null
    }

/** After a Pi reboot: does the robot software start again by itself? */
private fun comesBack(status: OperatorStatus?): String = when (status?.bootStart) {
    true -> "The robot software starts again by itself when the Pi is back."
    false -> "The robot software does NOT start by itself: startup is not installed on the Pi " +
        "(sudo python3 RasPi/install_startup.py). Start it again over ssh."
    null -> "If startup is not installed on the Pi, start the robot software again over ssh."
}

private const val READ_ONLY_ROUTE_NOTE =
    "Changing it while a route runs stops GARBY until you choose Continue run, Reverse to start " +
        "or Release stop."

private fun benchTestConfirmation(action: OperatorAction, sensorMask: Int): Confirmation {
    val obeys = SENSOR_GATES.filter { (sensorMask and it.first) != 0 }.joinToString { it.second }
    val ignores = SENSOR_GATES.filter { (sensorMask and it.first) == 0 }.joinToString { it.second }
    val floor = if (action.isTurnTest) {
        "GARBY must be on the floor with both wheels touching the ground. Do not lift the motors or " +
            "wheels. The MPU detects the robot turning; spinning lifted wheels cannot show rotation.\n\n"
    } else ""
    return Confirmation(
        "Start this test?",
        "${action.label}\n\n${floor}Obeys: ${obeys.ifEmpty { "nothing" }}\n" +
            "Ignores: ${ignores.ifEmpty { "nothing" }}\n\nGARBY will move briefly. Keep hands clear of " +
            "the wheels. EMERGENCY STOP still works.",
        "Start test"
    )
}

private fun runConfirmation(action: OperatorAction, status: OperatorStatus?): Confirmation {
    val run = status?.developerRun
    val continuing = action == OperatorAction.DevRunContinue
    val where = run?.takeIf { it.steps.isNotEmpty() }?.let { " (step ${it.step + 1} of ${it.steps.size})" }.orEmpty()
    return Confirmation(
        if (continuing) "Continue run?" else "Reverse to start?",
        (if (continuing) "Finish the RunStart list from where it stopped" else
            "Drive the RunStart list back to where it started") + "$where." +
            (if (status?.emergencyStopped == true) "\n\nThis releases the emergency stop." else "") +
            "\n\nNo LiDAR, sonar or gyro checks: GARBY drives exactly these steps, so keep its way " +
            "clear. EMERGENCY STOP stops it at once.",
        if (continuing) "Continue" else "Reverse"
    )
}

/**
 * The Controls screen divided into three sections:
 * - Controls: Operation, stop recovery, obstacle sensing (front/side/rear/sonar), system details.
 * - Developer: sensor gates, bench tests, remote nudges and the RunStart list saved on the robot.
 * - Danger: reboot or shut down the Raspberry Pi, restart the Pi and both controllers.
 */
@Composable
fun ControlsScreen(viewModel: OperatorViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val developerUnlocked by viewModel.developerUnlocked.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { viewModel.endNudgeHold() }
    ControlsContent(state, viewModel::send, viewModel::clearNotice, onStartRun = viewModel::startRun,
        developerUnlocked = developerUnlocked, onUnlockDeveloper = viewModel::unlockDeveloper,
        onLockDeveloper = viewModel::lockDeveloper, onHoldNudge = viewModel::beginNudgeHold,
        onReleaseNudge = viewModel::endNudgeHold)
}

@Composable
private fun ControlsContent(
    state: OperatorUiState,
    onSend: (OperatorAction, Int?, Boolean?) -> Unit,
    onDismissNotice: () -> Unit,
    initialSection: ControlsSection = ControlsSection.Control,
    onStartRun: (RunProgram) -> Unit = {},
    developerUnlocked: Boolean = true,
    onUnlockDeveloper: (String) -> Boolean = { false },
    onLockDeveloper: () -> Unit = {},
    onHoldNudge: (OperatorAction, Boolean) -> Unit = { _, _ -> },
    onReleaseNudge: (OperatorAction?) -> Unit = {}
) {
    var section by rememberSaveable { mutableStateOf(initialSection) }
    var showGuide by rememberSaveable { mutableStateOf(false) }
    var confirming by rememberSaveable { mutableStateOf<OperatorAction?>(null) }
    var gateLidar by rememberSaveable { mutableStateOf(true) }
    var gateMpu by rememberSaveable { mutableStateOf(true) }
    var gateSonar by rememberSaveable { mutableStateOf(true) }
    var fastSpeed by rememberSaveable { mutableStateOf(false) }
    // The RunStart rows as typed ("F4000,L,R90"), max speed and acceleration: the Pi window's
    // fields, kept across rotation.
    var runDraft by rememberSaveable { mutableStateOf(encodeRunDraft(listOf(RunDraftRow()))) }
    var runSpeed by rememberSaveable { mutableStateOf(RunLimits.DEFAULT_SPEED.toString()) }
    var runAccel by rememberSaveable { mutableStateOf(RunLimits.DEFAULT_ACCEL.toString()) }
    val runRows = decodeRunDraft(runDraft)
    val runCheck = checkRunDraft(runRows, runSpeed, runAccel)
    val runProgram = (runCheck as? RunDraftCheck.Ready)?.program
    val runLimitsBlock = runStartLimitsBlock(runProgram, state.status)

    val sensorMask = (if (gateLidar) 1 else 0) or (if (gateMpu) 2 else 0) or (if (gateSonar) 4 else 0)
    val status = state.status
    val fresh = status.isFresh(state.nowMs)
    val (subtitle, subtitleColor) = when {
        !state.online -> "This phone is offline" to GarbyColors.Warning
        !state.statusLoaded -> "Connecting" to ControlGlass.Muted
        !state.cloudConnected -> "Cloud link unavailable" to ControlGlass.Attention
        !fresh -> "GARBY's Pi is not reporting" to GarbyColors.Warning
        status?.connected != true -> "Pi running · no link to the controllers" to GarbyColors.Warning
        !status.supported -> "Waiting for MCU status" to ControlGlass.Attention
        else -> "Pi and controllers connected" to GarbyColors.Ok
    }

    // Only bench tests carry the sensor selection and only nudges Normal/Fast.
    fun send(action: OperatorAction) {
        val (sensors, fast) = requestFields(action, sensorMask, fastSpeed)
        onSend(action, sensors, fast)
    }

    fun request(action: OperatorAction) {
        if (confirmationFor(action, sensorMask, status, runProgram) != null) confirming = action
        else if (action != OperatorAction.DevRunStart) send(action)
    }

    CompositionLocalProvider(LocalControlsSection provides section) {
        ControlsGlassFrame(
            section = section, subtitle = subtitle, subtitleColor = subtitleColor,
            onGuide = { onReleaseNudge(null); showGuide = true }
        ) { padding ->
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    // Scroll beneath the floating header/dock; their clearance
                    // belongs to the content rather than the viewport bounds.
                    .padding(padding)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ControlsSectionPicker(section) {
                    if (it != section) onReleaseNudge(null)
                    section = it
                }
                SectionIntro(section)

                RevealWhenLoaded(
                    loaded = state.statusLoaded,
                    modifier = Modifier.widthCap().fillMaxWidth(),
                    skeleton = {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SkeletonCard("Loading GARBY's state", lines = 3)
                            SkeletonCard("Loading stop controls", lines = 2)
                            SkeletonCard("Loading sensor controls", lines = 3)
                        }
                    }
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Always here and always three lines tall (owner, 2026-11-20: the page moved
                        // whenever a button was pressed, as this card appeared above the buttons).
                        val outcome = state.notice ?: operatorOutcomeText(state.command, state.nowMs)
                        ControlPanel(
                            onClick = if (state.notice != null) onDismissNotice else null,
                            onClickLabel = "Dismiss"
                        ) {
                            Text("Last request", style = MaterialTheme.typography.labelLarge, color = ControlGlass.Muted)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                outcome ?: "Nothing sent from this phone yet. GARBY's answer to a request shows here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (outcome != null) ControlGlass.Text else ControlGlass.Muted,
                                minLines = 3, maxLines = 3, overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (section == ControlsSection.Danger) {
                            // Danger (owner, 2026-11-18): the Pi's power and the coordinated restart.
                            DangerStatusPanel(status, fresh)

                            // Available: amber for a restart, red for shutting down (owner, 2026-11-20:
                            // "the Danger Buttons were not noticeable when available").
                            ControlGroup("Raspberry Pi", Icons.Rounded.PowerSettingsNew) {
                                ActionStack(listOf(listOf(OperatorAction.PiReboot), listOf(OperatorAction.PiShutdown)),
                                    state, ::request, primary = OperatorAction.PiReboot)
                                Hint("Both run sudo systemctl on GARBY's Pi and ask first. They need the emergency " +
                                    "stop on, confirmed by the controllers while they are connected; without a " +
                                    "controller link the Pi turns the stop on itself. It stays on afterwards. The " +
                                    "motor controllers and the bin sensor board are not restarted.")
                            }

                            ControlGroup("Pi and controllers", Icons.Rounded.Sync) {
                                ActionRow(OperatorAction.Reboot, state, ::request, primary = true)
                                Hint("Restarts the BLE bridge and the motor controller, then reboots the Pi. Needs " +
                                    "the emergency stop on, confirmed by the controllers.")
                            }
                        } else if (section == ControlsSection.Control) {
                            // Operational Controls Section
                            StatePanel(status, fresh, state.nowMs)

                            ControlGroup("After the red STOP") {
                                ActionStack(listOf(OperatorAction.Continue, OperatorAction.Reverse, OperatorAction.Release)
                                    .map { listOf(it) }, state, ::request, primary = OperatorAction.Continue)
                                Hint("Continue finishes the interrupted trip. Reverse to start drives back to " +
                                    "where it began. Release stop ends it and leaves GARBY waiting. The red " +
                                    "STOP is at the bottom of every screen.")
                            }

                            ControlGroup("Sensors · for the supervisor") {
                                val sonar = status?.ultrasonicEnabled.takeIf { fresh }
                                val front = status?.frontReadOnly?.not().takeIf { fresh }
                                val side = status?.sideReadOnly?.not().takeIf { fresh }
                                val rear = status?.backReadOnly?.not().takeIf { fresh }
                                ToggleRow(
                                    title = "Obstacle sonar",
                                    value = sonar,
                                    onText = "Enabled (controller confirmed)",
                                    offText = "Disabled; servo at its default view (confirmed)",
                                    turnOn = OperatorAction.SonarOn, turnOff = OperatorAction.SonarOff,
                                    state = state, onRequest = ::request, showReason = false
                                )
                                ToggleRow(
                                    title = "Front LiDAR checks",
                                    value = front,
                                    onText = "Stopping for what is ahead",
                                    offText = "Read-only: shown, not stopping",
                                    turnOn = OperatorAction.FrontReadOnlyOff, turnOff = OperatorAction.FrontReadOnlyOn,
                                    state = state, onRequest = ::request, showReason = false
                                )
                                ToggleRow(
                                    title = "Side LiDAR checks",
                                    value = side,
                                    onText = "Stopping for obstacles beside body",
                                    offText = "Read-only: shown, not stopping",
                                    turnOn = OperatorAction.SideReadOnlyOff, turnOff = OperatorAction.SideReadOnlyOn,
                                    state = state, onRequest = ::request, showReason = false
                                )
                                ToggleRow(
                                    title = "Rear LiDAR checks",
                                    value = rear,
                                    onText = "Stopping for what is behind when backing and turning",
                                    offText = "Read-only: shown, not stopping",
                                    turnOn = OperatorAction.BackReadOnlyOff, turnOff = OperatorAction.BackReadOnlyOn,
                                    state = state, onRequest = ::request, showReason = false
                                )
                                // One reason slot under the four switches rather than an empty one in
                                // each box (owner, 2026-11-20: "So much spacing").
                                ReasonSlot(sharedBlockReason(listOfNotNull(
                                    toggleAction(sonar, OperatorAction.SonarOn, OperatorAction.SonarOff),
                                    toggleAction(front, OperatorAction.FrontReadOnlyOff, OperatorAction.FrontReadOnlyOn),
                                    toggleAction(side, OperatorAction.SideReadOnlyOff, OperatorAction.SideReadOnlyOn),
                                    toggleAction(rear, OperatorAction.BackReadOnlyOff, OperatorAction.BackReadOnlyOn)
                                ), state))
                                Hint("Read-only keeps the distances visible and stops that group holding GARBY. " +
                                    "Missing or stale scans still stop it. $READ_ONLY_ROUTE_NOTE")
                            }

                            ControlGroup("System") {
                                Hint("Rebooting or shutting down GARBY is on the Danger tab.")
                                Hint("Go to the Collection area and Return to Base are on Home.")
                                if (fresh && status != null && status.software.isNotBlank()) {
                                    Hint("Robot software ${status.software}, running ${status.launcherMode}.")
                                }
                            }
                        } else if (!developerUnlocked) {
                            // The Developer password (owner, 2026-11-20; DeveloperLock).
                            DeveloperLockPanel(onUnlockDeveloper)
                        } else {
                            // Developer: the Pi's Developer window (bench tests, remote control,
                            // RunStart), behind the same Developer readiness it uses.
                            val developerPending = fresh && status?.developerPending == true
                            DeveloperStatusPanel(status, fresh)

                            ControlGroup("Where GARBY is", Icons.Rounded.Place) {
                                val route = status?.route.takeIf { fresh }
                                Text(
                                    when (route?.place) {
                                        RobotLocation.PointA -> "Remembered: at the Base (Point A)"
                                        RobotLocation.PointB -> "Remembered: at the Collection area (Point B)"
                                        RobotLocation.InTransit -> "Remembered: on the way"
                                        RobotLocation.Unknown -> "Remembered: not known"
                                        null -> "GARBY's Pi has not reported a place."
                                    },
                                    style = MaterialTheme.typography.bodyLarge, color = ControlGlass.Text,
                                    minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis
                                )
                                ActionButtons(listOf(OperatorAction.DevPlaceBase, OperatorAction.DevPlaceCollection),
                                    state, ::request, labels = mapOf(
                                        OperatorAction.DevPlaceBase to "At the Base",
                                        OperatorAction.DevPlaceCollection to "At the Collection area"))
                                Hint("After carrying GARBY by hand, set where it now stands. Nothing moves. The " +
                                    "Pi remembers the place through a shutdown; Home offers the trip that " +
                                    "starts from it.")
                            }

                            ControlGroup("Test a route", Icons.Rounded.Route) {
                                ActionButtons(listOf(OperatorAction.DevRouteToCollection, OperatorAction.DevRouteToBase),
                                    state, ::request, labels = mapOf(
                                        OperatorAction.DevRouteToCollection to "Base → Collection area",
                                        OperatorAction.DevRouteToBase to "Collection area → Base"),
                                    minHeight = 68.dp)
                                Hint("Sets the start place, then runs the whole route with every normal check. " +
                                    "Put GARBY at that start first.")
                            }

                            // A list, one sensor per row (owner, 2026-11-20: "make them list type").
                            ControlGroup("1. Sensor checks during a test") {
                                Hint("Each check that is on can stop GARBY during a test. Turn one off to test " +
                                    "without it; all are on again after the test.")
                                Column(
                                    Modifier.fillMaxWidth()
                                        .glassSurface(GlassShapes.Inner, GlassTier.Clear,
                                            fill = remember { glassInsetFill() })
                                ) {
                                    SensorGateRow(Icons.Rounded.Radar, "LiDAR", "Stops GARBY when something is close.",
                                        gateLidar, enabled = !developerPending) { gateLidar = !gateLidar }
                                    HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                                    SensorGateRow(Icons.Rounded.Explore, "Gyro (MPU)", "Holds the heading. Turn tests need it.",
                                        gateMpu, enabled = !developerPending) { gateMpu = !gateMpu }
                                    HorizontalDivider(color = Color.White.copy(alpha = 0.10f))
                                    SensorGateRow(Icons.Rounded.Sensors, "Sonar", "Stops GARBY when something is in front.",
                                        gateSonar, enabled = !developerPending) { gateSonar = !gateSonar }
                                }
                            }

                            ControlGroup("2. Bench tests (90°: 30 s; others: 8 s)") {
                                val turnBlock = if (gateMpu) null else "Turns need the gyro (MPU) ticked."
                                listOf(
                                    OperatorAction.DevTestF to OperatorAction.DevTestB,
                                    OperatorAction.DevTestM1 to OperatorAction.DevTestM2,
                                    OperatorAction.DevTestL to OperatorAction.DevTestR,
                                    OperatorAction.DevTestL90 to OperatorAction.DevTestR90
                                ).forEach { (left, right) ->
                                    ActionButtons(listOf(left, right), state, ::request,
                                        extraBlocks = { action -> turnBlock.takeIf { action.isTurnTest } },
                                        showReasons = false, minHeight = 68.dp)
                                }
                                ActionRow(OperatorAction.DevTestSensors, state, ::request, primary = false,
                                    showReason = false)
                                val testBlock = blockReason(OperatorAction.DevTestF, state.copy(sending = null))
                                ReasonSlot(testBlock?.let { "Not available: $it" })
                                Hint(turnBlock ?: "Turns: GARBY must be on the floor, wheels down. The MPU " +
                                    "measures the robot turning.")
                                ActionRow(OperatorAction.DevCancel, state, ::request, primary = false)
                            }

                            ControlGroup("3. Remote nudge") {
                                val held = state.heldNudge
                                val canHold = status?.phoneNudgeHold == true
                                Text("Speed", style = MaterialTheme.typography.labelLarge, color = ControlGlass.Secondary,
                                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth().selectableGroup(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    SensorGateChip("Normal · 30 cm/s", !fastSpeed, choice = true, enabled = held == null) {
                                        fastSpeed = false
                                    }
                                    SensorGateChip("Fast · 60 cm/s", fastSpeed, choice = true, enabled = held == null) {
                                        fastSpeed = true
                                    }
                                }
                                val nudgeBlock = blockReason(OperatorAction.DevHoldW, state)
                                val stopBlock = blockReason(OperatorAction.DevHoldStop, state)
                                // Five identical cells, as the Pi window's pad: the same width and
                                // height whatever the label or lock icon.
                                val pad = listOf(
                                    listOf(null, OperatorAction.DevHoldW, null),
                                    listOf(OperatorAction.DevHoldA, OperatorAction.DevHoldStop, OperatorAction.DevHoldD),
                                    listOf(null, OperatorAction.DevHoldS, null)
                                )
                                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    pad.forEach { cells ->
                                        Row(
                                            Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            cells.forEach { action ->
                                                if (action == null) {
                                                    Spacer(Modifier.weight(1f))
                                                } else {
                                                    val stop = action == OperatorAction.DevHoldStop
                                                    ControlButton(
                                                        text = NUDGE_LABELS.getValue(action).second,
                                                        glyph = NUDGE_LABELS.getValue(action).first,
                                                        onClick = { request(action) },
                                                        enabled = if (stop) stopBlock == null else
                                                            held == action || (held == null && nudgeBlock == null),
                                                        loading = state.sending == action,
                                                        style = GlassButtonStyle.Secondary,
                                                        danger = stop,
                                                        minHeight = 76.dp,
                                                        modifier = Modifier.weight(1f).fillMaxHeight(),
                                                        nudgeGesture = if (canHold && !stop) NudgeGesture(
                                                            start = { onHoldNudge(action, fastSpeed) },
                                                            release = { onReleaseNudge(action) }
                                                        ) else null
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                ReasonSlot(if (held == null) blockReason(OperatorAction.DevHoldW, state.copy(sending = null))
                                    ?.let { "Not available: $it" } else "Release the arrow to stop.")
                                Hint((if (canHold) "Hold an arrow to drive at the selected speed. Release it to stop. "
                                    else "Update GARBY’s Pi software to hold an arrow. ") +
                                    "A tap drives for about 0.6 s. Left and right spin in place. Keep GARBY in view " +
                                    "while driving without sensor checks.")
                            }

                            ControlGroup("4. RunStart list") {
                                val run = status?.developerRun.takeIf { fresh }
                                RunStartSummary(run, stopped = fresh && status?.emergencyStopped == true, fresh = fresh)
                                ActionStack(
                                    listOfNotNull(
                                        listOf(OperatorAction.DevRunContinue, OperatorAction.DevRunUndo),
                                        listOf(OperatorAction.DevRunClear),
                                        listOf(OperatorAction.DevCancel)
                                            .takeIf { run != null && (run.running || run.waitingRelease) }
                                    ),
                                    state, ::request, primary = OperatorAction.DevRunContinue, labels = RUN_LABELS
                                )

                                // The Pi window's rows: what each step does and how many steps.
                                val locked = run != null && (run.running || run.waitingRelease || run.place == RunPlace.Partway)
                                val editable = !locked && !developerPending
                                Spacer(Modifier.height(2.dp))
                                Text("New list", style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold, color = ControlGlass.Text)
                                runRows.forEachIndexed { index, row ->
                                    RunStepRow(
                                        number = index + 1,
                                        row = row,
                                        enabled = editable,
                                        canDelete = editable && runRows.size > 1,
                                        onChange = { changed ->
                                            runDraft = encodeRunDraft(runRows.toMutableList().also { it[index] = changed })
                                        },
                                        onDelete = {
                                            runDraft = encodeRunDraft(runRows.toMutableList().also { it.removeAt(index) })
                                        }
                                    )
                                }
                                Row(
                                    Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ControlButton(
                                        text = "Add step",
                                        icon = Icons.Rounded.Add,
                                        onClick = { runDraft = encodeRunDraft(runRows + RunDraftRow()) },
                                        enabled = editable && runRows.size < RunLimits.MAX_STEPS,
                                        style = GlassButtonStyle.Secondary,
                                        modifier = Modifier.weight(1f).fillMaxHeight()
                                    )
                                    if (run != null && run.hasSaved) {
                                        ControlButton(
                                            text = "Copy saved list",
                                            onClick = {
                                                runDraft = encodeRunDraft(run.steps.map { RunDraftRow(it.op, it.steps.toString()) })
                                                run.speed?.let { runSpeed = it.toString() }
                                                run.accel?.let { runAccel = it.toString() }
                                            },
                                            enabled = editable,
                                            style = GlassButtonStyle.Secondary,
                                            modifier = Modifier.weight(1f).fillMaxHeight()
                                        )
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    NumberField(runSpeed, { runSpeed = it }, "Max speed", editable,
                                        Modifier.weight(1f), maxDigits = RunLimits.MAX_SPEED.toString().length)
                                    NumberField(runAccel, { runAccel = it }, "Acceleration", editable,
                                        Modifier.weight(1f), maxDigits = RunLimits.MAX_ACCEL.toString().length, last = true)
                                }
                                Hint("Max speed ${RunLimits.MIN_SPEED}–${RunLimits.MAX_SPEED} steps/s, acceleration " +
                                    "${RunLimits.MIN_ACCEL}–${RunLimits.MAX_ACCEL} steps/s². Minimum setting: about 30 cm/s; " +
                                    "ramps and turn braking can be slower. Up to ${RunLimits.MAX_STEPS} steps of " +
                                    "1–${RunLimits.MAX_STEP}.")
                                if (locked) {
                                    Hint("The rows are locked while the saved list moves or stands part-way: " +
                                        "Continue run and Reverse to start act on exactly that list. Discard saved unlocks them.")
                                }
                                ActionRow(OperatorAction.DevRunStart, state, ::request, primary = true,
                                    text = RUN_LABELS.getValue(OperatorAction.DevRunStart),
                                    extraBlock = (runCheck as? RunDraftCheck.Problem)?.reason ?: runLimitsBlock)
                                Hint("No LiDAR, sonar or gyro checks: GARBY drives exactly these steps, so keep its " +
                                    "way clear. EMERGENCY STOP stops it at once; then Continue run finishes the list " +
                                    "or Reverse to start takes it back. Stop test also stops a moving list, which " +
                                    "keeps its place. Turns spin in place; Bump calibrate goes forward in 100-step bumps.")
                            }

                            ControlGroup("Developer access", Icons.Rounded.Lock) {
                                Hint("The developer tools stay open until the app is closed. Lock them when you are done.")
                                if (state.uid.isNotBlank()) {
                                    Hint("This phone's ID, needed to set up a phone for GARBY: ${state.uid}")
                                }
                                ControlButton(
                                    text = "Lock developer tools",
                                    onClick = onLockDeveloper,
                                    style = GlassButtonStyle.Secondary,
                                    icon = Icons.Rounded.Lock,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showGuide) GarbyGuideSheet(onClose = { showGuide = false })

        confirming?.let { action ->
            val text = confirmationFor(action, sensorMask, status, runProgram)
            if (text == null) {
                confirming = null
            } else {
                val shutdown = action == OperatorAction.PiShutdown
                val accent = if (shutdown) GarbyColors.Danger else GarbyColors.Ember
                GlassDialog(onDismissRequest = { confirming = null }, glow = accent) {
                    Text(text.title, style = MaterialTheme.typography.headlineSmall,
                        color = if (shutdown) lerp(accent, Color.White, 0.26f) else ControlGlass.Text)
                    Spacer(Modifier.height(10.dp))
                    // A 20-step list is long: the body scrolls, the buttons stay in view.
                    Text(text.body, style = MaterialTheme.typography.bodyMedium, color = ControlGlass.Secondary,
                        modifier = Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()))
                    Spacer(Modifier.height(22.dp))
                    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ControlButton(
                            text = "Cancel", onClick = { confirming = null },
                            accentOverride = accent.takeIf { shutdown },
                            style = GlassButtonStyle.Secondary, modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                        ControlButton(
                            text = text.confirm,
                            onClick = {
                                confirming = null
                                if (action == OperatorAction.DevRunStart) runProgram?.let(onStartRun)
                                else send(action)
                            },
                            danger = shutdown,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                }
            }
        }
    }
}

/**
 * One sensor check of a Developer test as a list row: what the sensor does and a switch. The whole
 * row toggles it; green while the check is on, amber while it is left out.
 */
@Composable
private fun SensorGateRow(
    icon: ImageVector,
    title: String,
    detail: String,
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit
) {
    val color = if (checked) ControlGlass.Enabled else ControlGlass.Attention
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = { onToggle() })
            .graphicsLayer { alpha = if (enabled) 1f else 0.6f }
            .semantics { stateDescription = if (checked) "Check on" else "Check off" }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        IconOrb(icon, color, size = 38.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                color = ControlGlass.Text)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = ControlGlass.Secondary)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                modifier = Modifier.glassSurface(GlassShapes.Pill, GlassTier.Clear,
                    accent = color, fill = remember { glassInsetFill() },
                    rim = remember(color) { SolidColor(color.copy(alpha = 0.65f)) }, enabled = enabled),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ControlGlass.Enabled,
                    checkedTrackColor = Color.Transparent,
                    checkedBorderColor = Color.Transparent,
                    uncheckedThumbColor = ControlGlass.Attention,
                    uncheckedTrackColor = Color.Transparent,
                    uncheckedBorderColor = Color.Transparent,
                    disabledCheckedThumbColor = ControlGlass.Enabled,
                    disabledCheckedTrackColor = Color.Transparent,
                    disabledCheckedBorderColor = Color.Transparent,
                    disabledUncheckedThumbColor = ControlGlass.Attention,
                    disabledUncheckedTrackColor = Color.Transparent,
                    disabledUncheckedBorderColor = Color.Transparent
                )
            )
            Text(if (checked) "ON" else "OFF", style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold, color = color)
        }
    }
}

@Composable
private fun SensorGateChip(
    label: String,
    checked: Boolean,
    choice: Boolean = false,
    enabled: Boolean = true,
    onToggle: () -> Unit
) {
    val accent = LocalControlsSection.current.accent
    val color = if (choice) accent else if (checked) ControlGlass.Enabled else ControlGlass.Attention
    val shape = RoundedCornerShape(16.dp)
    val fill = remember(checked) { if (checked) glassSelectionFill() else glassInsetFill() }
    val ink = if (enabled) color else ControlGlass.DisabledText
    val selection = if (choice) Modifier.selectable(
        selected = checked, enabled = enabled, role = Role.RadioButton, onClick = onToggle
    ) else Modifier.toggleable(value = checked, enabled = enabled, role = Role.Checkbox,
        onValueChange = { onToggle() })
    Row(
        modifier = Modifier
            .heightIn(min = 50.dp)
            .glassSurface(shape, GlassTier.Clear, accent = color, fill = fill, enabled = enabled,
                rim = if (enabled) remember(color, checked) {
                    SolidColor(color.copy(alpha = if (checked) 0.80f else 0.58f))
                } else null)
            .then(selection)
            .semantics { stateDescription = if (choice) {
                if (checked) "Selected" else "Not selected"
            } else if (checked) "Sensor check on" else "Sensor check off" }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            if (checked) Icons.Rounded.Check else Icons.Rounded.Close,
            contentDescription = null, tint = ink, modifier = Modifier.size(18.dp)
        )
        Text(label, style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold, color = if (enabled) ControlGlass.Text else ControlGlass.DisabledText)
        if (!choice) {
            Text(if (checked) "ON" else "OFF", style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold, color = ink)
        }
    }
}

@Composable
private fun DeveloperStatusPanel(status: OperatorStatus?, fresh: Boolean) {
    ControlPanel {
        ControlPanelHeading("Bench status", Icons.Rounded.Build)
        Spacer(Modifier.height(6.dp))
        val controllersOnline = fresh && status?.connected == true && status.supported
        StateBadge(if (controllersOnline) "Controllers online" else "Waiting for controllers",
            if (controllersOnline) ControlGlass.Enabled else ControlGlass.Attention)
        Spacer(Modifier.height(8.dp))
        if (status == null || !fresh) {
            Text(
                "Waiting for robot connection. Developer tests require a live link to GARBY.",
                style = MaterialTheme.typography.bodyMedium, color = GarbyColors.Warning
            )
        } else {
            // The same first line as the Pi's Developer window: can a test start, and if not, why.
            val (banner, color) = when {
                status.developerPending ->
                    "▶ " + status.developerMessage.ifBlank { "Test running…" } to GarbyColors.Warning
                status.developerEnabled ->
                    "✔ Ready. Choose the sensors, then press a test." to GarbyColors.Ok
                else -> "Not available: " +
                    status.developerBlocked.ifBlank { "waiting for the robot…" } to GarbyColors.Warning
            }
            // Fixed lines and rows (owner, 2026-11-20): a test starting or ending changes the
            // words here, never the card's height, so the buttons below stay where they are.
            Text(banner, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = color,
                minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            InfoLine("Last test", if (status.developerPending) "Running now"
                else status.developerMessage.ifBlank { "—" }, ControlGlass.Text, lines = 2)
            InfoLine("Result", status.developerResult.ifBlank { "—" }, ControlGlass.Secondary, lines = 2)
            val stateText = status.robotState.replace('_', ' ').lowercase()
                .replaceFirstChar { it.uppercase() }.ifBlank { "Unknown" }
            InfoLine("Robot state", stateText, ControlGlass.Text, lines = 1)
            Spacer(Modifier.height(4.dp))
            if (status.developerRun == null) {
                Hint("GARBY's robot software predates phone developer status (PHONEDEV-20261118): " +
                    "reasons, results and RunStart are missing until it is updated.")
            }
            Hint("Developer tests leave out the route rules for bench checks. EMERGENCY STOP, under " +
                "every screen, stops any test at once.")
        }
    }
}

/** What the Danger tab's actions depend on: the stop, the controller link and startup at boot. */
@Composable
private fun DangerStatusPanel(status: OperatorStatus?, fresh: Boolean) {
    ControlPanel {
        ControlPanelHeading("Before you press", Icons.Rounded.Warning)
        Spacer(Modifier.height(8.dp))
        if (status == null || !fresh) {
            Text("GARBY's Pi is not reporting, so it cannot be rebooted or shut down from here. Use its " +
                "power switch only after the robot has stopped.",
                style = MaterialTheme.typography.bodyMedium, color = GarbyColors.Warning)
        } else {
            val stop = when (status.emergencyStopped) {
                true -> "On (confirmed)" to GarbyColors.Danger
                false -> "Off: press EMERGENCY STOP first" to GarbyColors.Warning
                null -> if (status.connected) "Waiting for confirmation" to GarbyColors.Warning
                    else "Unknown (no controller link)" to ControlGlass.Secondary
            }
            InfoLine("Emergency stop", stop.first, stop.second)
            InfoLine("Controllers", if (status.connected) "Connected" else "Not connected",
                if (status.connected) ControlGlass.Text else ControlGlass.Secondary)
            InfoLine("Starts at boot", when (status.bootStart) {
                true -> "Yes"
                false -> "No (not installed on the Pi)"
                null -> "Unknown"
            }, if (status.bootStart == false) GarbyColors.Warning else ControlGlass.Text)
            if (status.software.isNotBlank()) {
                InfoLine("Robot software", "${status.software} (${status.launcherMode.ifBlank { "unknown" }})",
                    ControlGlass.Secondary)
            }
            if (status.message.isNotBlank()) InfoLine("Pi says", status.message, ControlGlass.Muted)
            if (status.canPowerPi == null) {
                Spacer(Modifier.height(4.dp))
                Hint("GARBY's robot software predates the Danger tab (DANGER-20261118): Reboot and Shut down " +
                    "Raspberry Pi stay unavailable until it is updated.")
            }
        }
    }
}

/** The saved RunStart list as the Pi's RunStart tab shows it: steps, marks and place. */
@Composable
private fun RunStartSummary(run: DeveloperRun?, stopped: Boolean, fresh: Boolean) {
    if (run == null) {
        // Only a reporting Pi without the field means old robot software.
        Text(if (!fresh) "Waiting for GARBY's Pi to report its saved list."
            else "GARBY's robot software does not report RunStart. Update it to PHONEDEV-20261118 or newer.",
            style = MaterialTheme.typography.bodyMedium, color = GarbyColors.Warning)
        return
    }
    val total = run.steps.size
    val (text, color) = when {
        !run.known -> "Waiting for the robot to report its saved list…" to ControlGlass.Muted
        run.running -> "▶ " + (if (run.mode == "U") "Reversing" else "Running") +
            (run.runningStep?.let { ": step ${it + 1} of $total" } ?: "…") +
            ". EMERGENCY STOP stops it at once." to GarbyColors.Warning
        run.waitingRelease -> "▶ " + run.message.ifBlank { "Releasing the emergency stop first…" } to
            GarbyColors.Warning
        !run.hasSaved -> "No saved list." to ControlGlass.Muted
        run.place == RunPlace.Partway -> {
            val of = run.steps.getOrNull(run.step)?.steps
            "Stopped at step ${run.step + 1} of $total" +
                (if (run.done != null && of != null) " (${run.done} of $of steps)" else "") +
                ". Continue run finishes it; Reverse to start takes it back." +
                (if (stopped) " Either one releases the emergency stop first." else "") to GarbyColors.Warning
        }
        run.place == RunPlace.End -> "The list finished. Reverse to start can take it back." to GarbyColors.Ok
        else -> "Saved list, at its start. Continue run drives it." to GarbyColors.Ok
    }
    Text(text, style = MaterialTheme.typography.bodyMedium, color = color)
    if (run.message.isNotBlank() && !run.running && !run.waitingRelease) {
        InfoLine("Last", run.message, ControlGlass.Secondary)
    }
    if (!run.hasSaved && !run.running) return
    Column(
        Modifier.fillMaxWidth().glassSurface(GlassShapes.Inner, GlassTier.Clear,
            fill = remember { glassInsetFill() })
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        run.steps.forEachIndexed { index, step ->
            val now = run.runningStep
            val mark = when {
                run.running && now != null -> when {
                    index < now -> "✔ done"
                    index == now -> "▶ now"
                    run.mode == "U" -> "↩ undone"
                    else -> ""
                }
                run.running -> ""
                run.place == RunPlace.End -> "✔ done"
                run.place == RunPlace.Partway -> when {
                    index < run.step -> "✔ done"
                    index == run.step -> "■ ${run.done ?: 0}/${step.steps}"
                    else -> ""
                }
                else -> ""
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${index + 1}. ${step.name} ${step.steps} steps", style = MaterialTheme.typography.bodyMedium,
                    color = ControlGlass.Text, modifier = Modifier.weight(1f))
                if (mark.isNotEmpty()) {
                    Text(mark, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                        color = if (mark.startsWith("✔")) GarbyColors.Ok else GarbyColors.Warning)
                }
            }
        }
    }
    if (run.speed != null && run.accel != null) {
        Hint("Max speed ${run.speed} steps/s · acceleration ${run.accel} steps/s²")
    }
}

/**
 * "GARBY now". Every row is always shown, each with a fixed number of lines (owner, 2026-11-20:
 * "the card of 'Garby now' keeps resizing"): the LiDAR zones, holds and route steps change
 * every second, so values change in place and the card keeps its height.
 */
@Composable
private fun StatePanel(status: OperatorStatus?, fresh: Boolean, nowMs: Long) {
    ControlPanel {
        ControlPanelHeading("GARBY now", Icons.Rounded.Sensors)
        Spacer(Modifier.height(6.dp))
        val controllersOnline = fresh && status?.connected == true && status.supported
        StateBadge(if (controllersOnline) "Controllers online" else "Waiting for controllers",
            if (controllersOnline) ControlGlass.Enabled else ControlGlass.Attention)
        Spacer(Modifier.height(8.dp))
        val live = status.takeIf { fresh }
        val (report, reportColor) = when {
            status == null -> "Not reported yet. Check the Raspberry Pi's power and internet." to GarbyColors.Warning
            live == null -> "No report for ${((nowMs - status.updatedAtMs) / 1000L).coerceAtLeast(0L)} s. " +
                "The robot software is stopped or offline." to GarbyColors.Warning
            else -> "Live" to GarbyColors.Ok
        }
        InfoLine("Report", report, reportColor, lines = 2)
        val stateText = live?.robotState?.replace('_', ' ')?.lowercase()
            ?.replaceFirstChar { it.uppercase() }?.ifBlank { "Unknown" } ?: "—"
        InfoLine("State", stateText, ControlGlass.Text, lines = 1)
        val (stop, stopColor) = when {
            live == null -> "—" to ControlGlass.Muted
            live.emergencyStopped == true -> "Latched (confirmed)" to GarbyColors.Danger
            live.emergencyStopped == false -> "Released (confirmed)" to GarbyColors.Ok
            else -> "Unknown / unconfirmed" to GarbyColors.Warning
        }
        InfoLine("Emergency stop", stop, stopColor, lines = 1)
        // The step only: what holds it on that step is the "Held by" row.
        InfoLine("Route step", live?.routeLeg?.substringBefore(" · ")?.ifBlank { null } ?: "—",
            ControlGlass.Secondary, lines = 2)
        val held = live?.motionHold?.ifBlank { null }
        InfoLine("Held by", held ?: if (live != null) "Nothing" else "—",
            if (held != null) GarbyColors.Warning else ControlGlass.Secondary, lines = 2)
        InfoLine("In view", live?.let { markerSummary(it.people, 0, it.objects) } ?: "—",
            ControlGlass.Secondary, lines = 2)
        InfoLine("Zones", live?.zones?.replace(",", ", ")?.ifBlank { null } ?: if (live != null) "None" else "—",
            ControlGlass.Secondary, lines = 2)
        InfoLine("Controllers", live?.message?.ifBlank { null } ?: "—", ControlGlass.Muted, lines = 2)
    }
}

@Composable
private fun InfoLine(label: String, value: String, color: Color, lines: Int? = null) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = ControlGlass.Muted, modifier = Modifier.weight(0.38f))
        // lines: a value that changes while the card is on screen keeps this many lines.
        Text(value, style = MaterialTheme.typography.bodyMedium, color = color, modifier = Modifier.weight(0.62f),
            minLines = lines ?: 1, maxLines = lines ?: Int.MAX_VALUE, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ControlGroup(title: String, icon: ImageVector? = null, content: @Composable () -> Unit) {
    ControlPanel {
        ControlPanelHeading(title, icon ?: when {
            title.contains("sens", ignoreCase = true) -> Icons.Rounded.Sensors
            title.startsWith("System") -> Icons.Rounded.Refresh
            else -> LocalControlsSection.current.icon
        })
        Spacer(Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
    }
}

@Composable
private fun Hint(text: String, minLines: Int = 1, maxLines: Int = Int.MAX_VALUE) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = ControlGlass.Muted,
        minLines = minLines, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

/**
 * Where buttons say why they are unavailable: always at least two lines tall, empty when they are
 * available, so a reason that comes and goes never moves what is below (owner, 2026-11-20: "the
 * whole container moves when I try to press one"). The moment a request is in flight is not a
 * reason here: the pressed button's spinner shows it.
 */
@Composable
private fun ReasonSlot(text: String?) {
    Hint(text.orEmpty(), minLines = 2, maxLines = 3)
}

/** One action button with the reason underneath when it is not available. */
@Composable
private fun ActionRow(
    action: OperatorAction,
    state: OperatorUiState,
    onRequest: (OperatorAction) -> Unit,
    primary: Boolean,
    /** A reason from this screen's own choices, e.g. a turn without the gyro selected. */
    extraBlock: String? = null,
    /** False where one shared reason is shown for a whole grid of buttons instead. */
    showReason: Boolean = true,
    text: String = action.label
) {
    val blocked = blockReason(action, state) ?: extraBlock
    val shown = (blockReason(action, state.copy(sending = null)) ?: extraBlock).takeIf { state.sending != action }
    Column {
        ActionButton(action, state, onRequest, primary, blocked, text, Modifier.fillMaxWidth())
        if (showReason) {
            Spacer(Modifier.height(4.dp))
            ReasonSlot(shown)
        }
    }
}

/** One row of buttons side by side: an [ActionStack] of a single row. */
@Composable
private fun ActionButtons(
    actions: List<OperatorAction>,
    state: OperatorUiState,
    onRequest: (OperatorAction) -> Unit,
    primary: OperatorAction? = null,
    labels: Map<OperatorAction, String> = emptyMap(),
    extraBlocks: (OperatorAction) -> String? = { null },
    showReasons: Boolean = true,
    minHeight: Dp = 56.dp
) = ActionStack(listOf(actions), state, onRequest, primary, labels, extraBlocks, showReasons, minHeight)

/**
 * Rows of buttons 8 dp apart, each row's buttons side by side at one height whatever their labels
 * wrap to, with ONE reason slot under them all (owner, 2026-11-20: "So much spacing": a two-line
 * slot under every stacked button left a blank gap between available buttons).
 */
@Composable
private fun ActionStack(
    rows: List<List<OperatorAction>>,
    state: OperatorUiState,
    onRequest: (OperatorAction) -> Unit,
    primary: OperatorAction? = null,
    labels: Map<OperatorAction, String> = emptyMap(),
    extraBlocks: (OperatorAction) -> String? = { null },
    showReasons: Boolean = true,
    minHeight: Dp = 56.dp
) {
    Column {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { actions ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    actions.forEach { action ->
                        ActionButton(action, state, onRequest, action == primary,
                            blockReason(action, state) ?: extraBlocks(action),
                            labels[action] ?: action.label, Modifier.weight(1f).fillMaxHeight(), minHeight)
                    }
                }
            }
        }
        if (showReasons) {
            Spacer(Modifier.height(4.dp))
            ReasonSlot(sharedBlockReason(rows.flatten(), state, labels, extraBlocks))
        }
    }
}

/**
 * Why these buttons are unavailable: one line per distinct reason, naming the buttons unless all
 * of them share the one reason; null when all are available. A request in flight is not a reason.
 */
private fun sharedBlockReason(
    actions: List<OperatorAction>,
    state: OperatorUiState,
    labels: Map<OperatorAction, String> = emptyMap(),
    extraBlocks: (OperatorAction) -> String? = { null }
): String? {
    val idle = state.copy(sending = null)
    val shown = actions.mapNotNull { action ->
        (blockReason(action, idle) ?: extraBlocks(action))?.takeIf { state.sending != action }?.let { action to it }
    }
    val distinct = shown.map { it.second }.distinct()
    return when {
        distinct.isEmpty() -> null
        distinct.size == 1 && shown.size == actions.size -> distinct.single()
        else -> distinct.joinToString("\n") { reason ->
            shown.filter { it.second == reason }.joinToString(", ") { labels[it.first] ?: it.first.label } +
                ": " + reason
        }
    }
}

@Composable
private fun ActionButton(
    action: OperatorAction,
    state: OperatorUiState,
    onRequest: (OperatorAction) -> Unit,
    primary: Boolean,
    blocked: String?,
    text: String,
    modifier: Modifier,
    minHeight: Dp = 56.dp
) {
    ControlButton(
        text = text,
        onClick = { onRequest(action) },
        enabled = blocked == null,
        loading = state.sending == action,
        style = if (primary) GlassButtonStyle.Primary else GlassButtonStyle.Secondary,
        danger = action == OperatorAction.DevCancel || action == OperatorAction.PiShutdown,
        icon = when (action) {
            OperatorAction.Reboot -> Icons.Rounded.Sync
            OperatorAction.PiReboot -> Icons.Rounded.Refresh
            OperatorAction.PiShutdown -> Icons.Rounded.PowerSettingsNew
            OperatorAction.Release -> Icons.Rounded.PanTool
            OperatorAction.Reverse, OperatorAction.DevRunUndo -> Icons.Rounded.Replay
            OperatorAction.DevRunClear -> Icons.Rounded.Delete
            OperatorAction.SonarOn, OperatorAction.SonarOff, OperatorAction.DevTestSensors -> Icons.Rounded.Sensors
            else -> if (action.isDeveloperAction) Icons.Rounded.Build else Icons.Rounded.PlayArrow
        },
        minHeight = minHeight,
        modifier = modifier
    )
}

private fun blockReason(action: OperatorAction, state: OperatorUiState): String? =
    operatorBlockReason(action, state.status, state.nowMs, state.online, state.sending != null,
        cloudConnected = state.cloudConnected)

/** The Pi window's own names for the RunStart buttons. */
private val RUN_LABELS = mapOf(
    OperatorAction.DevRunStart to "Start run",
    OperatorAction.DevRunContinue to "Continue run",
    OperatorAction.DevRunUndo to "Reverse to start",
    OperatorAction.DevRunClear to "Discard saved"
)

/** The pad's glyph and word for each nudge, as on the Pi window's arrows. */
private val NUDGE_LABELS = mapOf(
    OperatorAction.DevHoldW to ("▲" to "Forward"),
    OperatorAction.DevHoldA to ("◀" to "Left"),
    OperatorAction.DevHoldStop to ("■" to "Stop"),
    OperatorAction.DevHoldD to ("▶" to "Right"),
    OperatorAction.DevHoldS to ("▼" to "Backward")
)

/** One RunStart row: number, what it does, how many steps, and the bin. */
@Composable
private fun RunStepRow(
    number: Int,
    row: RunDraftRow,
    enabled: Boolean,
    canDelete: Boolean,
    onChange: (RunDraftRow) -> Unit,
    onDelete: () -> Unit
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("$number.", style = MaterialTheme.typography.labelLarge, color = ControlGlass.Muted,
            modifier = Modifier.width(26.dp))
        RunOpPicker(row.op, enabled, { onChange(row.copy(op = it)) }, Modifier.weight(1f))
        NumberField(row.steps, { onChange(row.copy(steps = it)) }, "Steps", enabled,
            Modifier.width(112.dp), maxDigits = 6)
        GlassIconButton(Icons.Rounded.Delete, contentDescription = "Delete step $number",
            onClick = onDelete, enabled = canDelete, tint = GarbyColors.Danger)
    }
}

@Composable
private fun RunOpPicker(op: Char, enabled: Boolean, onPick: (Char) -> Unit, modifier: Modifier) {
    var open by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    Box(modifier) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp)
                .glassSurface(shape, GlassTier.Clear, fill = remember { glassInsetFill() }, enabled = enabled)
                .clickable(enabled = enabled, role = Role.DropdownList, onClickLabel = "Choose what this step does") {
                    open = true
                }
                .padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(RunStep(op, 1).name, style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) ControlGlass.Text else ControlGlass.DisabledText, modifier = Modifier.weight(1f))
            Icon(Icons.Rounded.ArrowDropDown, contentDescription = null,
                tint = if (enabled) ControlGlass.Secondary else ControlGlass.DisabledText)
        }
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            modifier = Modifier.glassSurface(GlassShapes.Inner, GlassTier.Thick),
            shape = GlassShapes.Inner,
            containerColor = Color.Transparent,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp
        ) {
            RunLimits.OPS.forEach { choice ->
                DropdownMenuItem(
                    text = { Text(RunStep(choice, 1).name, color = ControlGlass.Text) },
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        .glassSurface(GlassShapes.Inner, GlassTier.Clear),
                    onClick = { onPick(choice); open = false }
                )
            }
        }
    }
}

/** A digits-only field in the controls' glass colours. */
@Composable
private fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    enabled: Boolean,
    modifier: Modifier,
    maxDigits: Int,
    last: Boolean = false
) {
    val accent = LocalControlsSection.current.accent
    ControlFieldSurface(modifier, enabled) {
        OutlinedTextField(
            value = value,
            onValueChange = { typed -> onValueChange(typed.filter { it in '0'..'9' }.take(maxDigits)) },
            enabled = enabled,
            singleLine = true,
            label = { Text(label, maxLines = 1) },
            textStyle = MaterialTheme.typography.bodyLarge,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number,
                imeAction = if (last) ImeAction.Done else ImeAction.Next),
            shape = ControlFieldShape,
            colors = controlFieldColors(accent)
        )
    }
}

private val ControlFieldShape = RoundedCornerShape(14.dp)

@Composable
private fun ControlFieldSurface(
    modifier: Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    // The outlined field reserves half a label line above its border.
    val lineHeight = MaterialTheme.typography.bodySmall.lineHeight
    val labelInset = with(LocalDensity.current) { lineHeight.toDp() / 2 }
    Box(modifier, propagateMinConstraints = true) {
        Box(
            Modifier.matchParentSize()
                .padding(top = labelInset)
                .glassSurface(ControlFieldShape, GlassTier.Clear,
                    fill = remember { glassInsetFill() }, rim = remember { SolidColor(Color.Transparent) },
                    enabled = enabled)
        )
        content()
    }
}

@Composable
private fun controlFieldColors(accent: Color) = OutlinedTextFieldDefaults.colors(
    focusedTextColor = ControlGlass.Text,
    unfocusedTextColor = ControlGlass.Text,
    disabledTextColor = ControlGlass.DisabledText,
    errorTextColor = ControlGlass.Text,
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    disabledContainerColor = Color.Transparent,
    errorContainerColor = Color.Transparent,
    cursorColor = accent,
    errorCursorColor = GarbyColors.Danger,
    focusedBorderColor = accent,
    unfocusedBorderColor = Color(0x8BD8C9E5),
    disabledBorderColor = Color(0x42C7BBD0),
    errorBorderColor = GarbyColors.Danger,
    focusedLabelColor = accent,
    unfocusedLabelColor = ControlGlass.Muted,
    disabledLabelColor = ControlGlass.DisabledText,
    errorLabelColor = GarbyColors.Danger,
    focusedTrailingIconColor = ControlGlass.Muted,
    unfocusedTrailingIconColor = ControlGlass.Muted,
    errorTrailingIconColor = ControlGlass.Muted
)

/**
 * The Developer section's password (owner, 2026-11-20: "Add password for 'Developer' section").
 * Nothing of the section shows until it is right; it then stays open until the app is closed or
 * Lock is pressed. A convenience lock only (DeveloperLock): the database rules and the Pi's own
 * gates still decide what a phone may ask GARBY to do.
 */
@Composable
private fun DeveloperLockPanel(onUnlock: (String) -> Boolean) {
    var typed by rememberSaveable { mutableStateOf("") }
    var visible by rememberSaveable { mutableStateOf(false) }
    var wrong by rememberSaveable { mutableStateOf(false) }
    val accent = LocalControlsSection.current.accent
    fun tryUnlock() {
        if (typed.isBlank()) return
        wrong = !onUnlock(typed)
        typed = ""
        visible = false
    }
    ControlGroup("Developer tools are locked", Icons.Rounded.Lock) {
        Text("Enter the developer password to open the bench tests, the route tests and Where GARBY is.",
            style = MaterialTheme.typography.bodyMedium, color = ControlGlass.Secondary)
        ControlFieldSurface(Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = typed,
                onValueChange = { text ->
                    typed = text.take(64)
                    wrong = false
                },
                singleLine = true,
                label = { Text("Password", maxLines = 1) },
                textStyle = MaterialTheme.typography.bodyLarge,
                visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { tryUnlock() }),
                trailingIcon = {
                    GlassIconButton(
                        if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                        contentDescription = if (visible) "Hide the password" else "Show the password",
                        onClick = { visible = !visible },
                        tint = ControlGlass.Muted
                    )
                },
                isError = wrong,
                shape = ControlFieldShape,
                colors = controlFieldColors(accent)
            )
        }
        // Always one line here, so a wrong password does not move the button.
        Text(
            if (wrong) "That password is not right. Try again." else "",
            style = MaterialTheme.typography.bodySmall,
            color = GarbyColors.Danger,
            minLines = 1
        )
        ControlButton(
            text = "Unlock",
            onClick = ::tryUnlock,
            enabled = typed.isNotBlank(),
            icon = Icons.Rounded.LockOpen,
            modifier = Modifier.fillMaxWidth()
        )
        Hint("Everyday controls are on Home and in Robot controls. The red STOP always works.")
    }
}

/** A confirmed on/off value with the one action that changes it. Unknown offers nothing. */
@Composable
private fun ToggleRow(
    title: String,
    value: Boolean?,
    onText: String,
    offText: String,
    turnOn: OperatorAction,
    turnOff: OperatorAction,
    state: OperatorUiState,
    onRequest: (OperatorAction) -> Unit,
    /** False where the group shows one reason slot under all its switches instead. */
    showReason: Boolean = true
) {
    Column(
        Modifier.fillMaxWidth().glassSurface(GlassShapes.Inner, GlassTier.Clear,
            fill = remember { glassInsetFill() })
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold, color = ControlGlass.Text)
            StateBadge(
                when (value) { true -> "CHECKS ON"; false -> if (turnOn == OperatorAction.SonarOn) "OFF" else "READ ONLY"; null -> "UNKNOWN" },
                when (value) { true -> ControlGlass.Enabled; else -> ControlGlass.Attention }
            )
        }
        Text(
            when (value) { true -> onText; false -> offText; null -> "Waiting for controller confirmation" },
            style = MaterialTheme.typography.bodySmall, color = ControlGlass.Secondary
        )
        toggleAction(value, turnOn, turnOff)?.let { action ->
            ActionRow(action, state, onRequest, primary = false, showReason = showReason)
        }
    }
}

/** The button a switch shows: turn it off while on, on while off, none while unknown. */
private fun toggleAction(value: Boolean?, turnOn: OperatorAction, turnOff: OperatorAction): OperatorAction? =
    value?.let { if (it) turnOff else turnOn }

/**
 * The same marble backdrop as every other tab (owner, 2026-11-19: "the control background was
 * different ... the original marble"), under the controls' own red/rose glass panels.
 */
@Composable
private fun ControlsGlassFrame(
    section: ControlsSection,
    subtitle: String,
    subtitleColor: Color,
    onGuide: () -> Unit,
    content: @Composable (PaddingValues) -> Unit
) {
    GlassScaffold(
        backdrop = Backdrop.Vivid,
        topBar = {
            GlassTopBar(
                title = section.label,
                subtitle = subtitle,
                subtitleColor = subtitleColor,
                navigationIcon = { IconOrb(section.icon, section.accent, size = 42.dp) },
                actions = {
                    GlassIconButton(
                        icon = Icons.Rounded.Info,
                        contentDescription = "How to use GARBY",
                        onClick = onGuide
                    )
                }
            )
        },
        // GlassScaffold already adds the floating dock's clearance to this padding.
        content = content
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ControlsSectionPicker(selected: ControlsSection, onSelect: (ControlsSection) -> Unit) {
    val sections = ControlsSection.entries
    val minTabHeight = 62.dp
    val tabPadding = 10.dp
    val rowPadding = 20.dp
    val verticalPadding = 7.dp
    val iconSize = 21.dp
    val iconGap = 12.dp
    val labelStyle = MaterialTheme.typography.labelLarge
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.widthCap().fillMaxWidth()) {
        val labelWidth = with(density) {
            constraints.maxWidth / sections.size - 2 * tabPadding.roundToPx()
        }
        val stackTabs = sections.any { section ->
            textMeasurer.measure(section.label, style = labelStyle, softWrap = false, maxLines = 1)
                .size.width > labelWidth
        }
        val tabHeight = if (stackTabs) {
            val rowLabelWidth = with(density) {
                (constraints.maxWidth - 2 * rowPadding.roundToPx() - iconSize.roundToPx() - iconGap.roundToPx())
                    .coerceAtLeast(1)
            }
            val labelHeight = sections.maxOf { section ->
                textMeasurer.measure(section.label, style = labelStyle, constraints = Constraints(maxWidth = rowLabelWidth))
                    .size.height
            }
            maxOf(minTabHeight, with(density) { labelHeight.toDp() } + verticalPadding * 2)
        } else minTabHeight
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .glassTabRail(selected.ordinal, sections.size, vertical = stackTabs, tier = GlassTier.Floating),
            maxItemsInEachRow = if (stackTabs) 1 else sections.size
        ) {
            sections.forEach { section ->
                val active = selected == section
                val tab = Modifier
                    .weight(1f)
                    .fillMaxRowHeight()
                    .heightIn(min = tabHeight)
                    .glassTab(active) { onSelect(section) }
                    .padding(horizontal = if (stackTabs) rowPadding else tabPadding, vertical = verticalPadding)
                val tabContent: @Composable () -> Unit = {
                    Icon(section.icon, contentDescription = null,
                        tint = if (active) section.accent else GarbyColors.TextMuted, modifier = Modifier.size(iconSize))
                    Text(
                        section.label, style = labelStyle,
                        color = if (active) GarbyColors.TextPrimary else GarbyColors.TextMuted,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        textAlign = if (stackTabs) TextAlign.Start else TextAlign.Center
                    )
                }
                if (stackTabs) {
                    Row(
                        modifier = tab,
                        horizontalArrangement = Arrangement.spacedBy(iconGap),
                        verticalAlignment = Alignment.CenterVertically
                    ) { tabContent() }
                } else {
                    Column(
                        modifier = tab,
                        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) { tabContent() }
                }
            }
        }
    }
}

@Composable
private fun SectionIntro(section: ControlsSection) {
    GlassPanel(
        modifier = Modifier.widthCap().fillMaxWidth(),
        glow = section.accent,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        val (title, detail) = when (section) {
            ControlsSection.Control -> "Robot controls" to "What to do after the red STOP, and the sensor settings"
            ControlsSection.Developer -> "Developer tools" to
                "Where GARBY is, route tests, bench tests, remote nudges and the RunStart list"
            ControlsSection.Danger -> "Danger zone" to
                "Reboot or shut down GARBY's computers. Each asks first; the emergency stop stays on."
        }
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
            color = ControlGlass.Text)
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = ControlGlass.Secondary)
    }
}

@Composable
private fun ControlPanel(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    GlassPanel(
        modifier = modifier,
        glow = LocalControlsSection.current.accent,
        contentPadding = contentPadding,
        onClick = onClick,
        onClickLabel = onClickLabel,
        content = content
    )
}

@Composable
private fun ControlPanelHeading(title: String, icon: ImageVector) {
    val accent = LocalControlsSection.current.accent
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.semantics { heading() }) {
        IconOrb(icon, accent, size = 34.dp)
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
            color = ControlGlass.Text)
    }
}

@Composable
private fun StateBadge(text: String, color: Color) {
    Text(text, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
        color = color, modifier = Modifier
            .glassSurface(GlassShapes.Pill, GlassTier.Clear, accent = color,
                fill = remember { glassInsetFill() },
                rim = remember(color) { SolidColor(color.copy(alpha = 0.55f)) })
            .padding(horizontal = 8.dp, vertical = 5.dp))
}

private data class NudgeGesture(val start: () -> Unit, val release: () -> Unit)

@Composable
private fun ControlButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: GlassButtonStyle = GlassButtonStyle.Primary,
    enabled: Boolean = true,
    loading: Boolean = false,
    danger: Boolean = false,
    icon: ImageVector? = null,
    minHeight: Dp = 56.dp,
    /** The nudge pad's arrow, drawn above the word. */
    glyph: String? = null,
    accentOverride: Color? = null,
    nudgeGesture: NudgeGesture? = null
) {
    val section = LocalControlsSection.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    if (nudgeGesture != null) {
        val release by rememberUpdatedState(nudgeGesture.release)
        LaunchedEffect(interaction) {
            interaction.interactions.collect { event ->
                if (event is PressInteraction.Release || event is PressInteraction.Cancel) release()
            }
        }
        DisposableEffect(interaction) { onDispose { release() } }
    }
    val reduced = LocalPerformanceProfile.current.reducedEffects
    val scale = if (reduced) rememberUpdatedState(1f) else animateFloatAsState(
        targetValue = if (pressed && enabled && !loading) 0.98f else 1f,
        animationSpec = tween(120), label = "controlPress"
    )
    val primary = style == GlassButtonStyle.Primary
    val accent = accentOverride ?: section.accent
    // An available secondary button is lit by its section's colour (owner, 2026-11-20: available
    // buttons were hard to tell from unavailable ones, which were the same dark maroon).
    val lit = enabled && !primary && !danger
    val fill = remember(accent, danger, primary) {
        Brush.verticalGradient(when {
            danger -> listOf(lerp(ControlGlass.Stop, GarbyColors.Danger, 0.30f).copy(alpha = 0.91f),
                GarbyColors.CrimsonDeep.copy(alpha = 0.84f))
            primary -> listOf(lerp(accent, Color.White, 0.20f).copy(alpha = 0.95f), accent.copy(alpha = 0.91f))
            else -> listOf(lerp(ControlGlass.ButtonTop, accent, 0.24f).copy(alpha = 0.62f),
                lerp(ControlGlass.ButtonBottom, accent, 0.10f).copy(alpha = 0.38f))
        })
    }
    val ink = when {
        !enabled -> ControlGlass.DisabledText
        danger -> Color.White
        primary -> ControlGlass.OnAccent
        else -> ControlGlass.Text
    }
    val iconTint = if (lit) accent else ink
    val leading = if (!enabled) Icons.Rounded.Lock else icon
    val shape = if (glyph != null) GlassShapes.Inner else GlassShapes.Pill
    val touch = if (nudgeGesture != null) {
        Modifier.combinedClickable(interactionSource = interaction, indication = ripple(color = ink),
            enabled = enabled && !loading, role = Role.Button, onClick = onClick,
            onLongClickLabel = "Hold to drive", onLongClick = { if (pressed) nudgeGesture.start() })
    } else {
        Modifier.clickable(interactionSource = interaction, indication = ripple(color = ink),
            enabled = enabled && !loading, role = Role.Button, onClick = onClick)
    }
    val surface = modifier.then(if (reduced) Modifier else Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value })
        .heightIn(min = minHeight)
        .glassSurface(shape, GlassTier.Clear, accent = accent.takeIf { lit }, fill = fill,
            rim = if (lit) remember(accent) { SolidColor(accent.copy(alpha = 0.82f)) } else null,
            enabled = enabled)
        .then(touch)
    if (glyph != null) {
        // The pad: glyph (or lock / progress) over the word, centred in a fixed cell.
        Column(
            surface.padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            when {
                loading -> CircularProgressIndicator(color = ink, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                !enabled -> Icon(Icons.Rounded.Lock, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp))
                else -> Text(glyph, style = MaterialTheme.typography.labelLarge, color = iconTint)
            }
            Spacer(Modifier.height(4.dp))
            Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                color = ink, textAlign = TextAlign.Center)
        }
        return
    }
    Row(
        surface.padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (loading) {
            CircularProgressIndicator(color = ink, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        } else if (leading != null) {
            Icon(leading, contentDescription = null, tint = iconTint, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
            color = ink, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
    }
}

private const val CONTROLS_PREVIEW_NOW = 1_800_000_000_000L

private fun previewControlsState(developer: Boolean) = OperatorUiState(
    status = OperatorStatus(updatedAtMs = CONTROLS_PREVIEW_NOW, supported = true, connected = true,
        emergencyStopped = !developer, ultrasonicEnabled = true, canConfigure = true,
        canRelease = true, canContinue = true, canReverse = true, canReset = true,
        readOnlyAllowed = true, robotState = "IDLE", developerEnabled = developer,
        developerBlocked = if (developer) "" else "Emergency stop is on. Release it on the Controls tab first.",
        developerMessage = "“Forward” finished. Normal safety checks are back on.",
        developerResult = "Motor 1 +400 steps (≈+5.1 cm), motor 2 +400 steps (≈+5.1 cm); gyro turned +0.12°.",
        developerRun = DeveloperRun(known = true, place = RunPlace.Partway, step = 1, done = 420,
            steps = listOf(com.thesis.garby.realtime.RunStep('F', 4000), com.thesis.garby.realtime.RunStep('L', 980)),
            speed = 2351, accel = 4800, message = "“RunStart list” stopped by the emergency stop."),
        message = "Controller settings confirmed"),
    statusLoaded = true, nowMs = CONTROLS_PREVIEW_NOW, online = true, cloudConnected = true
)

@Preview(name = "Controls · red glass", widthDp = 400, heightDp = 1500, showBackground = true)
@Composable
private fun ControlsGlassPreview() {
    GarbyTheme { ControlsContent(previewControlsState(false), { _, _, _ -> }, {}) }
}

@Preview(name = "Developer · rose glass", widthDp = 400, heightDp = 2100, showBackground = true)
@Composable
private fun DeveloperGlassPreview() {
    GarbyTheme { ControlsContent(previewControlsState(true), { _, _, _ -> }, {}, ControlsSection.Developer) }
}

@Preview(name = "Developer · locked", widthDp = 400, heightDp = 900, showBackground = true)
@Composable
private fun DeveloperLockedPreview() {
    GarbyTheme {
        ControlsContent(previewControlsState(true), { _, _, _ -> }, {}, ControlsSection.Developer,
            developerUnlocked = false)
    }
}

@Preview(name = "Danger · amber glass", widthDp = 400, heightDp = 1200, showBackground = true)
@Composable
private fun DangerGlassPreview() {
    val state = previewControlsState(false)
    GarbyTheme {
        ControlsContent(state.copy(status = state.status?.copy(canPowerPi = true, bootStart = false,
            software = "DANGER-20261118", launcherMode = "headless")), { _, _, _ -> }, {}, ControlsSection.Danger)
    }
}

@Preview(name = "Controls · large text", widthDp = 360, heightDp = 1600, fontScale = 1.5f)
@Composable
private fun ControlsLargeTextPreview() {
    GarbyTheme { ControlsContent(previewControlsState(false), { _, _, _ -> }, {}) }
}
