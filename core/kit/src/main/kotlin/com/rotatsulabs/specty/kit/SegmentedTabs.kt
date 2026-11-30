package com.rotatsulabs.specty.kit

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Tabs of equal width on a pill track. The selected pill is one shape whose two edges run on springs of different
 * stiffness, so it stretches toward the next tab and then catches up, like liquid, and it follows a tap that arrives mid-move.
 */
@Composable
fun SegmentedTabs(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    icons: List<ImageVector>? = null,
) {
    val colors = Kit.colors
    val left = remember { Animatable(selectedIndex.toFloat()) }
    val right = remember { Animatable(selectedIndex + 1f) }
    var previous by remember { mutableIntStateOf(selectedIndex) }
    LaunchedEffect(selectedIndex) {
        val stiffness = TabMath.stiffness(previous, selectedIndex)
        previous = selectedIndex
        launch { left.animateTo(selectedIndex.toFloat(), spring(dampingRatio = 0.7f, stiffness = stiffness.left)) }
        launch { right.animateTo(selectedIndex + 1f, spring(dampingRatio = 0.7f, stiffness = stiffness.right)) }
    }
    val measurer = rememberTextMeasurer()
    val labelStyle = Kit.typography.labelLarge
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(colors.surfaceContainer)
            .padding(4.dp)
            .selectableGroup(),
    ) {
        // An icon sits beside its label when every label has room for one, and above it otherwise, so all tabs match.
        val stacked = with(LocalDensity.current) {
            val room = constraints.maxWidth / labels.size - (IconSize + IconGap + 8.dp).roundToPx()
            labels.any { measurer.measure(it, labelStyle, maxLines = 1).size.width > room }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .height(44.dp)
                .drawBehind {
                    val (start, width) = TabMath.span(left.value, right.value, size.width / labels.size)
                    drawRoundRect(colors.secondary, Offset(start, 0f), Size(width, size.height), CornerRadius(size.height / 2))
                },
        ) {
            labels.forEachIndexed { index, label ->
                Tab(label, icons?.getOrNull(index), stacked, index == selectedIndex) { onSelect(index) }
            }
        }
    }
}

@Composable
private fun RowScope.Tab(label: String, icon: ImageVector?, stacked: Boolean, selected: Boolean, onClick: () -> Unit) {
    val colors = Kit.colors
    val color by animateColorAsState(if (selected) colors.onSecondary else colors.onSurfaceVariant, Motion.effects(), label = "tab")
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .selectable(selected = selected, interactionSource = source, indication = null, role = Role.Tab, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null && stacked) {
            Column(Modifier.pressBounce(source), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(icon, null, tint = color, size = IconSize)
                Text(label, color = color, style = Kit.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        } else {
            Row(
                Modifier.pressBounce(source),
                horizontalArrangement = Arrangement.spacedBy(IconGap),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (icon != null) Icon(icon, null, tint = color, size = IconSize)
                Text(label, color = color, style = Kit.typography.labelLarge, maxLines = 1)
            }
        }
    }
}

private val IconSize = 18.dp
private val IconGap = 6.dp
