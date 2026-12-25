package com.rotatsulabs.specty.ui.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.toShape
import androidx.compose.runtime.remember
import androidx.compose.material3.Switch
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.rotatsulabs.specty.ui.design.Corners
import com.rotatsulabs.specty.ui.design.SpectyShapes

/** Rounded icon badge used at the start of rows and headers. */
@Composable
fun IconBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.secondaryContainer,
    content: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    shape: androidx.compose.ui.graphics.Shape = rememberCookieShape(),
    size: androidx.compose.ui.unit.Dp = 44.dp,
) {
    Surface(modifier.size(size), shape = shape, color = container, contentColor = content) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(size * 0.5f)) }
    }
}

/** The scalloped cookie that Material 3 Expressive uses for icon containers. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun rememberCookieShape(): androidx.compose.ui.graphics.Shape = androidx.compose.material3.MaterialShapes.Cookie9Sided.toShape()

/**
 * A general list row: optional leading badge, title and supporting text, and a trailing slot.
 * Use [position] inside a [RowGroup] so neighbouring rows join into one segmented block.
 */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    icon: ImageVector? = null,
    corners: Corners = SpectyShapes.Row,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    onClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val body: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (leading != null) leading() else if (icon != null) RowIcon(icon)
            RowText(title, supporting, Modifier.weight(1f))
            trailing?.invoke()
        }
    }
    val shape = corners.toShape()
    if (onClick != null) {
        Surface(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = shape, color = color, content = body)
    } else {
        Surface(modifier = modifier.fillMaxWidth(), shape = shape, color = color, content = body)
    }
}

/** The small tinted square the analysis cards use for their icons. */
@Composable
private fun RowIcon(icon: ImageVector) {
    Box(
        Modifier.size(32.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary) }
}

@Composable
private fun RowText(title: String, supporting: String?, modifier: Modifier) {
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        if (supporting != null) {
            Text(supporting, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Corners for item [index] of [count] in a joined group: large at the ends, tight between neighbours. */
fun groupCorners(index: Int, count: Int, outer: Corners = SpectyShapes.Tile, inner: androidx.compose.ui.unit.Dp = 8.dp): Corners {
    val first = index == 0
    val last = index == count - 1
    return Corners(
        topStart = if (first) outer.topStart else inner,
        topEnd = if (first) outer.topEnd else inner,
        bottomEnd = if (last) outer.bottomEnd else inner,
        bottomStart = if (last) outer.bottomStart else inner,
    )
}

/** A titled stack of rows. Give each row `groupCorners(i, n)` so they read as one segmented block. */
@Composable
fun SettingGroup(
    title: String?,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        if (title != null) {
            Text(
                title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 20.dp, bottom = 8.dp),
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp), content = content)
    }
}

/** Switch row with title and supporting text. Pass [corners] from [GroupScope.row]. */
@Composable
fun SettingToggleRow(
    title: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    icon: ImageVector? = null,
    corners: Corners = SpectyShapes.Row,
    enabled: Boolean = true,
) {
    ListRow(
        title = title,
        supporting = supporting,
        icon = icon,
        corners = corners,
        modifier = modifier.semantics(mergeDescendants = true) {
            role = androidx.compose.ui.semantics.Role.Switch
            toggleableState = androidx.compose.ui.state.ToggleableState(checked)
        },
        onClick = if (enabled) ({ onChecked(!checked) }) else null,
        trailing = { Switch(checked = checked, onCheckedChange = null, enabled = enabled) },
    )
}

/** A row that hosts any control (a segmented control, a slider) beneath its title. */
@Composable
fun SettingBlock(
    title: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    icon: ImageVector? = null,
    corners: Corners = SpectyShapes.Row,
    content: @Composable () -> Unit,
) {
    Surface(modifier.fillMaxWidth(), shape = corners.toShape(), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                if (icon != null) RowIcon(icon)
                RowText(title, supporting, Modifier.weight(1f))
            }
            content()
        }
    }
}
