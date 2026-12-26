package com.rotatsulabs.specty.ui.components

import android.net.Uri
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rotatsulabs.specty.R
import com.rotatsulabs.specty.ui.AnalysisState
import com.rotatsulabs.specty.ui.design.Corners
import com.rotatsulabs.specty.ui.design.components.ExpressiveIconButton
import com.rotatsulabs.specty.ui.design.components.MorphSurface
import com.rotatsulabs.specty.ui.design.components.WavyProgressBar
import com.rotatsulabs.specty.ui.design.components.verdictStyle
import kotlin.math.roundToInt

/**
 * A card floating over the library while a file is analysed and once it is ready, so analysis never blocks the screen.
 * While running it shows the cover, the stage and a wave filling up; when done the whole card takes the result's colour
 * and names it.
 */
@Composable
fun AnalysisDock(state: AnalysisState, onOpen: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier, queued: Int = 0) {
    val scheme = MaterialTheme.colorScheme
    val done = state is AnalysisState.Done || state is AnalysisState.Limited
    val failed = state is AnalysisState.Failed
    val style = (state as? AnalysisState.Done)?.let { verdictStyle(it.result.authenticity.verdict) }
    val container = when {
        failed -> scheme.errorContainer
        style != null -> style.container
        state is AnalysisState.Limited -> scheme.secondaryContainer
        else -> scheme.surfaceContainerHighest
    }
    val content = when {
        failed -> scheme.onErrorContainer
        style != null -> style.content
        state is AnalysisState.Limited -> scheme.onSecondaryContainer
        else -> scheme.onSurface
    }
    val title = when (state) {
        is AnalysisState.Running -> state.title.withoutExplicitMark()
        is AnalysisState.Done -> state.result.info.title.withoutExplicitMark()
        is AnalysisState.Failed -> state.title.withoutExplicitMark()
        is AnalysisState.Limited -> state.info.title.withoutExplicitMark()
        AnalysisState.Idle -> ""
    }
    val subtitle = when (state) {
        is AnalysisState.Running -> stageText(state.stage) +
            if (queued > 0) "  ·  " + stringResource(R.string.dock_queued, queued) else ""
        is AnalysisState.Done -> style?.label.orEmpty()
        is AnalysisState.Failed -> failureText(state.failure, state.detail)
        is AnalysisState.Limited -> stringResource(R.string.dock_limited)
        AnalysisState.Idle -> ""
    }

    MorphSurface(
        modifier = modifier.fillMaxWidth(),
        corners = Corners(32.dp),
        color = container,
        contentColor = content,
        onClick = { if (done) onOpen() },
        enabled = done,
        shadowElevation = 6.dp,
        animateColor = true,
    ) {
        Column(
            Modifier.animateContentSize(spring(dampingRatio = 1f, stiffness = 500f)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DockLeading(state)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (style != null) Icon(style.icon, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (state is AnalysisState.Running) scheme.onSurfaceVariant else content,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (state is AnalysisState.Running) {
                    Text(
                        "${(state.progress * 100).roundToInt()}%",
                        style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = scheme.primary,
                    )
                }
                if (done) {
                    // The card is the button; the arrow only says so.
                    Box(Modifier.size(40.dp).clip(CircleShape).background(content), contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, tint = container)
                    }
                }
                ExpressiveIconButton(Icons.Rounded.Close, stringResource(if (done || failed) R.string.action_dismiss else R.string.action_cancel), onDismiss, tonal = false)
            }
            if (state is AnalysisState.Running) {
                WavyProgressBar(state.progress, Modifier.padding(horizontal = 4.dp), track = scheme.surfaceContainerLow)
            }
        }
    }
}

/** The track's cover, or an icon for what went wrong. */
@Composable
private fun DockLeading(state: AnalysisState) {
    val scheme = MaterialTheme.colorScheme
    when (state) {
        is AnalysisState.Running -> DockCover(state.uri)
        is AnalysisState.Done -> DockCover(state.result.uri)
        is AnalysisState.Failed -> DockIcon(Icons.Rounded.ErrorOutline, scheme.error, scheme.onError)
        is AnalysisState.Limited -> DockIcon(Icons.Rounded.Info, scheme.secondary, scheme.onSecondary)
        AnalysisState.Idle -> Unit
    }
}

@Composable
private fun DockCover(uri: Uri) {
    CoverImage(uri = uri, shape = DockCoverShape, modifier = Modifier.size(DockCoverSize), sizePx = 168) {
        DockIcon(Icons.Rounded.MusicNote, MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
    }
}

@Composable
private fun DockIcon(icon: ImageVector, container: Color, content: Color) {
    Box(Modifier.size(DockCoverSize).clip(DockCoverShape).background(container), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.fillMaxSize(0.5f))
    }
}

private val DockCoverSize = 56.dp
private val DockCoverShape = RoundedCornerShape(20.dp)
