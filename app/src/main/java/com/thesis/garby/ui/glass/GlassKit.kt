package com.thesis.garby.ui.glass

import android.view.ViewTreeObserver
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.thesis.garby.performance.LocalPerformanceProfile
import com.thesis.garby.ui.LocalFloatingDockInset
import com.thesis.garby.ui.LocalKeyboardDockInset
import com.thesis.garby.ui.NoKeyboardDockInset
import com.thesis.garby.ui.endAboveKeyboardDock
import com.thesis.garby.ui.hideSystemBars
import com.thesis.garby.ui.withFloatingDockInset
import com.thesis.garby.ui.theme.GarbyColors

object GlassShapes {
    val Hero = RoundedCornerShape(34.dp)
    val Card = RoundedCornerShape(28.dp)
    val Inner = RoundedCornerShape(18.dp)
    val Pill = RoundedCornerShape(percent = 50)
}

/** Insets, reading surfaces, floating controls and dense overlays. */
enum class GlassTier(
    internal val top: Color,
    internal val bottom: Color,
    internal val transmission: Float,
    internal val magnification: Float,
    internal val bevel: Dp,
    internal val gloss: Float
) {
    Clear(Color(0x16DAE7FF), Color(0x281A1026), 0f, 1f, 0.dp, 0.17f),
    Regular(Color(0x4C343C56), Color(0x59160F26), 0.88f, 1.025f, 5.dp, 0.23f),
    Floating(Color(0x40516282), Color(0x5020142B), 0.98f, 1.06f, 6.dp, 0.31f),
    Thick(Color(0x97343D55), Color(0xC91B1224), 0.97f, 1.04f, 6.dp, 0.28f)
}

private fun cardRim(): Brush = Brush.linearGradient(
    0f to Color(0xC9F1F7FF),
    0.30f to Color(0x72C5DDFA),
    0.66f to Color(0x36AAABC4),
    1f to Color(0xB1FFD6E2)
)

private fun raisedRim(): Brush = Brush.linearGradient(
    0f to Color(0xF8F7FCFF),
    0.31f to Color(0x9DBBDDFE),
    0.65f to Color(0x45D2C1DF),
    1f to Color(0xD8FFDAEA)
)

private fun glassBevel(): Brush = Brush.linearGradient(
    0f to Color(0x46C5E3FF),
    0.33f to Color(0x076C89B2),
    0.71f to Color(0x2F110818),
    1f to Color(0x49FEB1D0)
)

internal fun glassSelectionFill(): Brush = Brush.verticalGradient(
    0f to Color(0x59D8EBFF),
    0.52f to Color(0x1B97ACDE),
    1f to Color(0x43FFD0E2)
)

internal fun glassInsetFill(): Brush = Brush.verticalGradient(
    0f to Color(0x602E374E),
    1f to Color(0x82271B30)
)

/** Refracts the scenery inside the shape and leaves text and icons on a separate layer. */
@Composable
internal fun Modifier.glassSurface(
    shape: Shape,
    tier: GlassTier = GlassTier.Regular,
    accent: Color? = null,
    fill: Brush? = null,
    rim: Brush? = null,
    enabled: Boolean = true
): Modifier {
    val deepEdge = tier == GlassTier.Floating || tier == GlassTier.Thick
    val customFill = fill?.takeIf { enabled }
    val coating = remember(tier, enabled, accent, customFill != null) {
        when {
            !enabled -> glassCoating(Color(0x6A484358), Color(0x752B2335), tier.gloss * 0.55f, null)
            customFill != null -> glassCoating(Color.Transparent, Color.Transparent, tier.gloss, accent)
            else -> glassCoating(tier.top, tier.bottom, tier.gloss, accent)
        }
    }
    val edge = rim ?: remember(deepEdge, enabled) {
        when {
            !enabled -> SolidColor(Color(0x57C7BBD0))
            deepEdge -> raisedRim()
            else -> cardRim()
        }
    }
    val bevel = if (deepEdge) Modifier.border(2.5.dp, remember { glassBevel() }, shape) else Modifier
    val lens = if (tier != GlassTier.Clear) Modifier.refractedBackdrop(shape, tier) else Modifier
    return clip(shape)
        .then(lens)
        .then(if (customFill != null) Modifier.background(customFill) else Modifier)
        .background(coating)
        .border(1.dp, edge, shape)
        .then(bevel)
}

private fun glassCoating(top: Color, bottom: Color, gloss: Float, accent: Color?): Brush {
    val cool = Color(0xFFDCEBFF)
    val warm = accent ?: Color(0xFFFFABC9)
    return Brush.linearGradient(
        0f to cool.copy(alpha = gloss).compositeOver(top),
        0.26f to cool.copy(alpha = gloss * 0.20f).compositeOver(lerp(top, bottom, 0.26f)),
        0.55f to lerp(top, bottom, 0.55f),
        0.76f to warm.copy(alpha = gloss * 0.14f).compositeOver(lerp(top, bottom, 0.76f)),
        1f to warm.copy(alpha = gloss * 0.73f).compositeOver(bottom)
    )
}

/** A translucent card with a refractive edge. */
@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = GlassShapes.Card,
    tier: GlassTier = GlassTier.Regular,
    glow: Color? = null,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    content: @Composable ColumnScope.() -> Unit
) {
    val click = if (onClick != null) {
        Modifier.clickable(onClickLabel = onClickLabel, role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }
    Column(
        modifier = modifier
            .glassSurface(shape, tier, accent = glow)
            .then(click)
            .padding(contentPadding),
        verticalArrangement = verticalArrangement,
        content = content
    )
}

/** Screen frame with a static backdrop and floating glass bars. */
@Composable
fun GlassScaffold(
    modifier: Modifier = Modifier,
    backdrop: Backdrop = Backdrop.Vivid,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    val keyboardDock = LocalKeyboardDockInset.current
    GlassBackdrop(backdrop, modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = GarbyColors.TextPrimary,
            topBar = topBar,
            bottomBar = bottomBar,
            contentWindowInsets = WindowInsets.safeDrawing
        ) { innerPadding ->
            // An open keyboard ends the content above the stop riding on it, so the field
            // being typed in scrolls into view there.
            Box(Modifier.fillMaxSize().endAboveKeyboardDock(keyboardDock)) {
                content(innerPadding.withFloatingDockInset())
            }
        }
        // Keeps the status-bar icons legible over content scrolling beneath them.
        Box(
            Modifier
                .fillMaxWidth()
                .windowInsetsTopHeight(WindowInsets.statusBars)
                .background(
                    Brush.verticalGradient(
                        listOf(GarbyColors.Night.copy(alpha = 0.75f), Color.Transparent)
                    )
                )
        )
    }
}

/** A floating glass capsule under the status bar. */
@Composable
fun GlassTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    subtitleColor: Color = GarbyColors.TextMuted,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Box(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .glassSurface(GlassShapes.Pill, GlassTier.Floating)
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            if (navigationIcon != null) {
                navigationIcon()
            } else {
                Spacer(Modifier.width(8.dp))
            }
            Column(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = GarbyColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.semantics { heading() }
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = subtitleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, content = actions)
        }
    }
}

/** A 48 dp round glass button around an icon. */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = GarbyColors.TextPrimary
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(48.dp)
            .glassSurface(CircleShape, GlassTier.Clear, enabled = enabled)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick
            )
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) tint else tint.copy(alpha = 0.4f),
            modifier = Modifier.size(22.dp)
        )
    }
}

enum class GlassButtonStyle { Primary, Secondary }

/** Glass actions with a tinted primary pill. */
@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: GlassButtonStyle = GlassButtonStyle.Primary,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null,
    accent: Color = GarbyColors.Ember
) {
    val shape = GlassShapes.Pill
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val reducedEffects = LocalPerformanceProfile.current.reducedEffects
    val scale = if (reducedEffects) rememberUpdatedState(1f) else animateFloatAsState(
        targetValue = if (pressed && enabled && !loading) 0.97f else 1f,
        animationSpec = tween(120),
        label = "glassButtonPress"
    )
    val active = enabled && !loading
    val primary = style == GlassButtonStyle.Primary
    val fill = remember(primary, accent) {
        if (primary) {
            Brush.verticalGradient(listOf(
                lerp(GarbyColors.CrimsonDeep, accent, 0.48f).copy(alpha = 0.86f),
                lerp(GarbyColors.CrimsonDeep, accent, 0.21f).copy(alpha = 0.73f)
            ))
        } else {
            glassSelectionFill()
        }
    }
    val contentColor = if (enabled) GarbyColors.TextPrimary else GarbyColors.TextMuted

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .then(if (reducedEffects) Modifier else Modifier.graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            })
            .heightIn(min = 56.dp)
            .glassSurface(shape, if (primary) GlassTier.Regular else GlassTier.Clear,
                fill = fill, enabled = enabled)
            .clickable(
                interactionSource = interaction,
                indication = ripple(color = Color.White),
                enabled = active,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 24.dp, vertical = 14.dp)
    ) {
        if (loading) {
            CircularProgressIndicator(
                color = contentColor,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(24.dp)
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/** An icon inside a tinted glass circle. */
@Composable
fun IconOrb(icon: ImageVector, color: Color, modifier: Modifier = Modifier, size: Dp = 40.dp) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .glassSurface(
                CircleShape,
                GlassTier.Clear,
                accent = color,
                fill = Brush.verticalGradient(listOf(color.copy(alpha = 0.29f), color.copy(alpha = 0.09f))),
                rim = Brush.linearGradient(listOf(lerp(color, Color.White, 0.55f).copy(alpha = 0.76f),
                    color.copy(alpha = 0.32f)))
            )
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(size * 0.55f))
    }
}

/** A small status capsule: coloured dot or icon plus a word, so colour is never the only cue. */
@Composable
fun StatusPill(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null
) {
    val fill = remember(color) {
        Brush.verticalGradient(listOf(
            lerp(GarbyColors.NightRaised, color, 0.20f).copy(alpha = 0.72f),
            GarbyColors.NightRaised.copy(alpha = 0.65f)
        ))
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .glassSurface(GlassShapes.Pill, GlassTier.Clear, fill = fill,
                rim = remember(color) { SolidColor(color.copy(alpha = 0.52f)) })
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
        } else {
            Box(
                modifier = Modifier.size(12.dp).background(color.copy(alpha = 0.18f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                StatusDot(color = color, size = 6.dp)
            }
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            letterSpacing = 0.1.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun StatusDot(color: Color, modifier: Modifier = Modifier, size: Dp = 8.dp) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
    )
}

/** A category divider with a stable category accent and a separate, labelled live indicator. */
@Composable
fun SectionHeader(
    title: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier,
    caption: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 14.dp, bottom = 2.dp)
            .glassSurface(GlassShapes.Card, GlassTier.Regular, accent = accent)
            .semantics(mergeDescendants = true) { heading() }
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // The status can use the full width when larger text moves it to the next line.
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.align(Alignment.CenterVertically)
            ) {
                IconOrb(icon, accent, size = 38.dp)
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = GarbyColors.TextPrimary
                )
            }
            if (trailing != null) {
                Box(Modifier.align(Alignment.CenterVertically)) { trailing() }
            }
        }
        if (caption != null) {
            Text(caption, style = MaterialTheme.typography.bodySmall, color = GarbyColors.TextMuted)
        }
    }
}

/**
 * A rounded, high-contrast glass dialog over the system dim.
 */
@Composable
fun GlassDialog(
    onDismissRequest: () -> Unit,
    glow: Color = GarbyColors.Ember,
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        KeepDialogFullScreen()
        GlassPanel(
            tier = GlassTier.Thick,
            shape = GlassShapes.Hero,
            glow = glow,
            contentPadding = PaddingValues(24.dp),
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(24.dp)
                .widthCap()
                .fillMaxWidth(),
            content = content
        )
    }
}

/**
 * A whole-screen page over the current tab, for reading (the Home guide, 2026-11-20). The phone's
 * Back or the page's own Close dismisses it; there is no dock under it.
 */
@Composable
fun GlassFullScreenDialog(
    onDismissRequest: () -> Unit,
    content: @Composable () -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        KeepDialogFullScreen()
        CompositionLocalProvider(
            LocalFloatingDockInset provides 0.dp,
            LocalKeyboardDockInset provides NoKeyboardDockInset,
            content = content
        )
    }
}

/** Dialogs own a separate window; apply the app's full-screen policy while one is open. */
@Composable
private fun KeepDialogFullScreen() {
    val dialogView = LocalView.current
    DisposableEffect(dialogView) {
        val dialogWindow = (dialogView.parent as? DialogWindowProvider)?.window
        val observer = dialogView.viewTreeObserver
        val listener = ViewTreeObserver.OnWindowFocusChangeListener { focused ->
            if (focused) dialogWindow?.hideSystemBars()
        }
        dialogWindow?.hideSystemBars()
        observer.addOnWindowFocusChangeListener(listener)
        onDispose {
            if (observer.isAlive) observer.removeOnWindowFocusChangeListener(listener)
        }
    }
}

/** Keeps dialogs and centred panels readable on tablets. */
fun Modifier.widthCap(max: Dp = 520.dp): Modifier = widthIn(max = max)
