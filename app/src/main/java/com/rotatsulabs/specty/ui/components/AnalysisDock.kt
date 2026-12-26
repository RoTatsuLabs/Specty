package com.rotatsulabs.specty.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rotatsulabs.specty.R
import com.rotatsulabs.specty.ui.AnalysisState
import com.rotatsulabs.specty.ui.design.Corners
import com.rotatsulabs.specty.ui.design.components.ExpressiveIconButton
import com.rotatsulabs.specty.ui.design.components.MorphSurface
import com.rotatsulabs.specty.ui.design.components.RingProgress

/** A pill floating over the library while a file is analysed and once it is ready, so analysis never blocks the screen. */
@Composable
fun AnalysisDock(state: AnalysisState, onOpen: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier, queued: Int = 0) {
    val scheme = MaterialTheme.colorScheme
    val done = state is AnalysisState.Done || state is AnalysisState.Limited
    val failed = state is AnalysisState.Failed
    val container = if (failed) scheme.errorContainer else scheme.surfaceContainerHighest
    val content = if (failed) scheme.onErrorContainer else scheme.onSurface
    val title = when (state) {
        is AnalysisState.Running -> state.title.withoutExplicitMark()
        is AnalysisState.Done -> state.result.info.title.withoutExplicitMark()
        is AnalysisState.Failed -> state.title.withoutExplicitMark()
        is AnalysisState.Limited -> state.info.title.withoutExplicitMark()
        AnalysisState.Idle -> ""
    }
    val subtitle = when (state) {
        // The ring already shows how far along it is.
        is AnalysisState.Running -> stageText(state.stage) +
            if (queued > 0) "  ·  " + stringResource(R.string.dock_queued, queued) else ""
        is AnalysisState.Done -> stringResource(R.string.dock_ready)
        is AnalysisState.Failed -> failureText(state.failure, state.detail)
        is AnalysisState.Limited -> stringResource(R.string.dock_limited)
        AnalysisState.Idle -> ""
    }

    MorphSurface(
        modifier = modifier.fillMaxWidth(),
        corners = Corners(40.dp),
        color = container,
        contentColor = content,
        onClick = { if (done) onOpen() },
        enabled = done,
        shadowElevation = 6.dp,
    ) {
        Row(
            Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            DockLeading(state)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (failed) content else scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            ExpressiveIconButton(Icons.Rounded.Close, stringResource(if (done || failed) R.string.action_dismiss else R.string.action_cancel), onDismiss, tonal = false)
        }
    }
}

/** The ring with its percentage while running, then the cover of the finished track with a tick on it. */
@Composable
private fun DockLeading(state: AnalysisState) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
        when (state) {
            is AnalysisState.Running -> RingProgress(state.progress, size = 52.dp, track = scheme.surfaceContainer) {
                Text(
                    "${(state.progress * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                )
            }
            is AnalysisState.Done -> {
                CoverImage(state.result.uri, RoundedCornerShape(20.dp), Modifier.size(56.dp)) {
                    Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = scheme.onSurfaceVariant)
                }
                Box(
                    Modifier.align(Alignment.BottomEnd).size(20.dp).clip(CircleShape).background(scheme.primary),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Check, contentDescription = null, tint = scheme.onPrimary, modifier = Modifier.size(14.dp)) }
            }
            is AnalysisState.Failed -> Icon(Icons.Rounded.ErrorOutline, contentDescription = null, modifier = Modifier.size(28.dp))
            is AnalysisState.Limited -> Icon(Icons.Rounded.Info, contentDescription = null, modifier = Modifier.size(28.dp))
            AnalysisState.Idle -> Unit
        }
    }
}
