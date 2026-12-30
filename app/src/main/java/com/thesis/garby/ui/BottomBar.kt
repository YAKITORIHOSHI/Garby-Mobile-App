package com.thesis.garby.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Report
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.sp
import com.thesis.garby.performance.LocalPerformanceProfile
import com.thesis.garby.ui.glass.Backdrop
import com.thesis.garby.ui.glass.GlassBackdrop
import com.thesis.garby.ui.glass.GlassShapes
import com.thesis.garby.ui.glass.GlassTier
import com.thesis.garby.ui.glass.glassSurface
import com.thesis.garby.ui.glass.glassTab
import com.thesis.garby.ui.glass.glassTabRail
import com.thesis.garby.ui.glass.widthCap
import com.thesis.garby.ui.theme.GarbyColors
import com.thesis.garby.ui.theme.GarbyTheme

/** Measured overlay height, including its safe-area space; page backgrounds stay full bleed. */
val LocalFloatingDockInset = compositionLocalOf { 0.dp }

/** No keyboard dock: screens without the dock under them, and the default. */
val NoKeyboardDockInset: () -> Int = { 0 }

/**
 * While a keyboard is open: pixels from the screen's bottom edge to the top of the stop riding on
 * the keyboard (0 otherwise). A function, so screens read it in the layout phase.
 */
val LocalKeyboardDockInset = staticCompositionLocalOf { NoKeyboardDockInset }

/** What the dock measures for the screens under it; the dock writes it after each layout. */
@Stable
class FloatingDockMetrics {
    /** The whole dock, stop and tabs, over the bottom edge, measured while no keyboard is open. */
    var restingPx by mutableIntStateOf(0)

    /** The keyboard, the stop riding on it and its margin; 0 while no keyboard is open. */
    var keyboardPx by mutableIntStateOf(0)
}

@Composable
fun PaddingValues.withFloatingDockInset(): PaddingValues {
    val direction = LocalLayoutDirection.current
    return PaddingValues(
        start = calculateStartPadding(direction),
        top = calculateTopPadding(),
        end = calculateEndPadding(direction),
        bottom = calculateBottomPadding() + LocalFloatingDockInset.current
    )
}

/**
 * The five places of the app, in bar order: the map in the middle (owner, 2026-11-19). The first
 * four are for everyone; Developer opens with its password (owner, 2026-12-24).
 */
enum class GarbyTab(val route: String, val label: String, val icon: ImageVector) {
    Home("home", "Home", Icons.Rounded.Home),
    Status("status", "Status", Icons.Rounded.MonitorHeart),
    Map("map", "Map", Icons.Rounded.Radar),
    Help("help", "Help", Icons.AutoMirrored.Rounded.HelpOutline),
    Developer("developer", "Developer", Icons.Rounded.Build);

    companion object {
        fun fromRoute(route: String?): GarbyTab = entries.firstOrNull { it.route == route } ?: Home
    }
}

/** What the stop button says. It reports what GARBY confirmed, never just a tap. */
enum class StopButtonState(val text: String, val detail: String) {
    Ready("STOP", "Stops GARBY at once"),
    Sending("SENDING STOP…", "Waiting for GARBY"),
    Requested("STOP SENT", "Waiting for GARBY to confirm"),
    Confirmed("STOPPED", "Choose on Home what GARBY does next"),
    Offline("STOP", "Not possible: this phone is offline"),
    CloudUnavailable("STOP", "Not possible: no connection to GARBY"),
    PiUnavailable("STOP", "Not possible: GARBY is not reporting"),
    ControllersUnavailable("STOP", "Not possible: GARBY's parts are still connecting");

    val available: Boolean get() = this == Ready || this == Requested || this == Confirmed
}

/**
 * The bar under every screen: the phone stop is available while both Pi and MCU report online.
 * The phone's stop travels over the internet. It is a convenience, not a safety device.
 *
 * An open keyboard covers the tabs, which stay on the screen's bottom edge, and the stop leaves
 * them to ride just above the keyboard. Once the keyboard has closed, the stop sits in the dock
 * on top of the tabs again (owner, 2026-11-20).
 */
@Composable
fun GarbyBottomBar(
    selected: GarbyTab,
    onSelect: (GarbyTab) -> Unit,
    stopState: StopButtonState,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
    metrics: FloatingDockMetrics = remember { FloatingDockMetrics() },
    onRefresh: ((GarbyTab) -> Unit)? = null
) {
    val density = LocalDensity.current
    val ime = WindowInsets.ime
    // Turns true as a keyboard starts to open and false once it has closed completely.
    val keyboardOpen by remember(ime, density) { derivedStateOf { ime.getBottom(density) > 0 } }
    // System bars and cutout only: the keyboard never lifts the tabs.
    val edges = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    var tabsPanelPx by remember { mutableIntStateOf(0) }
    Box(modifier.fillMaxWidth()) {
        DockPanel(
            Modifier
                .align(Alignment.BottomCenter)
                .onSizeChanged { size ->
                    tabsPanelPx = size.height
                    if (!keyboardOpen) metrics.restingPx = size.height
                }
                .windowInsetsPadding(edges.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
                .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 12.dp)
        ) {
            if (!keyboardOpen) StopButton(stopState, onStop)
            DockTabs(selected, onSelect, onRefresh)
        }
        if (keyboardOpen) {
            DisposableEffect(metrics) { onDispose { metrics.keyboardPx = 0 } }
            DockPanel(
                Modifier
                    .align(Alignment.BottomCenter)
                    .onSizeChanged { metrics.keyboardPx = it.height }
                    // Never below the tabs, so the stop leaves them only as the keyboard passes.
                    .liftAboveKeyboard(ime) { tabsPanelPx }
                    .windowInsetsPadding(edges.only(WindowInsetsSides.Horizontal))
                    .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 8.dp)
            ) {
                StopButton(stopState, onStop)
            }
        }
    }
}

/** The floating shell holds the tabs and the stop in their measured overlay. */
@Composable
private fun DockPanel(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .widthCap()
            .fillMaxWidth()
            .glassSurface(GlassShapes.Hero, GlassTier.Floating)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        content = content
    )
}

/**
 * Leaves room under the content for the keyboard, at least [floorPx]. It reads the keyboard in the
 * layout phase, so its animation moves the stop without recomposing the dock.
 */
private fun Modifier.liftAboveKeyboard(ime: WindowInsets, floorPx: () -> Int): Modifier =
    layout { measurable, constraints ->
        val lift = maxOf(ime.getBottom(this), floorPx(), 0)
        val placeable = measurable.measure(constraints.offset(vertical = -lift))
        layout(placeable.width, constraints.constrainHeight(placeable.height + lift)) {
            placeable.placeRelative(0, 0)
        }
    }

/**
 * Ends a screen's content at [inset] above the bottom edge, read in the layout phase. While a
 * keyboard is open that is the top of the stop riding on it, so a scroll area shrinks and keeps
 * a focused field in view above the stop.
 */
fun Modifier.endAboveKeyboardDock(inset: () -> Int): Modifier =
    layout { measurable, constraints ->
        val cut = inset().coerceAtLeast(0)
        val placeable = measurable.measure(constraints.offset(vertical = -cut))
        layout(placeable.width, constraints.constrainHeight(placeable.height + cut)) {
            placeable.placeRelative(0, 0)
        }
    }

@Composable
private fun StopButton(state: StopButtonState, onStop: () -> Unit) {
    val confirmed = state == StopButtonState.Confirmed
    val reduced = LocalPerformanceProfile.current.reducedEffects
    val active = state.available || state == StopButtonState.Sending
    val target = when {
        !active -> Color(0xFF4B425A)
        confirmed -> GarbyColors.CrimsonDeep
        else -> Color(0xFFAA1933)
    }
    val tint by if (reduced) rememberUpdatedState(target)
        else animateColorAsState(target, label = "stopFill")
    val fill = remember(tint, active) {
        Brush.verticalGradient(listOf(
            lerp(tint, Color.White, 0.12f).copy(alpha = if (active) 0.94f else 0.72f),
            tint.copy(alpha = if (active) 0.84f else 0.52f)
        ))
    }
    val ink = if (active) GarbyColors.TextPrimary else GarbyColors.TextSecondary
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .glassSurface(
                GlassShapes.Pill,
                GlassTier.Clear,
                fill = fill,
                rim = if (active) null else SolidColor(Color(0x69E1D8EF))
            )
            .clickable(enabled = state.available, role = Role.Button, onClickLabel = "Emergency stop", onClick = onStop)
            .semantics { contentDescription = "${state.text}. ${state.detail}" }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Report, contentDescription = null, tint = ink, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                state.text, style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold, color = ink
            )
            Text(state.detail, style = MaterialTheme.typography.bodySmall, color = ink.copy(alpha = 0.9f))
        }
    }
}

@Composable
private fun DockTabs(selected: GarbyTab, onSelect: (GarbyTab) -> Unit, onRefresh: ((GarbyTab) -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassTabRail(selected.ordinal, GarbyTab.entries.size),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GarbyTab.entries.forEach { tab ->
            val active = tab == selected
            val refresh: (() -> Unit)? =
                if (active && onRefresh != null) ({ onRefresh(tab) }) else null
            TabItem(tab, active, { if (!active) onSelect(tab) }, refresh, Modifier.weight(1f))
        }
    }
}

@Composable
private fun TabItem(
    tab: GarbyTab,
    selected: Boolean,
    onClick: () -> Unit,
    onRefresh: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val tint = if (selected) GarbyColors.TextPrimary else GarbyColors.TextMuted
    Column(
        modifier
            .heightIn(min = 54.dp)
            .glassTab(selected, onDoubleClick = onRefresh, onClick = onClick)
            .semantics {
                if (onRefresh != null) {
                    customActions = listOf(CustomAccessibilityAction("Refresh ${tab.label}") {
                        onRefresh()
                        true
                    })
                }
            }
            .padding(horizontal = 5.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            tab.icon,
            contentDescription = null,
            tint = if (selected) GarbyColors.Rose else tint,
            modifier = Modifier.size(21.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            tab.label,
            style = MaterialTheme.typography.labelSmall,
            color = tint,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            // With large text "Developer" broke in the middle of the word.
            autoSize = TextAutoSize.StepBased(minFontSize = 7.sp,
                maxFontSize = MaterialTheme.typography.labelSmall.fontSize, stepSize = 0.5.sp)
        )
    }
}

@Preview(name = "Floating dock, large text", widthDp = 320, heightDp = 210, fontScale = 1.5f)
@Composable
private fun FloatingDockPreview() {
    GarbyTheme {
        GlassBackdrop(Backdrop.Vivid, Modifier.fillMaxSize()) {
            GarbyBottomBar(
                selected = GarbyTab.Map,
                onSelect = {},
                stopState = StopButtonState.Ready,
                onStop = {},
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

/** The stop button's state from what the Pi mirrors and what this phone is doing. */
fun stopButtonState(
    emergencyStopped: Boolean?,
    statusFresh: Boolean,
    sendingStop: Boolean,
    stopRequestOpen: Boolean,
    online: Boolean,
    controllersOnline: Boolean,
    cloudConnected: Boolean
): StopButtonState = when {
    !online -> StopButtonState.Offline
    !cloudConnected -> StopButtonState.CloudUnavailable
    !statusFresh -> StopButtonState.PiUnavailable
    !controllersOnline -> StopButtonState.ControllersUnavailable
    sendingStop -> StopButtonState.Sending
    statusFresh && emergencyStopped == true -> StopButtonState.Confirmed
    stopRequestOpen -> StopButtonState.Requested
    else -> StopButtonState.Ready
}
