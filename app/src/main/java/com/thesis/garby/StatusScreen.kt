package com.thesis.garby

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Scale
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.thesis.garby.realtime.DeviceStatus
import com.thesis.garby.realtime.GeneralStatus
import com.thesis.garby.realtime.HealthLevel
import com.thesis.garby.realtime.PartStatus
import com.thesis.garby.realtime.ReturnCheck
import com.thesis.garby.realtime.ReturnCommand
import com.thesis.garby.realtime.ReturnProgress
import com.thesis.garby.realtime.ReturnStage
import com.thesis.garby.realtime.ReturnStatus
import com.thesis.garby.realtime.RobotLocation
import com.thesis.garby.realtime.RobotParts
import com.thesis.garby.realtime.RobotState
import com.thesis.garby.realtime.describeReturnFailure
import com.thesis.garby.realtime.evaluateReturnReadiness
import com.thesis.garby.ui.formatAgo
import com.thesis.garby.ui.formatTimeOfDay
import com.thesis.garby.ui.Verdict
import com.thesis.garby.ui.garbyVerdict
import com.thesis.garby.ui.glass.GlassPanel
import com.thesis.garby.ui.glass.GlassScaffold
import com.thesis.garby.ui.glass.GlassTopBar
import com.thesis.garby.ui.glass.IconOrb
import com.thesis.garby.ui.glass.StatusPill
import com.thesis.garby.ui.healthColor
import com.thesis.garby.ui.homePlace
import com.thesis.garby.ui.partLevelLabel
import com.thesis.garby.ui.returnCheckLabel
import com.thesis.garby.ui.returnStageUi
import com.thesis.garby.ui.theme.GarbyColors
import com.thesis.garby.ui.theme.GarbyTheme
import java.util.Locale

/** "Is GARBY OK?" (owner, 2026-12-24): its parts, its last trips and what a trip back still needs. */
@Composable
fun StatusScreen(viewModel: ReturnViewModel, operatorViewModel: OperatorViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val general by operatorViewModel.generalStatus.collectAsStateWithLifecycle()
    StatusContent(state, general)
}

@Composable
fun StatusContent(state: ReturnUiState, general: GeneralStatus) {
    GlassScaffold(
        topBar = { GlassTopBar(title = "Status", subtitle = "Is GARBY OK?") }
    ) { padding ->
        val layoutDirection = LocalLayoutDirection.current
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(
                    start = padding.calculateStartPadding(layoutDirection) + 16.dp,
                    end = padding.calculateEndPadding(layoutDirection) + 16.dp,
                    top = padding.calculateTopPadding() + 4.dp,
                    bottom = padding.calculateBottomPadding() + 20.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "verdict") { VerdictCard(garbyVerdict(general)) }
                general.parts?.let { parts -> item(key = "parts") { PartsCard(parts) } }
                item(key = "trips") { TripsCard(state) }
                // At the Base its first line would be a red cross with nothing wrong.
                if (homePlace(state.status, state.operator) == RobotLocation.PointB) {
                    item(key = "checks") { ReturnChecksCard(state) }
                }
            }
        }
    }
}

@Composable
private fun VerdictCard(verdict: Verdict) {
    val color = healthColor(verdict.level)
    GlassPanel(
        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        glow = color, contentPadding = PaddingValues(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconOrb(levelIcon(verdict.level), color, size = 48.dp)
            Spacer(Modifier.width(14.dp))
            Text(verdict.title, style = MaterialTheme.typography.headlineSmall, color = GarbyColors.TextPrimary,
                modifier = Modifier.weight(1f).semantics { heading() })
        }
        Spacer(Modifier.height(10.dp))
        Text(verdict.advice, style = MaterialTheme.typography.bodyLarge, color = GarbyColors.TextSecondary)
    }
}

@Composable
private fun PartsCard(parts: RobotParts) {
    GlassPanel(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
        CardTitle("GARBY's parts")
        PartRow(Icons.Rounded.Visibility, "Eyes", "See people and things around GARBY", parts.lidar)
        PartRow(Icons.Rounded.Sensors, "Bin and gas sensors", "Measure the trash and the air", parts.sensors)
        PartRow(Icons.Rounded.Memory, "Motor computer", "Carries out what GARBY decides", parts.mcuLink)
        PartRow(Icons.Rounded.Settings, "Motors", "Turn the wheels", parts.motors)
        PartRow(Icons.Rounded.Explore, "Direction sensor", "Keeps GARBY driving straight", parts.mpu)
        PartRow(Icons.Rounded.Scale, "Scale", "Weighs the bin", parts.loadCell)
        PartRow(Icons.Rounded.SimCard, "Text messages", "Send a message when GARBY needs help", parts.sim)
    }
}

@Composable
private fun CardTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, color = GarbyColors.TextPrimary,
        modifier = Modifier.padding(bottom = 6.dp).semantics { heading() })
}

/** While a part works its row says what it is for; otherwise what GARBY reports about it. */
@Composable
private fun PartRow(icon: ImageVector, name: String, purpose: String, part: PartStatus) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 7.dp)
            .semantics(mergeDescendants = true) { stateDescription = partLevelLabel(part.level) }
    ) {
        Icon(icon, contentDescription = null, tint = GarbyColors.TextSecondary, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleSmall, color = GarbyColors.TextPrimary)
            Text(if (part.level == HealthLevel.Ok) purpose else part.detail,
                style = MaterialTheme.typography.bodySmall, color = GarbyColors.TextMuted,
                minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        StatusPill(partLevelLabel(part.level), healthColor(part.level))
    }
}

private fun levelIcon(level: HealthLevel): ImageVector = when (level) {
    HealthLevel.Ok -> Icons.Rounded.CheckCircle
    HealthLevel.Caution -> Icons.Rounded.Info
    HealthLevel.Fault -> Icons.Rounded.ErrorOutline
    HealthLevel.Unknown -> Icons.Rounded.Schedule
}

@Composable
private fun TripsCard(state: ReturnUiState) {
    val locale = LocalConfiguration.current.locales[0]
    GlassPanel(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
        CardTitle("Last trips")
        val arrival = state.status?.lastArrival
        TripLine(
            "Last arrival",
            if (arrival == null) "None reported yet"
            else (if (arrival.point == RobotLocation.PointA) "Base" else "Collection area") + ", " +
                formatAgo((state.nowMs - arrival.confirmedAtMs).coerceAtLeast(0L))
        )
        val progress = state.progress
        TripLine("Last way back to the Base", progress?.let { returnSentence(it, state.nowMs, locale) } ?: "None yet") {
            progress?.let { returnStageUi(it.stage) }?.let { StatusPill(it.label, it.color) }
        }
    }
}

@Composable
private fun TripLine(name: String, text: String, trailing: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleSmall, color = GarbyColors.TextPrimary)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = GarbyColors.TextSecondary)
        }
        Spacer(Modifier.width(8.dp))
        trailing()
    }
}

private fun returnSentence(progress: ReturnProgress, nowMs: Long, locale: Locale): String {
    val command = progress.command
    fun at(time: Long?) = formatTimeOfDay(time ?: command.requestedAtMs, nowMs, locale)
    return when (progress.stage) {
        ReturnStage.WaitingForAcceptance -> "Sent ${at(null)}"
        ReturnStage.NotAccepted -> "Sent ${at(null)}. GARBY did not get it."
        ReturnStage.Returning -> "Started ${at(command.ackAtMs)}"
        ReturnStage.Overdue -> "Started ${at(command.ackAtMs)}. Check where GARBY stands."
        ReturnStage.BackAtBase -> "Arrived ${at(command.doneAtMs)}"
        ReturnStage.Failed -> "${at(command.failedAtMs)}. ${describeReturnFailure(command.reason)}"
        ReturnStage.Unknown -> "Sent ${at(null)}. Check where GARBY stands."
    }
}

@Composable
private fun ReturnChecksCard(state: ReturnUiState) {
    GlassPanel(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
        CardTitle("Can GARBY go back to the Base?")
        state.readiness.results.forEach { result ->
            // The phone's own checks are known before GARBY's report arrives.
            val known = state.statusLoaded || result.check == ReturnCheck.Internet || result.check == ReturnCheck.Cloud
            val (icon, color) = when {
                result.passed -> Icons.Rounded.CheckCircle to GarbyColors.Ok
                known -> Icons.Rounded.Cancel to GarbyColors.Danger
                else -> Icons.Rounded.RadioButtonUnchecked to GarbyColors.TextMuted
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp).semantics(mergeDescendants = true) {
                    stateDescription = if (result.passed) "Yes" else if (known) "No" else "Checking"
                }
            ) {
                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(12.dp))
                Text(returnCheckLabel(result.check), style = MaterialTheme.typography.bodyLarge,
                    color = GarbyColors.TextPrimary, modifier = Modifier.weight(1f))
            }
        }
    }
}

private const val PREVIEW_NOW = 1_763_000_000_000L

@Preview(name = "Status, one part needs help", widthDp = 400, heightDp = 1300, showBackground = true, backgroundColor = 0xFF0B0305)
@Composable
private fun StatusPreview() {
    val ok = PartStatus(HealthLevel.Ok, "Working")
    val status = DeviceStatus(lastSeenMs = PREVIEW_NOW - 9_000L, robotState = RobotState.AtDestination,
        location = RobotLocation.PointB, isReadyToReturn = true, bleConnected = true, lidarHealthy = false,
        sensorSerialConnected = true)
    val progress = ReturnProgress(ReturnCommand(PREVIEW_NOW - 3_600_000L, "op", ReturnStatus.Done,
        doneAtMs = PREVIEW_NOW - 3_400_000L), ReturnStage.BackAtBase, ownRequest = true, ownRequestReplaced = false)
    GarbyTheme {
        StatusContent(
            ReturnUiState(status = status, statusLoaded = true, cloudConnected = true, internetAvailable = true,
                progress = progress, readiness = evaluateReturnReadiness(status, true, true, false, PREVIEW_NOW),
                nowMs = PREVIEW_NOW),
            GeneralStatus(loaded = true, reported = true, piFresh = true, parts = RobotParts(
                PartStatus(HealthLevel.Fault, "Not connected: plug in its USB cable and power"), ok, ok, ok, ok, ok, ok))
        )
    }
}
