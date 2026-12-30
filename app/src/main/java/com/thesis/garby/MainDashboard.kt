package com.thesis.garby

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.thesis.garby.realtime.ConnectionState
import com.thesis.garby.realtime.DeviceStatus
import com.thesis.garby.realtime.DeviceStatusUiState
import com.thesis.garby.realtime.DeviceUiState
import com.thesis.garby.realtime.DeviceViewModel
import com.thesis.garby.realtime.ExecutorThresholds
import com.thesis.garby.realtime.OperatorAction
import com.thesis.garby.realtime.OperatorStatus
import com.thesis.garby.realtime.RobotLocation
import com.thesis.garby.realtime.RobotPresence
import com.thesis.garby.realtime.RobotState
import com.thesis.garby.realtime.RouteStatus
import com.thesis.garby.realtime.SensorReading
import com.thesis.garby.realtime.SensorReadingUiState
import com.thesis.garby.realtime.Severity
import com.thesis.garby.realtime.disposalBlockReason
import com.thesis.garby.realtime.disposalMessage
import com.thesis.garby.realtime.parseTripProgress
import com.thesis.garby.realtime.resolveRobotActivity
import com.thesis.garby.ui.BinGauge
import com.thesis.garby.ui.GasDial
import com.thesis.garby.ui.HallwayMap
import com.thesis.garby.ui.HomeAction
import com.thesis.garby.ui.HomeTripState
import com.thesis.garby.ui.ScaleDial
import com.thesis.garby.ui.SectionIndicator
import com.thesis.garby.ui.TriggerUi
import com.thesis.garby.ui.TripSteps
import com.thesis.garby.ui.airIndicator
import com.thesis.garby.ui.binIndicator
import com.thesis.garby.ui.binTriggers
import com.thesis.garby.ui.formatAgo
import com.thesis.garby.ui.formatTimeOfDay
import com.thesis.garby.ui.gasSummary
import com.thesis.garby.ui.gasTriggers
import com.thesis.garby.ui.glass.GlassButton
import com.thesis.garby.ui.glass.GlassButtonStyle
import com.thesis.garby.ui.glass.GlassDialog
import com.thesis.garby.ui.glass.GlassIconButton
import com.thesis.garby.ui.glass.GlassPanel
import com.thesis.garby.ui.glass.GlassScaffold
import com.thesis.garby.ui.glass.GlassShapes
import com.thesis.garby.ui.glass.GlassTier
import com.thesis.garby.ui.glass.GlassTopBar
import com.thesis.garby.ui.glass.IconOrb
import com.thesis.garby.ui.glass.LogoBadge
import com.thesis.garby.ui.glass.ShimmerPanel
import com.thesis.garby.ui.glass.StatusDot
import com.thesis.garby.ui.glass.StatusPill
import com.thesis.garby.ui.hasFreshBinNoEcho
import com.thesis.garby.ui.homeAction
import com.thesis.garby.ui.homePlace
import com.thesis.garby.ui.homeRequest
import com.thesis.garby.ui.homeTrip
import com.thesis.garby.ui.nextStepText
import com.thesis.garby.ui.isTrip
import com.thesis.garby.ui.returnNews
import com.thesis.garby.ui.severityColor
import com.thesis.garby.ui.stopChoices
import com.thesis.garby.ui.tripSign
import com.thesis.garby.ui.theme.GarbyColors
import com.thesis.garby.ui.theme.GarbyTheme

@Composable
fun MainDashboard(
    returnViewModel: ReturnViewModel,
    operatorViewModel: OperatorViewModel,
    onHelp: () -> Unit,
    onSignOut: () -> Unit,
    deviceViewModel: DeviceViewModel = viewModel()
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, deviceViewModel) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            deviceViewModel.observeWhileVisible()
        }
    }
    val state by deviceViewModel.uiState.collectAsStateWithLifecycle()
    val summary by returnViewModel.summary.collectAsStateWithLifecycle()
    val controls by operatorViewModel.homeControls.collectAsStateWithLifecycle()
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }

    DashboardContent(
        state = state,
        summary = summary,
        controls = controls,
        onSignOut = { confirmSignOut = true },
        onHelp = onHelp,
        onManualDisposal = deviceViewModel::requestDisposal,
        onReturn = returnViewModel::requestReturn,
        onRequest = operatorViewModel::send
    )

    if (confirmSignOut) {
        SignOutDialog(
            onConfirm = {
                confirmSignOut = false
                onSignOut()
            },
            onDismiss = { confirmSignOut = false }
        )
    }
}

/**
 * Everything a janitor does, in one place (owner, 2026-12-24): where GARBY is, what to do next,
 * the bin, the air and switching GARBY off. The technical side is on the Developer tab.
 */
@Composable
fun DashboardContent(
    state: DeviceUiState,
    summary: ReturnSummary,
    onSignOut: () -> Unit,
    controls: HomeControls = HomeControls(),
    onHelp: () -> Unit = {},
    onManualDisposal: () -> Unit = {},
    onReturn: () -> Unit = {},
    onRequest: (OperatorAction) -> Unit = {}
) {
    var confirming by rememberSaveable { mutableStateOf<HomeAction?>(null) }
    var asking by rememberSaveable { mutableStateOf<OperatorAction?>(null) }
    val disposalBlocked = disposalBlockReason(state.device.status, state.cloudConnected,
        state.internetAvailable, state.disposal, state.nowMs, state.operator, state.operatorLoaded)
    val action = homeAction(homePlace(state.device.status, state.operator),
        emergencyStopped = state.operator?.emergencyStopped == true,
        underway = (RobotState.fromWire(state.operator?.robotState) ?: state.device.status?.robotState).isTrip)
    val (subtitle, subtitleColor) = onlineSubtitle(state)
    GlassScaffold(
        topBar = {
            GlassTopBar(
                title = "GARBY",
                subtitle = subtitle,
                subtitleColor = subtitleColor,
                navigationIcon = {
                    LogoBadge(size = 44.dp, ring = 2.dp, modifier = Modifier.padding(start = 2.dp))
                },
                actions = {
                    GlassIconButton(
                        icon = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = "Sign out",
                        onClick = onSignOut
                    )
                }
            )
        }
    ) { padding ->
        val layoutDirection = LocalLayoutDirection.current
        val cardScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        // One column on a phone, two on a tablet or a phone on its side.
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 320.dp * cardScale),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = padding.calculateStartPadding(layoutDirection) + 16.dp,
                end = padding.calculateEndPadding(layoutDirection) + 16.dp,
                top = padding.calculateTopPadding() + 4.dp,
                bottom = padding.calculateBottomPadding() + 20.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            connectivityIssue(state)?.let { issue ->
                fullWidth("connectivity") { ConnectivityBanner(issue) }
            }
            fullWidth("trip") { TripCard(state) }
            fullWidth("next") {
                NextStepCard(action, state, summary, disposalBlocked, controls,
                    onTrip = { confirming = action }, onRequest = { asking = it }, onHelp = onHelp)
            }
            item(key = "bin", contentType = "bin") { BinCard(state) }
            item(key = "air", contentType = "air") { AirCard(state) }
            item(key = "power", contentType = "power") { PowerCard(controls) { asking = it } }
            fullWidth("footer") { Footer() }
        }
    }
    val onDismiss = { confirming = null }
    when (confirming) {
        HomeAction.Go -> HomeConfirmDialog(
            "Go to the Collection area?",
            "GARBY will drive from the Base to the Collection area. Make sure its way is clear " +
                "and the bag is fitted. Stay nearby while it drives.",
            "Go to the Collection area",
            enabled = action == HomeAction.Go && disposalBlocked == null,
            blockedReason = disposalBlocked,
            onConfirm = {
                confirming = null
                onManualDisposal()
            },
            onDismiss = onDismiss
        )
        HomeAction.Return -> HomeConfirmDialog("Return to Base?",
            "GARBY will drive from the Collection area to the Base. Check that the bag is fitted " +
                "and everyone is clear. Stay nearby while it drives.",
            "Return to Base",
            enabled = action == HomeAction.Return && summary.canSend,
            blockedReason = summary.blockedReason,
            onConfirm = {
                confirming = null
                onReturn()
            },
            onDismiss = onDismiss
        )
        else -> Unit
    }
    asking?.let { request ->
        val words = homeRequest(request, endsTrip = stopChoices(state.operator).size > 1)
        val blocked = controls.blocked[request]
        HomeConfirmDialog(words.title, words.body, words.button, enabled = blocked == null, blockedReason = blocked,
            onConfirm = {
                asking = null
                onRequest(request)
            },
            onDismiss = { asking = null }
        )
    }
}

@Composable
private fun HomeConfirmDialog(
    title: String,
    body: String,
    confirm: String,
    enabled: Boolean,
    blockedReason: String?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    GlassDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, color = GarbyColors.TextPrimary,
                modifier = Modifier.semantics { heading() })
            Text(body, style = MaterialTheme.typography.bodyMedium, color = GarbyColors.TextSecondary)
            if (!enabled) {
                Text(blockedReason ?: "This action is no longer available.",
                    style = MaterialTheme.typography.bodySmall, color = GarbyColors.Caution)
            }
            Spacer(Modifier.height(2.dp))
            GlassButton(confirm, onClick = onConfirm, enabled = enabled, modifier = Modifier.fillMaxWidth())
            GlassButton("Cancel", onClick = onDismiss, style = GlassButtonStyle.Secondary,
                modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun NextStepCard(
    action: HomeAction,
    state: DeviceUiState,
    summary: ReturnSummary,
    disposalBlocked: String?,
    controls: HomeControls,
    onTrip: () -> Unit,
    onRequest: (OperatorAction) -> Unit,
    onHelp: () -> Unit
) {
    val operator = state.operator
    val choices = stopChoices(operator)
    GlassPanel(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
        Text("What to do next", style = MaterialTheme.typography.titleLarge,
            color = GarbyColors.TextPrimary, modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(6.dp))
        Text(
            nextStepText(action, operator,
                phoneOnline = state.internetAvailable && state.connection !is ConnectionState.Disconnected,
                // Before the first report nothing is known to be wrong.
                garbyReports = state.device.status == null || state.presence == RobotPresence.Live),
            style = MaterialTheme.typography.bodyLarge, color = GarbyColors.TextSecondary, minLines = 2
        )
        // One line of news under the buttons keeps its place, so the card does not jump (2026-11-20).
        val news = when (action) {
            HomeAction.Go -> {
                TripButton("Go to the Collection area", disposalBlocked == null, state.disposal.submitting, onTrip)
                disposalBlocked ?: state.disposal.notice ?: disposalMessage(
                    state.disposal.command?.takeIf { state.nowMs - it.requestedAtMs < 120_000L }, state.nowMs)
            }
            HomeAction.Return -> {
                TripButton("Return to Base", summary.canSend, summary.submitting, onTrip)
                HomeButton("How to change the bag", onHelp, icon = Icons.AutoMirrored.Rounded.HelpOutline)
                returnNews(summary, state.nowMs)
            }
            HomeAction.AfterStop -> {
                choices.forEachIndexed { index, choice ->
                    if (index == 0) TripButton(homeRequest(choice, choices.size > 1).button,
                        controls.blocked[choice] == null, controls.sending == choice) { onRequest(choice) }
                    else HomeButton(homeRequest(choice, choices.size > 1).button, { onRequest(choice) },
                        enabled = controls.blocked[choice] == null, loading = controls.sending == choice)
                }
                if (homePlace(state.device.status, operator) == RobotLocation.PointB) {
                    HomeButton("How to change the bag", onHelp, icon = Icons.AutoMirrored.Rounded.HelpOutline)
                }
                controls.outcome?.takeIf { controls.last in choices } ?: choices.firstNotNullOfOrNull { controls.blocked[it] }
            }
            HomeAction.Wait, HomeAction.AskSupervisor -> return@GlassPanel
        }
        News(news)
    }
}

/** What stands in the way, or what became of the last request: always the same two lines. */
@Composable
private fun News(text: String?) {
    Text(text.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = GarbyColors.Caution,
        minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 10.dp).semantics { liveRegion = LiveRegionMode.Polite })
}

@Composable
private fun TripButton(text: String, enabled: Boolean, loading: Boolean, onClick: () -> Unit) {
    GlassButton(text, onClick = onClick, enabled = enabled, loading = loading,
        modifier = Modifier.fillMaxWidth().padding(top = 14.dp))
}

@Composable
private fun HomeButton(
    text: String, onClick: () -> Unit, enabled: Boolean = true, loading: Boolean = false, icon: ImageVector? = null
) {
    GlassButton(text, onClick = onClick, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), style = GlassButtonStyle.Secondary,
        enabled = enabled, loading = loading, icon = icon)
}

private fun LazyGridScope.fullWidth(key: String, contentType: String = key, content: @Composable () -> Unit) {
    item(key = key, contentType = contentType, span = { GridItemSpan(maxLineSpan) }) { content() }
}

private fun onlineSubtitle(state: DeviceUiState): Pair<String, Color> = when {
    !state.internetAvailable -> "This phone is offline" to GarbyColors.Danger
    state.connection is ConnectionState.Reconnecting -> "Connecting…" to GarbyColors.Caution
    state.connection !is ConnectionState.Connected -> "No connection" to GarbyColors.Danger
    state.presence == RobotPresence.Live -> "GARBY is online" to GarbyColors.Ok
    else -> "GARBY is offline" to GarbyColors.Danger
}

private data class ConnectivityIssue(
    val icon: ImageVector,
    val title: String,
    val text: String,
    val color: Color
)

private fun connectivityIssue(state: DeviceUiState): ConnectivityIssue? = when {
    !state.internetAvailable -> ConnectivityIssue(
        Icons.Rounded.WifiOff,
        "This phone is offline",
        "What you see here is the last information it got.",
        GarbyColors.Danger
    )
    state.connection is ConnectionState.Disconnected -> ConnectivityIssue(
        Icons.Rounded.CloudOff,
        "No connection to GARBY",
        "The app keeps trying by itself. Check the internet if this stays.",
        GarbyColors.Danger
    )
    else -> null
}

@Composable
private fun ConnectivityBanner(issue: ConnectivityIssue) {
    GlassPanel(
        modifier = Modifier.fillMaxWidth(),
        glow = issue.color,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconOrb(issue.icon, issue.color)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(issue.title, style = MaterialTheme.typography.titleSmall, color = GarbyColors.TextPrimary)
                Text(issue.text, style = MaterialTheme.typography.bodySmall, color = GarbyColors.TextSecondary)
            }
        }
    }
}

/** GARBY on its hallway, with what it is doing, the way left and about how long it takes. */
@Composable
private fun TripCard(state: DeviceUiState) {
    val status = state.device.status
    if (state.device.isLoading && status == null) {
        ShimmerPanel(label = "Loading where GARBY is", modifier = Modifier.fillMaxWidth())
        return
    }
    val online = state.internetAvailable && state.cloudConnected
    val activity = resolveRobotActivity(state.operator, state.operatorLoaded, state.nowMs,
        state.internetAvailable, state.cloudConnected)
    val trip = homeTrip(status, state.operator, activity, state.nowMs, online)
    val accent = when (trip.state) {
        HomeTripState.Live, HomeTripState.Parked -> GarbyColors.Ok
        HomeTripState.Held -> GarbyColors.Caution
        HomeTripState.Stopped -> GarbyColors.Danger
        HomeTripState.LastReported, HomeTripState.Waiting -> GarbyColors.Neutral
    }
    GlassPanel(
        modifier = Modifier.fillMaxWidth(),
        shape = GlassShapes.Hero,
        glow = accent.takeIf { trip.state == HomeTripState.Live },
        contentPadding = PaddingValues(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                lastReport(state), style = MaterialTheme.typography.bodySmall, color = GarbyColors.TextSecondary,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
            )
            when {
                trip.state == HomeTripState.Live && trip.animate -> StatusPill("Driving", GarbyColors.Ok)
                trip.state == HomeTripState.Live -> StatusPill("Turning", GarbyColors.Ok)
                trip.state == HomeTripState.Held -> StatusPill("Waiting", GarbyColors.Caution)
                trip.state == HomeTripState.Stopped -> StatusPill("Stopped", GarbyColors.Danger)
                trip.state == HomeTripState.Parked -> StatusPill("Parked", GarbyColors.Ok)
                trip.pose == null -> StatusPill("Place not known", GarbyColors.Neutral)
                state.presence == RobotPresence.Live && online -> StatusPill("Last place", GarbyColors.Neutral)
                else -> StatusPill("Offline", GarbyColors.Danger)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconOrb(tripSign(trip.move), accent, size = 52.dp)
            Spacer(Modifier.width(12.dp))
            Text(
                trip.title, style = MaterialTheme.typography.headlineSmall, color = GarbyColors.TextPrimary,
                modifier = Modifier.weight(1f).semantics {
                    heading()
                    liveRegion = LiveRegionMode.Polite
                }
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            trip.detail, style = MaterialTheme.typography.bodyLarge,
            color = if (trip.state == HomeTripState.Held || trip.state == HomeTripState.Stopped) GarbyColors.Caution
                else GarbyColors.TextSecondary,
            // On a trip the words change often: two lines keep the map from jumping.
            minLines = if (trip.step == null) 1 else 2, maxLines = 2, overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(12.dp))
        GlassPanel(
            modifier = Modifier.fillMaxWidth(), tier = GlassTier.Clear, shape = GlassShapes.Inner,
            contentPadding = PaddingValues(0.dp)
        ) {
            HallwayMap(trip, accent)
        }
        trip.step?.let {
            Spacer(Modifier.height(14.dp))
            TripSteps(it, accent)
        }
        val last = status?.lastArrival?.takeIf { it.confirmedAtMs > 0L }
        val locale = LocalConfiguration.current.locales[0]
        val (fact, figure) = when {
            last != null && trip.state == HomeTripState.Parked && last.point == homePlace(status, state.operator) ->
                "Arrived" to formatTimeOfDay(last.confirmedAtMs, state.nowMs, locale)
            trip.distance.isNotEmpty() -> trip.distance to trip.time
            // Nothing says how far it is: where it was for certain, and when.
            last != null -> "Last arrived at the ${if (last.point == RobotLocation.PointA) "Base" else "Collection area"}" to
                formatAgo((state.nowMs - last.confirmedAtMs).coerceAtLeast(0L))
            else -> return@GlassPanel
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(fact, style = MaterialTheme.typography.titleLarge, color = GarbyColors.TextPrimary, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Text(figure, style = MaterialTheme.typography.titleLarge, color = accent)
        }
    }
}

private fun lastReport(state: DeviceUiState): String {
    val seen = state.device.status?.lastSeenMs ?: 0L
    return if (seen > 0L) "Reported ${formatAgo(state.nowMs - seen)}" else "GARBY has not reported yet"
}

/** The head of a card: its symbol, its name and, in large letters, how it is. */
@Composable
private fun CardHead(icon: ImageVector, name: String, indicator: SectionIndicator) {
    val color = indicator.severity?.let(::severityColor) ?: GarbyColors.Neutral
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconOrb(icon, color, size = 44.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.labelLarge, color = GarbyColors.TextSecondary,
                modifier = Modifier.semantics { heading() })
            Text(indicator.label, style = MaterialTheme.typography.titleLarge, color = color)
        }
    }
}

@Composable
private fun BinCard(state: DeviceUiState) {
    val (level, weight) = binTriggers(state, LocalConfiguration.current.locales[0])
    GlassPanel(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
        CardHead(Icons.Rounded.DeleteOutline, "Bin", binIndicator(state))
        Gauges(
            { BinGauge(level.value, state.hasFreshBinNoEcho(), triggerColor(level), dialBands(level)); GaugeText(level) },
            { ScaleDial(weight.value, ExecutorThresholds.LOAD_TRIGGER_KG, dialBands(weight)); GaugeText(weight) }
        )
        GaugeRule("When a limit is reached for 10 seconds, GARBY sounds its alarm and leaves the Base by itself.")
    }
}

@Composable
private fun GaugeText(trigger: TriggerUi) {
    Spacer(Modifier.height(10.dp))
    Text(trigger.name, style = MaterialTheme.typography.bodySmall, color = GarbyColors.TextSecondary)
    Text(trigger.shown, style = MaterialTheme.typography.headlineMedium,
        color = if (trigger.value == null) GarbyColors.TextMuted else GarbyColors.TextPrimary)
    StateWord(trigger)
    Spacer(Modifier.height(4.dp))
    // A number stays on one line with its unit.
    Text(trigger.left.replace(Regex("(?<=\\d) "), "\u00A0"), style = MaterialTheme.typography.bodySmall, color = GarbyColors.TextSecondary)
    Spacer(Modifier.height(4.dp))
    Text(trigger.rule, style = MaterialTheme.typography.bodySmall, color = GarbyColors.TextMuted)
}

@Composable
private fun AirCard(state: DeviceUiState) {
    val indicator = airIndicator(state)
    val gases = gasTriggers(state, LocalConfiguration.current.locales[0])
    GlassPanel(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
        CardHead(Icons.Rounded.Air, "Air near the bin", indicator)
        if (indicator.severity == Severity.High) {
            Spacer(Modifier.height(10.dp))
            Text("Keep people away, open the windows and tell the supervisor.",
                style = MaterialTheme.typography.bodyMedium, color = GarbyColors.TextPrimary)
        }
        Gauges(*gases.map<TriggerUi, @Composable ColumnScope.() -> Unit> { gas -> { GasTile(gas) } }.toTypedArray(), padding = 6.dp)
        Spacer(Modifier.height(12.dp))
        Text(gasSummary(gases), style = MaterialTheme.typography.bodyMedium, color = GarbyColors.TextPrimary)
        GaugeRule("GARBY sounds its alarm and leaves the Base by itself when one sensor is at its alarm limit, " +
            "or all three are raised, for 10 seconds. The sensors warm up for 3 minutes after GARBY starts " +
            "and do not count until then.")
    }
}

/** The name of a gas sensor is "Methane (MQ4)": the gas, and under it the part. */
@Composable
private fun ColumnScope.GasTile(gas: TriggerUi) {
    Box(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 120.dp).fillMaxWidth().aspectRatio(1.24f),
        contentAlignment = Alignment.BottomCenter) {
        GasDial(gas.value, dialBands(gas), Modifier.fillMaxSize())
        Text(gas.shown, style = MaterialTheme.typography.titleLarge, maxLines = 1, modifier = Modifier.padding(bottom = 10.dp),
            color = if (gas.value == null) GarbyColors.TextMuted else GarbyColors.TextPrimary)
    }
    Column(Modifier.align(Alignment.CenterHorizontally), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(gas.name.substringBefore(" ("), style = MaterialTheme.typography.labelMedium, color = GarbyColors.TextPrimary, maxLines = 1)
        StateWord(gas)
        Spacer(Modifier.height(4.dp))
        val (raised, high) = gas.scale.map { it.first.toInt() }
        for (line in listOf(gas.name.substringAfter("(").trimEnd(')'), "Raised $raised", "Alarm $high")) {
            Text(line, style = MaterialTheme.typography.bodySmall, color = GarbyColors.TextMuted, maxLines = 1)
        }
    }
}

@Composable
private fun StateWord(trigger: TriggerUi) {
    val color = triggerColor(trigger)
    Row(verticalAlignment = Alignment.CenterVertically) {
        StatusDot(color, size = 8.dp)
        Spacer(Modifier.width(6.dp))
        Text(trigger.word, style = MaterialTheme.typography.titleSmall, color = color, maxLines = 1)
    }
}

private fun triggerColor(trigger: TriggerUi) = trigger.severity?.let(::severityColor) ?: GarbyColors.Neutral

private fun dialBands(trigger: TriggerUi) = trigger.scale.map { (upper, severity) -> upper to severityColor(severity) }

/** Side by side, or under each other when the phone's letters are large. */
@Composable
private fun Gauges(vararg gauges: @Composable ColumnScope.() -> Unit, padding: Dp = 12.dp) {
    val tile: @Composable (Modifier, @Composable ColumnScope.() -> Unit) -> Unit = { modifier, gauge ->
        GlassPanel(modifier.semantics(mergeDescendants = true) {}, tier = GlassTier.Clear, shape = GlassShapes.Inner,
            contentPadding = PaddingValues(horizontal = padding, vertical = 12.dp), content = gauge)
    }
    Spacer(Modifier.height(14.dp))
    if (LocalDensity.current.fontScale > 1.3f) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { gauges.forEach { tile(Modifier.fillMaxWidth(), it) } }
    } else {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            gauges.forEach { tile(Modifier.weight(1f).fillMaxHeight(), it) }
        }
    }
}

@Composable
private fun GaugeRule(text: String) {
    Spacer(Modifier.height(8.dp))
    Text(text, style = MaterialTheme.typography.bodySmall, color = GarbyColors.TextSecondary)
}

@Composable
private fun PowerCard(controls: HomeControls, onRequest: (OperatorAction) -> Unit) {
    GlassPanel(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
        CardHead(Icons.Rounded.PowerSettingsNew, "Power", SectionIndicator("Switching GARBY off"))
        Spacer(Modifier.height(10.dp))
        Text("Always turn GARBY off here before you use its power switch.",
            style = MaterialTheme.typography.bodyMedium, color = GarbyColors.TextSecondary)
        val buttons = listOf(OperatorAction.PiShutdown, OperatorAction.PiReboot)
        buttons.forEach { request ->
            HomeButton(homeRequest(request).button, { onRequest(request) },
                enabled = controls.blocked[request] == null, loading = controls.sending == request,
                icon = if (request == OperatorAction.PiShutdown) Icons.Rounded.PowerSettingsNew else Icons.Rounded.RestartAlt)
        }
        News(controls.outcome?.takeIf { controls.last in buttons } ?: buttons.firstNotNullOfOrNull { controls.blocked[it] })
    }
}

@Composable
private fun Footer() {
    Text(
        text = "GARBY's own sensors decide when it may move. This app needs the internet, so keep the " +
            "STOP on the robot within reach too.",
        style = MaterialTheme.typography.bodySmall,
        color = GarbyColors.TextMuted,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    )
}

@Composable
private fun SignOutDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    GlassDialog(onDismissRequest = onDismiss) {
        Text("Sign out?", style = MaterialTheme.typography.headlineSmall, color = GarbyColors.TextPrimary)
        Spacer(Modifier.height(10.dp))
        Text(
            "You need to press Start Garby again to use the app, and its messages stop until then. " +
                "A trip that GARBY is on goes on.",
            style = MaterialTheme.typography.bodyMedium,
            color = GarbyColors.TextSecondary
        )
        Spacer(Modifier.height(22.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassButton(
                text = "Cancel",
                onClick = onDismiss,
                style = GlassButtonStyle.Secondary,
                modifier = Modifier.weight(1f)
            )
            GlassButton(text = "Sign out", onClick = onConfirm, modifier = Modifier.weight(1f))
        }
    }
}

private const val PREVIEW_NOW = 1_763_000_000_000L

private fun previewReading(value: Float, unit: String, ageMs: Long = 6_000L) = SensorReadingUiState(
    reading = SensorReading(value, unit, "", PREVIEW_NOW - ageMs),
    isLoading = false,
    isStale = false
)

internal fun previewDeviceState(robotState: RobotState = RobotState.AtDestination) = DeviceUiState(
    connection = ConnectionState.Connected,
    internetAvailable = true,
    level = previewReading(48.2f, "cm"),
    weight = previewReading(2.35f, "kg", ageMs = 25_000L),
    mq135 = previewReading(412f, "ppm"),
    mq137 = previewReading(128f, "ppm"),
    mq4 = previewReading(236f, "ppm"),
    device = DeviceStatusUiState(
        status = DeviceStatus(
            lastSeenMs = PREVIEW_NOW - 12_000L,
            robotState = robotState,
            location = if (robotState == RobotState.AtDestination) RobotLocation.PointB else null,
            isReadyToReturn = robotState == RobotState.AtDestination,
            cpuTemperatureC = 54.3f,
            thermalWarning = false,
            throttledFlags = 0x50000L,
            bleConnected = true,
            lidarHealthy = true,
            sensorSerialConnected = true
        ),
        isLoading = false,
        isStale = false
    ),
    nowMs = PREVIEW_NOW
)

private fun previewOperator(robotState: String, place: RobotLocation, stopped: Boolean = false) = OperatorStatus(
    updatedAtMs = PREVIEW_NOW, supported = true, connected = true, robotState = robotState,
    emergencyStopped = stopped, canContinue = stopped, canReverse = stopped, canRelease = stopped,
    alarm = "", route = RouteStatus(place = place),
    trip = parseTripProgress(mapOf(
        "direction" to "OF", "step" to 2, "count" to 5, "op" to "H",
        "current" to true, "position" to 453, "reportedAt" to PREVIEW_NOW
    )).takeIf { place == RobotLocation.InTransit }
)

@Preview(name = "Home, at the Collection area", widthDp = 400, heightDp = 1500, showBackground = true, backgroundColor = 0xFF0B0305)
@Composable
private fun DashboardPreview() {
    GarbyTheme {
        DashboardContent(
            state = previewDeviceState().copy(operatorLoaded = true,
                operator = previewOperator("AT_DESTINATION", RobotLocation.PointB)),
            summary = ReturnSummary(canSend = true),
            onSignOut = {}
        )
    }
}

@Preview(name = "Home, driving", widthDp = 400, heightDp = 900, showBackground = true, backgroundColor = 0xFF0B0305)
@Composable
private fun DashboardDrivingPreview() {
    GarbyTheme {
        DashboardContent(
            state = previewDeviceState(RobotState.Outbound).copy(operatorLoaded = true,
                operator = previewOperator("OUTBOUND", RobotLocation.InTransit)),
            summary = ReturnSummary(),
            onSignOut = {}
        )
    }
}

@Preview(name = "Home, after the red STOP", widthDp = 400, heightDp = 900, showBackground = true, backgroundColor = 0xFF0B0305)
@Composable
private fun DashboardStoppedPreview() {
    GarbyTheme {
        DashboardContent(
            state = previewDeviceState(RobotState.Outbound).copy(operatorLoaded = true,
                operator = previewOperator("IDLE", RobotLocation.InTransit, stopped = true)),
            summary = ReturnSummary(),
            controls = HomeControls(blocked = emptyMap()),
            onSignOut = {}
        )
    }
}

@Preview(name = "Trip card, every state", widthDp = 360, heightDp = 3300, showBackground = true, backgroundColor = 0xFF0B0305)
@Composable
private fun TripStatesPreview() {
    fun trip(direction: String, step: Int, op: String, position: Int, hold: String = "", stopped: Boolean = false) =
        previewDeviceState(if (direction == "OF") RobotState.Outbound else RobotState.Returning).copy(
            operatorLoaded = true,
            operator = previewOperator(if (stopped) "IDLE" else if (direction == "OF") "OUTBOUND" else "RETURNING",
                RobotLocation.InTransit, stopped).copy(motionHold = hold, trip = parseTripProgress(mapOf("direction" to direction,
                "step" to step, "count" to 5, "op" to op, "current" to true, "position" to position, "reportedAt" to PREVIEW_NOW))))
    val unknown = previewDeviceState(RobotState.Unknown).let {
        it.copy(operatorLoaded = true, operator = previewOperator("UNKNOWN", RobotLocation.InTransit).copy(connected = false, trip = null))
    }
    GarbyTheme {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            for (state in listOf(trip("OF", 2, "H", 453), trip("RF", 1, "L", 13), trip("OF", 2, "H", 700, "Front clearance blocked (0.62 m)"),
                trip("OF", 4, "K", 990), trip("RF", 2, "H", 300, stopped = true), unknown, previewDeviceState())) TripCard(state)
        }
    }
}

@Preview(name = "Sensors, every state", widthDp = 360, heightDp = 3300, showBackground = true, backgroundColor = 0xFF0B0305)
@Composable
private fun SensorStatesPreview() {
    val state = previewDeviceState()
    val old = SensorReadingUiState(SensorReading(1.2f, "", "", PREVIEW_NOW - 26 * 86_400_000L), isLoading = false, isStale = true)
    GarbyTheme {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BinCard(state.copy(level = previewReading(95f, "cm"), weight = previewReading(1.4f, "kg")))
            BinCard(state.copy(level = previewReading(38f, "cm"), weight = previewReading(4.3f, "kg")))
            BinCard(state.copy(level = previewReading(134f, "cm"), weight = old))
            BinCard(state.copy(weight = previewReading(3.4f, "kg"), level = SensorReadingUiState(
                SensorReading(999f, "cm", "", PREVIEW_NOW, noEcho = true), isLoading = false, isStale = false)))
            AirCard(state.copy(mq4 = previewReading(215f, ""), mq137 = previewReading(556f, ""), mq135 = previewReading(281f, "")))
            AirCard(state.copy(mq4 = previewReading(612f, ""), mq137 = previewReading(812f, ""), mq135 = old))
        }
    }
}
