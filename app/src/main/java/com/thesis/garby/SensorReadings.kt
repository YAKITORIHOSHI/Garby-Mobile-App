package com.thesis.garby

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Scale
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.thesis.garby.realtime.ConnectionState
import com.thesis.garby.realtime.DeviceUiState
import com.thesis.garby.realtime.ExecutorThresholds
import com.thesis.garby.realtime.HealthLevel
import com.thesis.garby.realtime.LoadLevel
import com.thesis.garby.realtime.RobotPresence
import com.thesis.garby.realtime.SensorKey
import com.thesis.garby.realtime.SensorReading
import com.thesis.garby.realtime.SensorReadingUiState
import com.thesis.garby.realtime.decodeThrottleFlags
import com.thesis.garby.realtime.isUsableBinDistance
import com.thesis.garby.realtime.loadLevel
import com.thesis.garby.realtime.piPowerLevel
import com.thesis.garby.realtime.piTemperatureLevel
import com.thesis.garby.ui.formatAgo
import com.thesis.garby.ui.formatDecimal
import com.thesis.garby.ui.glass.BandBar
import com.thesis.garby.ui.glass.BarBand
import com.thesis.garby.ui.glass.GlassPanel
import com.thesis.garby.ui.glass.IconOrb
import com.thesis.garby.ui.glass.ShimmerPanel
import com.thesis.garby.ui.glass.StatusPill
import com.thesis.garby.ui.healthColor
import com.thesis.garby.ui.theme.GarbyColors
import java.util.Locale

/** The robot's own numbers, for the Developer tab: Home says the same in plain words. */

/** Shared frame of the half-width metric cards, so rows line up. */
@Composable
private fun MetricCard(
    icon: ImageVector,
    title: String,
    accent: Color,
    pill: @Composable () -> Unit,
    footnote: String,
    updated: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    GlassPanel(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = METRIC_CARD_MIN_HEIGHT),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconOrb(icon, accent, size = 28.dp)
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = GarbyColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            content()
            Spacer(Modifier.height(12.dp))
            pill()
        }
        Column(Modifier.padding(top = 10.dp)) {
            Text(
                text = footnote,
                style = MaterialTheme.typography.bodySmall,
                color = GarbyColors.TextMuted,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            if (updated != null) {
                Text(
                    text = updated,
                    style = MaterialTheme.typography.labelSmall,
                    color = GarbyColors.TextSecondary,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

private val METRIC_CARD_MIN_HEIGHT = 264.dp

@Composable
private fun ValueLine(value: String, unit: String) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = GarbyColors.TextPrimary)
        if (unit.isNotBlank()) {
            Spacer(Modifier.width(4.dp))
            Text(
                unit,
                style = MaterialTheme.typography.labelLarge,
                color = GarbyColors.TextSecondary,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }
    }
}

/** Loading, missing or sentinel readings, with the same footprint as a live card. */
@Composable
private fun UnavailableCard(icon: ImageVector, title: String, message: String) {
    MetricCard(
        icon = icon,
        title = title,
        accent = GarbyColors.Neutral,
        pill = { StatusPill("No data", GarbyColors.Neutral, icon = Icons.Rounded.ErrorOutline) },
        footnote = message
    ) {
        Text("—", style = MaterialTheme.typography.headlineMedium, color = GarbyColors.TextMuted)
    }
}

private fun updatedText(reading: SensorReading, nowMs: Long): String =
    if (reading.updatedAtMs > 0L) "Updated ${formatAgo(nowMs - reading.updatedAtMs)}" else "No timestamp"

@Composable
internal fun WeightCard(state: SensorReadingUiState, nowMs: Long) {
    val reading = state.reading
    val level = reading?.value?.let(::loadLevel)
    val title = "Bin weight"
    when {
        state.isLoading -> ShimmerPanel(label = "Loading bin weight", modifier = Modifier.heightIn(min = METRIC_CARD_MIN_HEIGHT))
        reading == null -> UnavailableCard(Icons.Rounded.Scale, title, state.error ?: "No weight reported yet.")
        level == null -> UnavailableCard(
            Icons.Rounded.Scale,
            title,
            "The load cell is not ready (not tared yet, or its readings are invalid)."
        )
        else -> {
            val locale = LocalConfiguration.current.locales[0]
            val (label, color) = when (level) {
                LoadLevel.Light -> "Light" to GarbyColors.Ok
                LoadLevel.Filling -> "Getting heavy" to GarbyColors.Caution
                LoadLevel.AtTrigger -> "At threshold" to GarbyColors.Caution
                LoadLevel.OutOfRange -> "Out of range" to GarbyColors.Danger
            }
            MetricCard(
                icon = Icons.Rounded.Scale,
                title = title,
                accent = if (state.isStale) GarbyColors.Neutral else color,
                pill = { FreshnessPill(state.isStale, label, color) },
                footnote = "Weight threshold is ${formatDecimal(ExecutorThresholds.LOAD_TRIGGER_KG, 1, locale)} kg.",
                updated = updatedText(reading, nowMs)
            ) {
                ValueLine(formatDecimal(reading.value, 2, locale), "kg")
                Spacer(Modifier.height(10.dp))
                BandBar(
                    value = reading.value,
                    maxValue = ExecutorThresholds.LOAD_TRIGGER_KG * 1.25f,
                    bands = listOf(
                        BarBand(ExecutorThresholds.LOAD_CAUTION_KG, GarbyColors.Ok),
                        BarBand(ExecutorThresholds.LOAD_TRIGGER_KG, GarbyColors.Caution),
                        BarBand(ExecutorThresholds.LOAD_TRIGGER_KG * 1.25f, GarbyColors.Danger)
                    )
                )
            }
        }
    }
}

private const val BIN_DISTANCE_SCALE_CM = 100f

@Composable
internal fun BinDistanceCard(
    state: SensorReadingUiState, nowMs: Long, noEcho: Boolean, atFillThreshold: Boolean
) {
    val reading = state.reading
    val title = "Bin distance"
    when {
        state.isLoading -> ShimmerPanel(label = "Loading bin distance", modifier = Modifier.heightIn(min = METRIC_CARD_MIN_HEIGHT))
        reading == null -> UnavailableCard(Icons.Rounded.Straighten, title, state.error ?: "No bin reading yet.")
        noEcho -> MetricCard(
            icon = Icons.Rounded.Straighten,
            title = title,
            accent = GarbyColors.Caution,
            pill = { StatusPill("No echo", GarbyColors.Caution, icon = Icons.Rounded.ErrorOutline) },
            footnote = "The surface may be too close or too far away for a reading.",
            updated = updatedText(reading, nowMs)
        ) {
            Text("—", style = MaterialTheme.typography.headlineMedium, color = GarbyColors.TextMuted)
        }
        !isUsableBinDistance(reading.value) -> UnavailableCard(
            Icons.Rounded.Straighten,
            title,
            "No recent distance from the bin sensor."
        )
        else -> {
            val locale = LocalConfiguration.current.locales[0]
            val color = if (atFillThreshold) GarbyColors.Caution else GarbyColors.Info
            val label = if (atFillThreshold) "At fill threshold" else "Live"
            val threshold = formatDecimal(ExecutorThresholds.BIN_FULL_DISTANCE_CM, 0, locale)
            MetricCard(
                icon = Icons.Rounded.Straighten,
                title = title,
                accent = if (state.isStale) GarbyColors.Neutral else color,
                pill = { FreshnessPill(state.isStale, label, color) },
                footnote = "Fill threshold is $threshold cm or less.",
                updated = updatedText(reading, nowMs)
            ) {
                ValueLine(formatDecimal(reading.value, 2, locale), reading.unit.ifBlank { "cm" })
                Spacer(Modifier.height(10.dp))
                BandBar(
                    value = reading.value,
                    maxValue = BIN_DISTANCE_SCALE_CM,
                    bands = listOf(
                        BarBand(ExecutorThresholds.BIN_FULL_DISTANCE_CM, GarbyColors.Caution),
                        BarBand(BIN_DISTANCE_SCALE_CM, GarbyColors.Info)
                    )
                )
            }
        }
    }
}

@Composable
internal fun GasCard(sensor: SensorKey, state: SensorReadingUiState, nowMs: Long) {
    val reading = state.reading
    val title = sensor.displayName
    val icon = if (sensor == SensorKey.Mq135) Icons.Rounded.Air else Icons.Rounded.Science
    when {
        state.isLoading -> ShimmerPanel(label = "Loading $title", modifier = Modifier.heightIn(min = METRIC_CARD_MIN_HEIGHT))
        reading == null -> UnavailableCard(icon, title, state.error ?: "No reading yet.")
        !reading.value.isFinite() || reading.value < 0f ->
            UnavailableCard(icon, title, "This gas sensor is unavailable.")
        else -> {
            val locale = LocalConfiguration.current.locales[0]
            val raised = ExecutorThresholds.GAS_RAISED.getValue(sensor)
            val high = ExecutorThresholds.GAS_HIGH
            MetricCard(
                icon = icon,
                title = title,
                accent = if (state.isStale) GarbyColors.Neutral else GarbyColors.Info,
                pill = { FreshnessPill(state.isStale, "Live", GarbyColors.Info) },
                footnote = "Raised at ${formatDecimal(raised, 0, locale)}, alarm at ${formatDecimal(high, 0, locale)}. " +
                    "Calibration unverified.",
                updated = updatedText(reading, nowMs)
            ) {
                ValueLine(formatDecimal(reading.value, 0, locale), "")
                Spacer(Modifier.height(10.dp))
                BandBar(
                    value = reading.value,
                    maxValue = high * 1.25f,
                    bands = listOf(
                        BarBand(raised, GarbyColors.Ok),
                        BarBand(high, GarbyColors.Caution),
                        BarBand(high * 1.25f, GarbyColors.Danger)
                    )
                )
            }
        }
    }
}

@Composable
private fun FreshnessPill(stale: Boolean, label: String, color: Color) {
    if (stale) {
        StatusPill("Stale", GarbyColors.Neutral, icon = Icons.Rounded.Schedule)
    } else {
        StatusPill(label, color)
    }
}

internal data class HealthTileUi(
    val icon: ImageVector,
    val title: String,
    val value: String,
    val level: HealthLevel
)

/** Connections and the Pi's own health. GARBY's parts are on the Status tab. */
internal fun healthTiles(state: DeviceUiState): List<HealthTileUi> {
    val status = state.device.status
    val presence = state.presence
    val live = presence == RobotPresence.Live
    // Pi-reported values describe the moment of the last report; when that is old, say so.
    fun piReported(value: String, level: HealthLevel): Pair<String, HealthLevel> =
        if (live) value to level else "Last known: $value" to HealthLevel.Unknown

    val heartbeat = when (presence) {
        RobotPresence.Live -> "Seen ${formatAgo(state.nowMs - (status?.lastSeenMs ?: 0L))}" to HealthLevel.Ok
        RobotPresence.Stale -> "Silent ${formatAgo(state.nowMs - (status?.lastSeenMs ?: 0L)).removeSuffix(" ago")}" to HealthLevel.Fault
        RobotPresence.NeverSeen -> "No reports" to HealthLevel.Unknown
    }
    val cloud = when {
        state.connection is ConnectionState.Connected -> "Connected" to HealthLevel.Ok
        state.connection is ConnectionState.Reconnecting -> "Connecting…" to HealthLevel.Caution
        else -> "Unavailable" to HealthLevel.Fault
    }
    val temperature = piReported(
        status?.cpuTemperatureC?.let { "${formatDecimal(it, 0, Locale.ROOT)} °C" } ?: "Not reported",
        piTemperatureLevel(status?.cpuTemperatureC)
    )
    val flags = status?.throttledFlags
    val conditions = decodeThrottleFlags(flags)
    val power = piReported(
        when {
            flags == null -> "Not reported"
            flags == 0L -> "Normal"
            else -> (conditions.firstOrNull { it.activeNow } ?: conditions.firstOrNull())?.label
                ?: "Flags 0x${flags.toString(16)}"
        },
        piPowerLevel(flags)
    )

    return listOf(
        HealthTileUi(Icons.Rounded.MonitorHeart, "Pi heartbeat", heartbeat.first, heartbeat.second),
        HealthTileUi(Icons.Rounded.Cloud, "Cloud", cloud.first, cloud.second),
        HealthTileUi(
            if (state.internetAvailable) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
            "Phone internet",
            if (state.internetAvailable) "Online" else "Offline",
            if (state.internetAvailable) HealthLevel.Ok else HealthLevel.Fault
        ),
        HealthTileUi(Icons.Rounded.Thermostat, "Pi temperature", temperature.first, temperature.second),
        HealthTileUi(Icons.Rounded.Bolt, "Pi power", power.first, power.second)
    )
}

@Composable
internal fun HealthTile(tile: HealthTileUi) {
    val color = healthColor(tile.level)
    GlassPanel(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { stateDescription = tile.value },
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconOrb(tile.icon, color, size = 32.dp)
            Spacer(Modifier.weight(1f))
            Icon(
                imageVector = when (tile.level) {
                    HealthLevel.Ok -> Icons.Rounded.CheckCircle
                    HealthLevel.Caution -> Icons.Rounded.Info
                    HealthLevel.Fault -> Icons.Rounded.ErrorOutline
                    HealthLevel.Unknown -> Icons.Rounded.Schedule
                },
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(tile.title, style = MaterialTheme.typography.labelMedium, color = GarbyColors.TextMuted, maxLines = 1)
        Text(
            tile.value,
            style = MaterialTheme.typography.titleSmall,
            color = GarbyColors.TextPrimary,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
