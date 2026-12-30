package com.thesis.garby.ui.glass

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.thesis.garby.ui.theme.GarbyColors
import kotlin.math.abs

private val TabTrackFill = SolidColor(Color(0x37150E22))
private val TabTrackRim = SolidColor(Color(0x54DCE5FA))
private val TabRipple = ripple(bounded = false, radius = 22.dp, color = GarbyColors.Rose)

/** A single sliding selection for a row or column of equal-sized tabs. */
@Composable
internal fun Modifier.glassTabRail(
    selectedIndex: Int,
    count: Int,
    vertical: Boolean = false,
    tier: GlassTier = GlassTier.Clear
): Modifier {
    val reverse = !vertical && LocalLayoutDirection.current == LayoutDirection.Rtl
    val target = (if (reverse) count - 1 - selectedIndex else selectedIndex).toFloat()
    // One spring leads and the other follows. Both keep their momentum on a quick second tap.
    val front = animateFloatAsState(target, spring(dampingRatio = 0.80f, stiffness = 670f), label = "tabFront")
    val back = animateFloatAsState(target, spring(dampingRatio = 0.88f, stiffness = 290f), label = "tabBack")

    return glassSurface(
        shape = if (vertical) GlassShapes.Hero else GlassShapes.Pill,
        tier = tier,
        fill = TabTrackFill.takeIf { tier == GlassTier.Clear },
        rim = TabTrackRim.takeIf { tier == GlassTier.Clear }
    ).drawWithCache {
        val length = if (vertical) size.height else size.width
        val breadth = if (vertical) size.width else size.height
        val slot = length / count
        val gutter = minOf(3.dp.toPx(), slot / 4f, breadth / 4f)
        val fill = glassSelectionFill()
        val rim = Brush.linearGradient(
            0f to Color(0xF2F0F9FF),
            0.54f to Color(0x65ADCCF2),
            1f to Color(0xE2FFCCE3)
        )
        val sheen = Brush.verticalGradient(0f to Color(0x40F4FBFF), 0.26f to Color.Transparent)
        val edge = Stroke(width = minOf(1.dp.toPx(), gutter))

        onDrawBehind {
            if (gutter <= 0f) return@onDrawBehind
            val stretch = (abs(front.value - back.value) * 0.45f).coerceAtMost(0.25f)
            val position = (front.value * 0.65f + back.value * 0.35f).coerceIn(0f, count - 1f)
            val start = (position - stretch).coerceAtLeast(0f) * slot + gutter
            val end = (position + 1f + stretch).coerceAtMost(count.toFloat()) * slot - gutter
            val squeeze = gutter * (1f + stretch * 2f)
            val endInset = length - end

            inset(
                left = if (vertical) squeeze else start,
                top = if (vertical) start else squeeze,
                right = if (vertical) squeeze else endInset,
                bottom = if (vertical) endInset else squeeze
            ) {
                val radius = size.minDimension / 2f
                val strokeInset = edge.width / 2f
                drawRoundRect(fill, cornerRadius = CornerRadius(radius))
                drawRoundRect(sheen, cornerRadius = CornerRadius(radius))
                drawRoundRect(
                    brush = rim,
                    topLeft = Offset(strokeInset, strokeInset),
                    size = Size(size.width - edge.width, size.height - edge.width),
                    cornerRadius = CornerRadius(radius - strokeInset),
                    style = edge
                )
            }
        }
    }.selectableGroup()
}

internal fun Modifier.glassTab(
    selected: Boolean,
    onDoubleClick: (() -> Unit)? = null,
    onClick: () -> Unit
): Modifier {
    if (onDoubleClick == null) {
        return selectable(
            selected = selected, interactionSource = null, indication = TabRipple,
            role = Role.Tab, onClick = onClick
        )
    }
    return combinedClickable(
        interactionSource = null, indication = TabRipple, role = Role.Tab,
        onDoubleClick = onDoubleClick, onClick = onClick
    ).semantics { this.selected = selected }
}
