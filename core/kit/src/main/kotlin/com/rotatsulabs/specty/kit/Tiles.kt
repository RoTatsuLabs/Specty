package com.rotatsulabs.specty.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/** One measurement: a small label, the value large, and its unit. */
@Composable
fun StatTile(
    label: String,
    value: String,
    unit: String,
    modifier: Modifier = Modifier,
    shape: Shape = Kit.shapes.large,
    container: Color = Kit.colors.surfaceContainerHigh,
    content: Color = contentColorFor(container),
) {
    CompositionLocalProvider(LocalContentColor provides content) {
        Column(
            modifier.fillMaxSize().clip(shape).background(container).padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(label, style = Kit.typography.labelMedium, maxLines = 1)
            Text(value, style = Kit.typography.headlineSmall, maxLines = 1)
            Text(unit, style = Kit.typography.labelMedium, maxLines = 1)
        }
    }
}

/** A sentence with an icon in front, for the notes under a verdict. */
@Composable
fun NoteRow(
    text: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    shape: Shape = Kit.shapes.small,
    container: Color = Kit.colors.surfaceContainer,
    accent: Color = Kit.colors.good,
) {
    Row(
        modifier.clip(shape).background(container).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(icon, null, tint = accent, size = 20.dp, modifier = Modifier.padding(top = 1.dp))
        Text(text, color = Kit.colors.onSurface, style = Kit.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}
