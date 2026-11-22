package com.thesis.garby

import android.content.ClipData
import android.os.Build
import android.util.Log
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.thesis.garby.realtime.LogFilter
import com.thesis.garby.realtime.LogLevel
import com.thesis.garby.realtime.LogLine
import com.thesis.garby.realtime.isFresh
import com.thesis.garby.realtime.linesAfterClear
import com.thesis.garby.realtime.logClipboardText
import com.thesis.garby.ui.glass.GlassIconButton
import com.thesis.garby.ui.glass.GlassScaffold
import com.thesis.garby.ui.glass.GlassShapes
import com.thesis.garby.ui.glass.GlassTier
import com.thesis.garby.ui.glass.GlassTopBar
import com.thesis.garby.ui.glass.glassInsetFill
import com.thesis.garby.ui.glass.glassSelectionFill
import com.thesis.garby.ui.glass.glassSurface
import com.thesis.garby.ui.theme.GarbyColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The Raspberry Pi's own log (owner, 2026-11-19: "if headless mode, could we move the logs to
 * the mobile app?"). The Pi writes its newest 200 lines only while this tab holds a lease.
 */
@Composable
fun LogsScreen(viewModel: OperatorViewModel) {
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, viewModel) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            viewModel.observeLogsWhileVisible()
        }
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableStateOf(LogFilter.All) }
    val piFresh = state.status.isFresh(state.nowMs)
    val piStartedAtMs = state.status?.launcherStartedAtMs ?: 0L
    // Clear hides lines on this phone only; filters then apply to what is left.
    val visible = remember(state.logs, state.logsClearedThrough, piStartedAtMs) {
        linesAfterClear(state.logs, state.logsClearedThrough, piStartedAtMs)
    }
    val hidden = state.logs.size - visible.size
    val shown = remember(visible, filter) { visible.filter { filter.accepts(it.level) } }
    val listState = rememberLazyListState()

    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copyResult by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(copyResult) {
        if (copyResult != null) {
            delay(COPY_RESULT_SHOWN_MS)
            copyResult = null
        }
    }
    fun copyShown() {
        val text = logClipboardText(shown)
        val count = shown.size
        scope.launch {
            copyResult = try {
                clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("GARBY Pi log", text)))
                // Android 13 and later confirm a copy themselves; a second message only repeats it.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) null
                else if (count == 1) "Copied 1 line" else "Copied $count lines"
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.w("LogsScreen", "Copy to the clipboard failed", error)
                "Could not copy the lines"
            }
        }
    }
    // Follow new lines like a terminal, unless the operator scrolled up to read.
    LaunchedEffect(shown.lastOrNull()?.seq) {
        if (shown.isNotEmpty() && (!listState.canScrollForward || listState.firstVisibleItemIndex == 0)) {
            listState.scrollToItem(LEADING_ITEMS + shown.lastIndex)  // the newest line: the very end
        }
    }

    GlassScaffold(
        topBar = {
            GlassTopBar(
                title = "Logs",
                subtitle = when {
                    !piFresh -> "Raspberry Pi not reporting"
                    state.status?.software.isNullOrBlank() -> "Raspberry Pi"
                    else -> "Raspberry Pi · ${state.status?.launcherMode?.ifBlank { "running" }} · " +
                        state.status?.software
                },
                subtitleColor = if (piFresh) GarbyColors.TextMuted else GarbyColors.Caution,
                actions = {
                    GlassIconButton(
                        icon = Icons.Rounded.ContentCopy,
                        contentDescription = "Copy the lines shown",
                        enabled = shown.isNotEmpty(),
                        onClick = ::copyShown
                    )
                    Spacer(Modifier.width(6.dp))
                    GlassIconButton(
                        icon = Icons.Rounded.DeleteSweep,
                        contentDescription = "Clear the lines on this phone",
                        enabled = visible.isNotEmpty(),
                        onClick = viewModel::clearLogs
                    )
                }
            )
        }
    ) { padding ->
        val layoutDirection = LocalLayoutDirection.current
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.fillMaxSize().widthIn(max = 720.dp).padding(
                    start = padding.calculateStartPadding(layoutDirection) + 16.dp,
                    end = padding.calculateEndPadding(layoutDirection) + 16.dp,
                    top = padding.calculateTopPadding() + 4.dp,
                    bottom = padding.calculateBottomPadding() + 12.dp
                )
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 10.dp)
                ) {
                    LogFilter.entries.forEach { option ->
                        FilterPill(option.label, option == filter) { filter = option }
                    }
                }
                LogsGlass(Modifier.fillMaxWidth().weight(1f)) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        item(key = "notice") {
                            val notice = logsNotice(state.logsRefused, state.logsLoaded, state.logsError,
                                state.logs.isEmpty(), visible.isEmpty(), shown.isEmpty(), piFresh)
                            Column(Modifier.fillMaxWidth()) {
                                if (notice != null) {
                                    Text(notice, style = MaterialTheme.typography.bodyMedium,
                                        color = GarbyColors.TextSecondary,
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
                                }
                                if (hidden > 0) {
                                    ClearedLinesRow(hidden, onShow = viewModel::showClearedLogs)
                                }
                            }
                        }
                        items(shown, key = { it.seq }) { line -> LogRow(line) }
                    }
                    copyResult?.let { result ->
                        CopyResultPill(result, Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp))
                    }
                }
                Text(
                    "The newest 200 lines, sent only while this tab is open. The full log " +
                        "stays on the Pi in ~/garby-logs/bridge.log (14 days).",
                    style = MaterialTheme.typography.bodySmall,
                    color = GarbyColors.TextMuted,
                    modifier = Modifier.padding(top = 10.dp, start = 4.dp, end = 4.dp)
                )
            }
        }
    }
}

/** The notice comes before the first line inside the glass. */
private const val LEADING_ITEMS = 1

/** How long the copy confirmation stays on screen. */
private const val COPY_RESULT_SHOWN_MS = 2_500L

/** How many lines Clear hides, and the way back to them. */
@Composable
private fun ClearedLinesRow(hidden: Int, onShow: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .glassSurface(GlassShapes.Inner, GlassTier.Clear, fill = remember { glassInsetFill() })
            .clickable(role = Role.Button, onClickLabel = "Show the cleared lines", onClick = onShow)
            .padding(horizontal = 10.dp)
    ) {
        Text(
            if (hidden == 1) "1 earlier line cleared on this phone"
            else "$hidden earlier lines cleared on this phone",
            style = MaterialTheme.typography.labelMedium,
            color = GarbyColors.TextMuted,
            modifier = Modifier.weight(1f)
        )
        Text("Show", style = MaterialTheme.typography.labelLarge, color = GarbyColors.TextPrimary)
    }
}

/** A small white-glass confirmation over the bottom of the log; screen readers hear it too. */
@Composable
private fun CopyResultPill(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = GarbyColors.TextPrimary,
        modifier = modifier
            .glassSurface(GlassShapes.Pill, GlassTier.Thick)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = 16.dp, vertical = 8.dp)
    )
}

/** The white rim catches light at the top-left corner and again at the bottom-right. */
private val LogsGlassRim = Brush.linearGradient(
    0f to Color.White.copy(alpha = 0.85f),
    0.35f to Color.White.copy(alpha = 0.22f),
    0.7f to Color.White.copy(alpha = 0.12f),
    1f to Color.White.copy(alpha = 0.48f)
)

/** Dense white-accent glass keeps log lines legible over the artwork. */
@Composable
private fun LogsGlass(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier.glassSurface(GlassShapes.Card, GlassTier.Thick, rim = LogsGlassRim),
        content = content
    )
}

private fun logsNotice(
    refused: Boolean,
    loaded: Boolean,
    error: String?,
    noLines: Boolean,
    allCleared: Boolean,
    nothingShown: Boolean,
    piFresh: Boolean
): String? = when {
    refused -> "This phone cannot show GARBY's log yet. Ask the supervisor to set it up."
    error != null -> "$error. Open this tab again to retry."
    !loaded -> "Connecting to the Raspberry Pi's log…"
    noLines && !piFresh -> "The Raspberry Pi is not reporting. Its log appears here once GARBY " +
        "runs and this tab is open."
    noLines -> "Waiting for the Pi's lines; it sends them within a few seconds of this tab opening."
    allCleared -> "Cleared. New lines appear here as the Pi writes them; the Pi's own log is unchanged."
    nothingShown -> "Nothing at this level in the newest 200 lines."
    else -> null
}

@Composable
private fun LogRow(line: LogLine) {
    val color = when (line.level) {
        LogLevel.Error -> GarbyColors.Danger
        LogLevel.Warning -> GarbyColors.Caution
        LogLevel.Info -> GarbyColors.TextSecondary
    }
    Text(
        line.text,
        style = MaterialTheme.typography.bodySmall,
        fontFamily = FontFamily.Monospace,
        color = color,
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
    )
}

@Composable
private fun FilterPill(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) GarbyColors.TextPrimary else GarbyColors.TextMuted,
        modifier = Modifier
            .glassSurface(
                GlassShapes.Pill,
                GlassTier.Regular,
                fill = if (selected) remember { glassSelectionFill() } else null
            )
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = 14.dp, vertical = 8.dp)
    )
}
