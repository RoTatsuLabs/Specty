package com.rotatsulabs.specty.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rotatsulabs.specty.kit.Icon
import com.rotatsulabs.specty.kit.ItemColumn
import com.rotatsulabs.specty.kit.Kit
import com.rotatsulabs.specty.kit.Motion
import com.rotatsulabs.specty.kit.Surface
import com.rotatsulabs.specty.kit.Text

/** The glossary as a group of terms; a tap opens one to its explanation. */
@Composable
internal fun GlossaryList(terms: List<Triple<Int, Int, ImageVector>>) {
    ItemColumn {
        terms.forEach { (name, body, icon) ->
            item { shape ->
                var open by rememberSaveable(name) { mutableStateOf(false) }
                val turn by animateFloatAsState(if (open) 180f else 0f, Motion.effects(), label = "termArrow")
                Surface(Modifier.fillMaxWidth(), shape, Kit.colors.surfaceContainer) {
                    Column(Modifier.clickable { open = !open }.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(32.dp).clip(Kit.shapes.medium).background(Kit.colors.surfaceContainerHighest),
                                contentAlignment = Alignment.Center,
                            ) { Icon(icon, null, tint = Kit.colors.primary, size = 18.dp) }
                            Text(stringResource(name), Modifier.weight(1f).padding(horizontal = 12.dp), style = Kit.typography.titleSmall)
                            Icon(Icons.Rounded.KeyboardArrowDown, null, Modifier.rotate(turn), tint = Kit.colors.onSurfaceVariant)
                        }
                        AnimatedVisibility(
                            open,
                            enter = expandVertically(Motion.effects()) + fadeIn(Motion.effects()),
                            exit = shrinkVertically(Motion.effects()) + fadeOut(Motion.effects()),
                        ) {
                            Text(
                                stringResource(body), Modifier.padding(start = 44.dp, top = 8.dp),
                                color = Kit.colors.onSurfaceVariant, style = Kit.typography.bodyMedium,
                            )
                        }
                    }
                }
            }
        }
    }
}
