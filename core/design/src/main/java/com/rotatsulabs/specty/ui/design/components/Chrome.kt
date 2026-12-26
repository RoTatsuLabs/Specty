package com.rotatsulabs.specty.ui.design.components

import androidx.compose.ui.res.stringResource
import com.rotatsulabs.specty.core.design.R
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import com.rotatsulabs.specty.ui.design.Corners
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBar
import com.rotatsulabs.specty.ui.design.Spacing
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Column

/** The corners of button [index] in a row of [count] joined header buttons: round outside, nearly square where they meet. */
fun barCorners(index: Int, count: Int): Corners {
    val start = if (index == 0) 24.dp else 8.dp
    val end = if (index == count - 1) 24.dp else 8.dp
    return Corners(start, end, end, start)
}

/** A button in a screen header, the same on every screen. Join several with [barCorners]. */
@Composable
fun HeaderAction(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    corners: Corners = barCorners(0, 1),
    iconModifier: Modifier = Modifier,
) {
    MorphSurface(
        modifier.size(48.dp), corners = corners,
        color = MaterialTheme.colorScheme.surfaceContainer, onClick = onClick, role = Role.Button,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(icon, contentDescription = description, modifier = iconModifier) }
    }
}

/** Screen header: round back button, a heavy title with optional subtitle, and an actions slot. */
@Composable
fun ExpressiveTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    TopAppBar(
        title = {
            Column {
                // Top-level tabs get a large heading; pages you can go back from keep the compact one.
                Text(
                    title,
                    style = if (onBack == null) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        },
        modifier = modifier,
        navigationIcon = {
            if (onBack != null) {
                HeaderAction(
                    Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.action_back), onBack,
                    Modifier.padding(start = 8.dp, end = 8.dp),
                )
            }
        },
        actions = {
            Row(Modifier.padding(end = 8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), content = actions)
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
    )
}
