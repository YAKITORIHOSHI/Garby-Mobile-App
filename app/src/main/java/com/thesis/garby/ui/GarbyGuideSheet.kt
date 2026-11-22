package com.thesis.garby.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Report
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.thesis.garby.ui.GarbyGuide.Tone
import com.thesis.garby.ui.GarbyGuide.Topic
import com.thesis.garby.ui.glass.GlassButton
import com.thesis.garby.ui.glass.GlassFullScreenDialog
import com.thesis.garby.ui.glass.GlassIconButton
import com.thesis.garby.ui.glass.GlassPanel
import com.thesis.garby.ui.glass.GlassScaffold
import com.thesis.garby.ui.glass.GlassShapes
import com.thesis.garby.ui.glass.GlassTier
import com.thesis.garby.ui.glass.GlassTopBar
import com.thesis.garby.ui.glass.IconOrb
import com.thesis.garby.ui.glass.StatusDot
import com.thesis.garby.ui.glass.glassInsetFill
import com.thesis.garby.ui.glass.glassSurface
import com.thesis.garby.ui.theme.GarbyColors

/**
 * "How to use GARBY" as a page of its own (owner, 2026-11-20: "have a decent design and spacing
 * for it? it was too compressed"). Until then it was a dialog card: about 260 dp of text width on
 * a phone and eight paragraphs scrolling inside 420 dp. Now it uses the screen: a heading per
 * part, one card per step, short numbered or bulleted lines and a colour key with real dots.
 * The words are in [GarbyGuide]; the "i" at the top of Controls opens it. Close or the phone's
 * Back returns to the tab.
 */
@Composable
fun GarbyGuideSheet(onClose: () -> Unit) {
    GlassFullScreenDialog(onDismissRequest = onClose) {
        GlassScaffold(
            topBar = {
                GlassTopBar(
                    title = GarbyGuide.title,
                    subtitle = "For everyone who looks after GARBY",
                    actions = {
                        GlassIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Close the guide",
                            onClick = onClose
                        )
                    }
                )
            }
        ) { padding -> InstructionsList(padding, onClose) }
    }
}

@Composable
private fun InstructionsList(padding: PaddingValues, onClose: () -> Unit) {
    val direction = LocalLayoutDirection.current
    val sections = remember {
        GarbyGuide.Section.entries.map { section ->
            section to GarbyGuide.steps.withIndex().filter { it.value.section == section }
        }.filter { (_, steps) -> steps.isNotEmpty() }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp),
            contentPadding = PaddingValues(
                start = padding.calculateStartPadding(direction) + 16.dp,
                end = padding.calculateEndPadding(direction) + 16.dp,
                top = padding.calculateTopPadding() + 8.dp,
                bottom = padding.calculateBottomPadding() + 32.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "intro") {
                Text(
                    text = GarbyGuide.intro,
                    style = MaterialTheme.typography.bodyLarge,
                    color = GarbyColors.TextSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            sections.forEach { (section, steps) ->
                item(key = "section-${section.name}", contentType = "section") { SectionTitle(section.title) }
                items(steps, key = { "step-${it.index}" }, contentType = { "step" }) { step ->
                    StepCard(step.index + 1, step.value)
                }
            }
            item(key = "support") { SupportCard() }
            item(key = "close") {
                GlassButton(
                    "Got it",
                    onClick = onClose,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                )
            }
        }
    }
}

/** Under "Getting help": the customer support email (owner, 2026-11-20). */
@Composable
private fun SupportCard() {
    GlassPanel(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            IconOrb(Icons.Rounded.SupportAgent, GarbyColors.Rose, size = 44.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Customer support",
                    style = MaterialTheme.typography.titleMedium,
                    color = GarbyColors.TextPrimary,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = "Questions about GARBY or this app? Send us an email.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = GarbyColors.TextSecondary
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        ContactSupportButton(Modifier.fillMaxWidth())
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        color = GarbyColors.Rose,
        modifier = Modifier
            .padding(start = 4.dp, top = 12.dp)
            .semantics { heading() }
    )
}

@Composable
private fun StepCard(number: Int, step: GarbyGuide.Step) {
    // The red STOP step wears the stop's colour; every other step the app's accent.
    val accent = if (step.topic == Topic.RedStop) GarbyColors.Danger else GarbyColors.Rose
    GlassPanel(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            IconOrb(topicIcon(step.topic), accent, size = 44.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Step $number", style = MaterialTheme.typography.labelMedium, color = GarbyColors.TextMuted)
                Text(
                    text = step.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = GarbyColors.TextPrimary,
                    modifier = Modifier.semantics { heading() }
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            step.points.forEachIndexed { index, point ->
                when {
                    point.tone != null -> ColourLine(point.label.orEmpty(), point.text, toneColor(point.tone))
                    point.label != null -> ChoiceLine(point.label, point.text, accent)
                    step.numbered -> NumberedLine(index + 1, point.text, accent)
                    else -> BulletLine(point.text, accent)
                }
            }
        }
        step.note?.let { note ->
            Spacer(Modifier.height(18.dp))
            NoteBox(note)
        }
    }
}

@Composable
private fun NumberedLine(number: Int, text: String, accent: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(28.dp)
                .glassSurface(CircleShape, GlassTier.Clear, accent = accent,
                    rim = remember(accent) { SolidColor(accent.copy(alpha = 0.55f)) })
        ) {
            Text("$number", style = MaterialTheme.typography.labelLarge, color = GarbyColors.TextPrimary)
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = GarbyColors.TextSecondary,
            modifier = Modifier
                .weight(1f)
                .padding(top = 2.dp)
        )
    }
}

@Composable
private fun BulletLine(text: String, accent: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        StatusDot(accent.copy(alpha = 0.85f), modifier = Modifier.padding(start = 1.dp, top = 9.dp), size = 7.dp)
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = GarbyColors.TextSecondary,
            modifier = Modifier.weight(1f)
        )
    }
}

/** One of the choices after the red STOP: its button name, then what it does. */
@Composable
private fun ChoiceLine(label: String, text: String, accent: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(
            Modifier
                .padding(start = 3.dp)
                .width(3.dp)
                .fillMaxHeight()
                .clip(RoundedCornerShape(2.dp))
                .background(accent.copy(alpha = 0.7f))
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = GarbyColors.TextPrimary)
            Text(text, style = MaterialTheme.typography.bodyLarge, color = GarbyColors.TextSecondary)
        }
    }
}

/** A line of the colour key, with the colour itself beside its word. */
@Composable
private fun ColourLine(label: String, text: String, color: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StatusDot(color, size = 14.dp)
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall,
            color = GarbyColors.TextPrimary,
            modifier = Modifier.widthIn(min = 64.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = GarbyColors.TextSecondary,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun NoteBox(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(GlassShapes.Inner, GlassTier.Clear, fill = remember { glassInsetFill() })
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            Icons.Rounded.Info,
            contentDescription = null,
            tint = GarbyColors.TextMuted,
            modifier = Modifier
                .padding(top = 1.dp)
                .size(20.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = GarbyColors.TextSecondary,
            modifier = Modifier.weight(1f)
        )
    }
}

private fun topicIcon(topic: Topic): ImageVector = when (topic) {
    Topic.Places -> Icons.Rounded.Place
    Topic.Send -> Icons.Rounded.Route
    Topic.ChangeBag -> Icons.Rounded.DeleteOutline
    Topic.BringBack -> Icons.Rounded.Home
    Topic.RedStop -> Icons.Rounded.PanTool
    Topic.Waiting -> Icons.Rounded.HourglassTop
    Topic.Colours -> Icons.Rounded.Description
    Topic.Supervisor -> Icons.Rounded.Report
}

/** The same colours the app's status chips use. */
private fun toneColor(tone: Tone): Color = when (tone) {
    Tone.Green -> GarbyColors.Ok
    Tone.Blue -> GarbyColors.Info
    Tone.Yellow -> GarbyColors.Caution
    Tone.Red -> GarbyColors.Danger
    Tone.Grey -> GarbyColors.Neutral
}
