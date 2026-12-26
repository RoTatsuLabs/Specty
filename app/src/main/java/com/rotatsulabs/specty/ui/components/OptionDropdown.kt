package com.rotatsulabs.specty.ui.components

import com.rotatsulabs.specty.ui.design.components.MorphSurface
import com.rotatsulabs.specty.ui.KitFromMaterial
import com.rotatsulabs.specty.kit.MenuItem
import com.rotatsulabs.specty.kit.Menu
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.rotatsulabs.specty.ui.design.Corners
import com.rotatsulabs.specty.ui.theme.Motion
import com.rotatsulabs.specty.ui.design.Spacing
import com.rotatsulabs.specty.ui.design.animateTone

/**
 * A choice picker. The closed state is a tonal capsule with a chevron that turns over as it opens; the menu is a
 * kit menu as wide as the capsule, with the current choice tinted and checked.
 */
@Composable
fun <T> OptionDropdown(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    var width by remember { mutableStateOf(0) }
    var covered by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val turn by animateFloatAsState(if (open) 180f else 0f, Motion.spatial(), label = "dropdownChevron")
    Box(modifier.fillMaxWidth()) {
        MorphSurface(
            modifier = Modifier.fillMaxWidth().onSizeChanged { width = it.width }.graphicsLayer { alpha = if (covered) 0f else 1f },
            corners = Corners(28.dp),
            color = if (open) scheme.secondaryContainer else scheme.surfaceContainerHighest,
            animateColor = true,
            role = Role.DropdownList,
            onClick = { open = !open },
        ) {
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = Spacing.Xl - Spacing.Xs, end = Spacing.Sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label(selected), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Surface(
                    shape = CircleShape,
                    color = animateTone(if (open) scheme.secondary else scheme.surfaceContainerHigh, label = "dropdownChevronBg"),
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = if (open) scheme.onSecondary else scheme.onSurfaceVariant,
                            modifier = Modifier.rotate(turn),
                        )
                    }
                }
            }
        }
        KitFromMaterial {
            Menu(expanded = open, onDismiss = { open = false }, width = with(LocalDensity.current) { width.toDp() }, onCover = { covered = it }) {
                options.forEach { option ->
                    val current = option == selected
                    MenuItem(label(option), current, { open = false; if (!current) onSelect(option) })
                }
            }
        }
    }
}
