package com.thesis.garby

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.repeatOnLifecycle
import com.thesis.garby.realtime.FRONT_RANGE_BEARINGS
import com.thesis.garby.realtime.FRONT_RANGE_PROFILE_BEARINGS
import com.thesis.garby.realtime.FrontRangeScan
import com.thesis.garby.realtime.FrontRangeState
import com.thesis.garby.realtime.MapFrame
import com.thesis.garby.realtime.MarkerKind
import com.thesis.garby.realtime.isFresh
import com.thesis.garby.realtime.mapPointCm
import com.thesis.garby.realtime.markerSummary
import com.thesis.garby.ui.glass.GlassPanel
import com.thesis.garby.ui.glass.GlassScaffold
import com.thesis.garby.ui.glass.GlassShapes
import com.thesis.garby.ui.glass.GlassTier
import com.thesis.garby.ui.glass.GlassTopBar
import com.thesis.garby.ui.glass.glassInsetFill
import com.thesis.garby.ui.glass.RadarLoader
import com.thesis.garby.ui.glass.RevealWhenLoaded
import com.thesis.garby.ui.glass.glassSelectionFill
import com.thesis.garby.ui.glass.glassSurface
import com.thesis.garby.ui.glass.widthCap
import com.thesis.garby.ui.theme.GarbyColors
import androidx.compose.ui.platform.LocalConfiguration

private val RadarPoint = Color(0xFF3DF58A)
private val FrontRangeCyan = Color(0xFF5DE5FF)
private val RadarRing = Color(0x5562B088)
private val PersonRed = Color(0xFFFF2D2D)
private val MovingAmber = Color(0xFFFFB020)
private val ObjectOrange = Color(0xFFFF8A3D)
private val DoorViolet = Color(0xFFC08CFF)
private val RANGES_M = listOf(2, 4, 8)
private val MapDisplaySize = 320.dp
private const val TOF_MAP_RANGE_MM = 1500  // about Short mode's reach; rings every 50 cm

/**
 * The LiDAR map, as the Pi monitor draws it: GARBY in the middle, front at the top. While this
 * screen is visible it holds a lease so the Pi publishes frames; leaving it stops them.
 */
@Composable
fun MapScreen(viewModel: OperatorViewModel) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateAsState()
    LaunchedEffect(lifecycleOwner, viewModel) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.observeMapWhileVisible() }
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val developer by viewModel.developerUnlocked.collectAsStateWithLifecycle()
    MapContent(state, developer, animate = lifecycleState.isAtLeast(Lifecycle.State.RESUMED))
}

/** Plain words for everyone; the zones, walls and holds follow only while Developer is unlocked. */
@Composable
internal fun MapContent(state: OperatorUiState, developer: Boolean, animate: Boolean) {
    var rangeIndex by rememberSaveable { mutableIntStateOf(1) }
    val frame = state.frame
    val stale = frame == null || frame.isStale(state.nowMs)
    val frontRange = frame?.let { map ->
        map.frontRange?.takeIf { !stale && it.isFresh(state.nowMs, map.atMs) }
    }
    val piReporting = state.status.isFresh(state.nowMs)
    val frontRangeStatus = frontRange?.state ?: state.status?.frontRangeState.takeIf { piReporting }
    val (subtitle, subtitleColor) = when {
        !state.online -> "This phone has no internet" to GarbyColors.Warning
        state.mapRefused -> "Not set up on this phone" to GarbyColors.Warning
        state.mapError != null -> "No connection. Trying again." to GarbyColors.Warning
        !piReporting && state.statusLoaded -> "No news from GARBY" to GarbyColors.Warning
        state.mapSleeping -> "GARBY is not scanning now" to GarbyColors.TextMuted
        frame != null && !stale -> "Live" to GarbyColors.Ok
        frame != null -> "Last picture ${((state.nowMs - frame.atMs) / 1000L).coerceAtLeast(0L)} s ago" to GarbyColors.Warning
        else -> "Waiting for the first picture" to GarbyColors.TextMuted
    }
    GlassScaffold(
        topBar = { GlassTopBar(title = "Map", subtitle = subtitle, subtitleColor = subtitleColor) }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                // Keep bar clearance in the scroll content, so the viewport reaches
                // behind both floating bars rather than ending at an empty strip.
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassPanel(modifier = Modifier.widthCap().fillMaxWidth()) {
                CardTitle("Around GARBY", "The arrow in the middle is GARBY. Its front points up.")
                RevealWhenLoaded(
                    loaded = frame != null || state.mapSleeping,
                    modifier = Modifier.fillMaxWidth(),
                    skeleton = {
                        MapBox {
                            RadarLoader(
                                label = when {
                                    state.mapRefused -> "This phone cannot show the map yet. Ask the supervisor to set it up."
                                    state.frameLoaded && !piReporting -> "GARBY is not sending pictures"
                                    else -> "Waiting for GARBY"
                                },
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                                animate = animate
                            )
                        }
                    }
                ) {
                    if (frame != null) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            RadarView(frame, RANGES_M[rangeIndex], stale, frontRange)
                        }
                    } else if (state.mapSleeping) {
                        MapBox {
                            Text(
                                if (state.mapError != null) "No connection to the map.\nTrying again."
                                else "GARBY is not scanning now.\nThe map comes back by itself.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = GarbyColors.TextMuted,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                FlowRow(
                    Modifier.fillMaxWidth().selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Show", style = MaterialTheme.typography.labelLarge, color = GarbyColors.TextMuted)
                    RANGES_M.forEachIndexed { index, metres ->
                        RangeChip("$metres m", index == rangeIndex) { rangeIndex = index }
                    }
                }
            }
            // The run's VL53L1X, apart from the LiDAR map; the Developer sweep has its own map on
            // that tab (owner, 2026-12-03).
            GlassPanel(modifier = Modifier.widthCap().fillMaxWidth()) {
                CardTitle("Low things in front",
                    "Feet, chair legs and boxes, seen by the low sensor. One ring is 50 cm.")
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TofMapView(frontRange) }
                Text(
                    lowSensorText(frontRangeStatus, frontRange?.aheadMm),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (frontRangeStatus == FrontRangeState.Fault) GarbyColors.Warning else GarbyColors.TextPrimary
                )
            }
            GlassPanel(modifier = Modifier.widthCap().fillMaxWidth()) {
                val seen = frame?.takeIf { !stale }?.let { markerSummary(it.people, it.movers, it.objects, it.doors) }
                CardTitle("What the colours mean", null)
                Text(
                    "Now: " + (seen ?: if (stale) "no picture" else "nothing marked"),
                    style = MaterialTheme.typography.bodyLarge, color = GarbyColors.TextPrimary,
                    minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(8.dp))
                // Always listed, so the card keeps its height as things come and go.
                LegendRow(RadarPoint, "Walls, people and things around GARBY", round = true)
                LegendRow(PersonRed, "Probably a person, moving", round = true)
                LegendRow(MovingAmber, "Something else that moves", round = true)
                LegendRow(ObjectOrange, "A thing standing in the hallway", round = false)
                LegendRow(DoorViolet, "An open door", round = false)
                LegendRow(FrontRangeCyan, "Something low in front", round = true)
                LegendRow(FrontRangeCyan, "Something low that GARBY remembers", round = false)
            }
            if (developer) DeveloperMapDetails(state, frame.takeIf { !stale }, frontRange)
        }
    }
}

/** What the low front sensor says, in one line. */
internal fun lowSensorText(status: FrontRangeState?, aheadMm: Int?): String = when (status) {
    null -> "No news from the low sensor"
    FrontRangeState.Fault -> "The low sensor gives no reading"
    FrontRangeState.Off -> "The low sensor is switched off"
    FrontRangeState.Ready -> when (aheadMm) {
        null, -1 -> "Waiting for a reading"
        0 -> "Nothing low in GARBY's way"
        else -> "Something low ${aheadMm / 10} cm ahead"
    }
}

/** The robot's own words for the same scan; "—" when empty, so the card keeps its height. */
@Composable
private fun DeveloperMapDetails(state: OperatorUiState, frame: MapFrame?, frontRange: FrontRangeScan?) {
    // Observed, so a locale change redraws the numbers (lint NonObservableLocale).
    val locale = LocalConfiguration.current.locales[0]
    val walls = frame?.let {
        listOfNotNull(
            it.wallLeftCm?.let { cm -> "left ${"%.0f".format(locale, cm)} cm" },
            it.wallRightCm?.let { cm -> "right ${"%.0f".format(locale, cm)} cm" },
            it.headingDeg?.let { deg -> "heading ${"%+.1f".format(locale, deg)}°" }
        ).joinToString(", ")
    }.orEmpty()
    val hold = frame?.hold.orEmpty()
    GlassPanel(modifier = Modifier.widthCap().fillMaxWidth(), glow = GarbyColors.Rose) {
        CardTitle("Developer", null)
        DetailLine("Held by", hold.ifBlank { "—" },
            if (hold.isNotBlank()) GarbyColors.Warning else GarbyColors.TextSecondary)
        DetailLine("Zones", frame?.zones.orEmpty().replace(",", ", ").ifBlank { "—" }, GarbyColors.TextSecondary)
        DetailLine("Walls", walls.ifBlank { "—" }, GarbyColors.TextSecondary)
        DetailLine("VL53L1X", frontRange?.let { range ->
            when (range.aheadMm) {
                -1 -> "no centre reading"
                0 -> "no target ahead"
                else -> "${"%.1f".format(locale, range.aheadMm / 10f)} cm ahead"
            } + range.nudge?.let { side -> " · clearance nudge $side" }.orEmpty()
        } ?: "—", GarbyColors.TextSecondary)
        DetailLine("Scan age", frame?.let {
            "${"%.1f".format(locale, (state.nowMs - it.atMs + it.ageMs).coerceAtLeast(0L) / 1000f)} s"
        } ?: "—", GarbyColors.TextSecondary)
    }
}

@Composable
private fun CardTitle(title: String, detail: String?) {
    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.semantics { heading() })
    if (detail != null) {
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = GarbyColors.TextMuted)
    }
    Spacer(Modifier.height(10.dp))
}

/** The map's square, for what stands in its place. */
@Composable
private fun MapBox(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(Modifier.widthIn(max = MapDisplaySize).fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
            content()
        }
    }
}

@Composable
private fun RangeChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .glassSurface(
                GlassShapes.Pill,
                GlassTier.Clear,
                fill = remember(selected) { if (selected) glassSelectionFill() else glassInsetFill() }
            )
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text(
            text, style = MaterialTheme.typography.labelLarge,
            color = if (selected) GarbyColors.TextPrimary else GarbyColors.TextMuted
        )
    }
}

@Composable
private fun DetailLine(label: String, value: String, color: Color) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Text("$label  ", style = MaterialTheme.typography.bodyMedium, color = GarbyColors.TextMuted)
        // Two lines whatever the scan says, so the card keeps its height.
        Text(value, style = MaterialTheme.typography.bodyMedium, color = color, modifier = Modifier.weight(1f),
            minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun LegendRow(color: Color, text: String, round: Boolean) {
    Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(12.dp)
                .clip(if (round) CircleShape else RoundedCornerShape(2.dp))
                .background(color)
        )
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = GarbyColors.TextSecondary)
    }
}

@Composable
private fun RadarView(frame: MapFrame, rangeM: Int, stale: Boolean, frontRange: FrontRangeScan?) {
    val summary = markerSummary(frame.people, frame.movers, frame.objects, frame.doors) ?: "nothing marked"
    Box(
        Modifier
            .widthIn(max = MapDisplaySize)
            .fillMaxWidth()
            .aspectRatio(1f)
            .semantics {
                contentDescription = "Map around GARBY, $rangeM metres, $summary" + if (stale) ", stale" else ""
            }
            .drawWithCache {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.minDimension / 2f - 6.dp.toPx()
                val pxPerCm = radius / (rangeM * 100f)
                val fade = if (stale) 0.35f else 1f
                val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 6.dp.toPx()))
                val limit = rangeM * 100
                // Build scan geometry once per frame, range or display size; redraws reuse it.
                val points = buildList {
                    for (degree in 0 until 360) {
                        val cm = frame.distancesCm[degree]
                        if (cm <= 0 || cm > limit) continue
                        val (forward, left) = mapPointCm(degree, cm)
                        add(Offset(center.x - left * pxPerCm, center.y - forward * pxPerCm))
                    }
                }
                val radarOutline = Path().apply {
                    addOval(Rect(center.x - radius, center.y - radius, center.x + radius, center.y + radius))
                }
                val arrowLength = 11.dp.toPx()
                val arrowHalfWidth = 6.5.dp.toPx()
                val arrowIndent = 2.5.dp.toPx()
                val arrowPath = Path().apply {
                    moveTo(center.x, center.y - arrowLength)
                    lineTo(center.x + arrowHalfWidth, center.y + arrowLength * 0.6f)
                    lineTo(center.x, center.y + arrowLength * 0.6f - arrowIndent)
                    lineTo(center.x - arrowHalfWidth, center.y + arrowLength * 0.6f)
                    close()
                }
                onDrawBehind {
                    drawCircle(Color(0xFF07130C), radius, center)
                    for (metre in 1..rangeM) {
                        if (rangeM > 4 && metre % 2 == 1) continue
                        drawCircle(
                            RadarRing, metre * 100f * pxPerCm, center,
                            style = Stroke(1.dp.toPx(), pathEffect = if (metre == rangeM) null else dash)
                        )
                    }
                    drawLine(RadarRing, Offset(center.x, center.y - radius), Offset(center.x, center.y + radius), 1.dp.toPx())
                    drawLine(RadarRing, Offset(center.x - radius, center.y), Offset(center.x + radius, center.y), 1.dp.toPx())
                    drawPoints(points, PointMode.Points, RadarPoint.copy(alpha = fade),
                        strokeWidth = 4.4.dp.toPx(), cap = StrokeCap.Round)
                    if (frontRange?.state == FrontRangeState.Ready) {
                        val sensor = Offset(center.x, center.y - frontRange.frontCm * pxPerCm)
                        clipPath(radarOutline) {
                            val profile = frontRange.profileMm
                            if (profile != null) {
                                val hits = profile.mapIndexed { index, mm ->
                                    val bearing = Math.toRadians(FRONT_RANGE_PROFILE_BEARINGS[index].toDouble())
                                    val reach = mm / 10f * pxPerCm
                                    Offset(sensor.x - reach * kotlin.math.sin(bearing).toFloat(),
                                        sensor.y - reach * kotlin.math.cos(bearing).toFloat())
                                }
                                frontRange.surfaceSegments().forEach { (right, left) ->
                                    drawLine(FrontRangeCyan, hits[right], hits[left], strokeWidth = 2.dp.toPx())
                                }
                                hits.forEachIndexed { index, hit ->
                                    if (profile[index] > 0) drawCircle(FrontRangeCyan, 2.dp.toPx(), hit)
                                }
                            } else {
                                frontRange.distancesMm.forEachIndexed { index, mm ->
                                    if (mm <= 0) return@forEachIndexed
                                    val reach = (mm / 10f) * pxPerCm
                                    drawArc(
                                        color = FrontRangeCyan,
                                        startAngle = -90f - FRONT_RANGE_BEARINGS[index] - 14f,
                                        sweepAngle = 28f,
                                        useCenter = false,
                                        topLeft = Offset(sensor.x - reach, sensor.y - reach),
                                        size = Size(2f * reach, 2f * reach),
                                        style = Stroke(2.dp.toPx(), cap = StrokeCap.Round)
                                    )
                                }
                            }
                            frontRange.mappedPoints.forEach { point ->
                                drawMappedPoint(Offset(sensor.x - point.leftCm * pxPerCm,
                                    sensor.y - point.forwardCm * pxPerCm), point.post)
                            }
                        }
                    }
                    drawPath(arrowPath, GarbyColors.TextPrimary.copy(alpha = fade))
                    if (!stale) {
                        frame.markers.forEach { marker ->
                            if (marker.forwardCm.toLong() * marker.forwardCm + marker.leftCm.toLong() * marker.leftCm > limit.toLong() * limit) return@forEach
                            val at = toCanvas(marker.forwardCm.toFloat(), marker.leftCm.toFloat(), pxPerCm)
                            when (marker.kind) {
                                MarkerKind.Object, MarkerKind.Door -> {
                                    val half = 6.dp.toPx()
                                    val fill = if (marker.kind == MarkerKind.Door) DoorViolet else ObjectOrange
                                    drawRect(fill, Offset(at.x - half, at.y - half), Size(2f * half, 2f * half))
                                    drawRect(
                                        Color.White, Offset(at.x - half, at.y - half), Size(2f * half, 2f * half),
                                        style = Stroke(1.dp.toPx())
                                    )
                                }
                                else -> {
                                    val color = if (marker.kind == MarkerKind.Person) PersonRed else MovingAmber
                                    val tip = toCanvas(
                                        (marker.forwardCm.toFloat() + marker.vxCmS),
                                        (marker.leftCm.toFloat() + marker.vyCmS), pxPerCm
                                    )
                                    drawLine(color, at, tip, strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
                                    val r = (if (marker.kind == MarkerKind.Person) 8 else 6).dp.toPx()
                                    drawCircle(color, r, at)
                                    drawCircle(Color.White, r, at, style = Stroke(1.5.dp.toPx()))
                                }
                            }
                        }
                    }
                }
            }
    )
}

/** The run's VL53L1X readings from the sensor itself: forward up, the robot's left on the left. */
@Composable
private fun TofMapView(frontRange: FrontRangeScan?) {
    val ready = frontRange?.takeIf { it.state == FrontRangeState.Ready }
    Canvas(Modifier.widthIn(max = MapDisplaySize).fillMaxWidth().aspectRatio(1.75f).semantics {
        contentDescription = "ToF map, 1.5 metre range" + if (ready == null) ", no reading" else ""
    }) {
        val origin = Offset(size.width / 2f, size.height - 9.dp.toPx())
        val radius = minOf(size.width / 2f - 9.dp.toPx(), size.height - 18.dp.toPx())
        fun at(bearingDeg: Int, mm: Int): Offset {
            val angle = Math.toRadians(bearingDeg.toDouble())
            val reach = radius * minOf(mm, TOF_MAP_RANGE_MM) / TOF_MAP_RANGE_MM
            return Offset(origin.x - reach * kotlin.math.sin(angle).toFloat(), origin.y - reach * kotlin.math.cos(angle).toFloat())
        }
        for (ring in 1..3) {
            val reach = radius * ring / 3f
            drawArc(RadarRing, -165f, 150f, false, topLeft = Offset(origin.x - reach, origin.y - reach),
                size = Size(2 * reach, 2 * reach), style = Stroke(1.dp.toPx()))
        }
        for (bearing in listOf(-70, -35, 0, 35, 70)) drawLine(RadarRing, origin, at(bearing, TOF_MAP_RANGE_MM))
        val profile = ready?.profileMm
        if (ready != null && profile != null) {
            ready.surfaceSegments().forEach { (right, left) ->
                if (profile[right] <= TOF_MAP_RANGE_MM && profile[left] <= TOF_MAP_RANGE_MM) {
                    drawLine(FrontRangeCyan, at(FRONT_RANGE_PROFILE_BEARINGS[right], profile[right]),
                        at(FRONT_RANGE_PROFILE_BEARINGS[left], profile[left]), 2.dp.toPx(), cap = StrokeCap.Round)
                }
            }
            profile.forEachIndexed { index, mm ->
                if (mm in 1..TOF_MAP_RANGE_MM) drawCircle(FrontRangeCyan, 3.dp.toPx(), at(FRONT_RANGE_PROFILE_BEARINGS[index], mm))
            }
        } else ready?.distancesMm?.forEachIndexed { index, mm ->
            if (mm in 1..TOF_MAP_RANGE_MM) drawCircle(FrontRangeCyan, 3.dp.toPx(), at(FRONT_RANGE_BEARINGS[index], mm))
        }
        val pxPerCm = radius / (TOF_MAP_RANGE_MM / 10f)
        ready?.mappedPoints?.forEach { point ->
            // Beside the body (behind this fan) or past its range: the LiDAR map shows those.
            if (point.forwardCm < 0 ||
                kotlin.math.hypot(point.forwardCm.toFloat(), point.leftCm.toFloat()) * 10f > TOF_MAP_RANGE_MM) {
                return@forEach
            }
            drawMappedPoint(Offset(origin.x - point.leftCm * pxPerCm, origin.y - point.forwardCm * pxPerCm), point.post)
        }
        drawCircle(GarbyColors.TextPrimary, 3.dp.toPx(), origin)
    }
}

/** What the look mapped (2026-12-04): a filled square for a post (a chair foot, a leg). */
private fun DrawScope.drawMappedPoint(at: Offset, post: Boolean) {
    val half = 4.dp.toPx()
    val topLeft = Offset(at.x - half, at.y - half)
    val box = Size(2f * half, 2f * half)
    if (post) drawRect(FrontRangeCyan, topLeft, box)
    drawRect(if (post) Color.White else FrontRangeCyan, topLeft, box, style = Stroke(1.dp.toPx()))
}

/** Robot frame to canvas: forward is up, the robot's left is the screen's left. */
private fun DrawScope.toCanvas(forwardCm: Float, leftCm: Float, pxPerCm: Float): Offset =
    Offset(center.x - leftCm * pxPerCm, center.y - forwardCm * pxPerCm)
