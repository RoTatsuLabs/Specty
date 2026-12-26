package com.rotatsulabs.specty.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rotatsulabs.specty.R
import com.rotatsulabs.specty.audio.AnalysisResult
import com.rotatsulabs.specty.audio.AuthenticityReport
import com.rotatsulabs.specty.audio.NoteKey
import com.rotatsulabs.specty.audio.Verdict
import com.rotatsulabs.specty.kit.Icon
import com.rotatsulabs.specty.kit.ItemColumn
import com.rotatsulabs.specty.kit.ItemRow
import com.rotatsulabs.specty.kit.Kit
import com.rotatsulabs.specty.kit.Motion
import com.rotatsulabs.specty.kit.MorphShape
import com.rotatsulabs.specty.kit.NoteRow
import com.rotatsulabs.specty.kit.Speed
import com.rotatsulabs.specty.kit.StatTile
import com.rotatsulabs.specty.kit.Text
import com.rotatsulabs.specty.morph.ShapeSpec
import com.rotatsulabs.specty.morph.Specs
import com.rotatsulabs.specty.ui.components.Fmt
import com.rotatsulabs.specty.ui.components.noteText
import kotlinx.coroutines.delay

private data class VerdictLook(val container: Color, val content: Color, val accent: Color, val icon: ImageVector, val headline: String)

/** The verdict as a header with one row per note under it, joined into a single group. */
@Composable
internal fun VerdictPanel(report: AuthenticityReport) {
    val scheme = MaterialTheme.colorScheme
    val look = when (report.verdict) {
        Verdict.GENUINE -> VerdictLook(scheme.tertiaryContainer, scheme.onTertiaryContainer, scheme.tertiary, Icons.Rounded.Verified, stringResource(R.string.verdict_head_genuine))
        Verdict.HI_RES -> VerdictLook(scheme.primaryContainer, scheme.onPrimaryContainer, scheme.primary, Icons.Rounded.HighQuality, stringResource(R.string.verdict_head_hires))
        Verdict.LOSSY_SOURCE -> VerdictLook(scheme.errorContainer, scheme.onErrorContainer, scheme.error, Icons.Rounded.Warning, stringResource(R.string.verdict_head_lossy_source))
        Verdict.POSSIBLE_LOSSY_SOURCE -> VerdictLook(scheme.secondaryContainer, scheme.onSecondaryContainer, scheme.secondary, Icons.Rounded.WarningAmber, stringResource(R.string.verdict_head_possible))
        Verdict.UPSAMPLED -> VerdictLook(scheme.errorContainer, scheme.onErrorContainer, scheme.error, Icons.Rounded.Warning, stringResource(R.string.verdict_head_upsampled))
        Verdict.BAND_LIMITED -> VerdictLook(scheme.surfaceContainerHigh, scheme.onSurface, scheme.onSurfaceVariant, Icons.Rounded.Info, stringResource(R.string.verdict_head_band))
        Verdict.ROLLOFF -> VerdictLook(scheme.surfaceContainerHigh, scheme.onSurface, scheme.onSurfaceVariant, Icons.Rounded.Info, stringResource(R.string.verdict_head_rolloff))
        Verdict.LOSSY_CODEC -> VerdictLook(scheme.surfaceContainerHigh, scheme.onSurface, scheme.onSurfaceVariant, Icons.Rounded.Info, stringResource(R.string.verdict_head_codec))
        Verdict.DOLBY_ATMOS -> VerdictLook(scheme.inverseSurface, scheme.inverseOnSurface, scheme.inverseOnSurface, Icons.Rounded.SurroundSound, stringResource(R.string.verdict_atmos))
        Verdict.INCONCLUSIVE -> VerdictLook(scheme.surfaceContainerHigh, scheme.onSurface, scheme.onSurfaceVariant, Icons.Rounded.Info, stringResource(R.string.verdict_head_inconclusive))
        Verdict.DAMAGED -> VerdictLook(scheme.errorContainer, scheme.onErrorContainer, scheme.error, Icons.Rounded.Warning, stringResource(R.string.verdict_head_damaged))
    }
    val notes = report.notes.map { it to noteText(it) }
    val pop = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(350)
        pop.animateTo(1f, Motion.spatial(Speed.Fast))
    }
    val spec = verdictSpec(report.verdict)
    ItemColumn(Modifier.fillMaxWidth()) {
        item { shape ->
            Row(
                Modifier.fillMaxWidth().clip(shape).background(look.container).padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val badge = MorphShape(Specs.Circle, spec, pop.value)
                Box(
                    Modifier
                        .size(48.dp)
                        .graphicsLayer {
                            val scale = 0.6f + 0.4f * pop.value
                            scaleX = scale
                            scaleY = scale
                        }
                        .clip(badge)
                        .background(look.content.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(look.icon, null, tint = look.content, size = 26.dp)
                }
                Text(look.headline, color = look.content, style = Kit.typography.titleLarge, modifier = Modifier.weight(1f))
            }
        }
        for ((note, text) in notes) {
            item { shape ->
                val icon = if (note.key == NoteKey.CHECKSUM_OK) Icons.Rounded.Verified else Icons.Rounded.Info
                NoteRow(text, icon, shape = shape, accent = look.accent)
            }
        }
    }
}

/** Dynamic range, loudness and true peak as one joined row. */
@Composable
internal fun StatRow(result: AnalysisResult) {
    val levels = result.levels
    val scheme = MaterialTheme.colorScheme
    val stats = listOf(
        stringResource(R.string.stat_dynamic_range) to Fmt.db(levels.dynamicRangeDb),
        stringResource(R.string.stat_loudness) to Fmt.lufs(levels.lufs),
        stringResource(R.string.stat_true_peak) to Fmt.dbtp(levels.truePeakDbtp),
    )
    val colours = listOf(
        scheme.primaryContainer to scheme.onPrimaryContainer,
        scheme.secondaryContainer to scheme.onSecondaryContainer,
        scheme.tertiaryContainer to scheme.onTertiaryContainer,
    )
    ItemRow(Modifier.fillMaxWidth()) {
        stats.forEachIndexed { i, (label, text) ->
            item { shape ->
                StatTile(
                    label = label,
                    value = text.substringBeforeLast(' '),
                    unit = text.substringAfterLast(' ', ""),
                    shape = shape,
                    container = colours[i].first,
                    content = colours[i].second,
                )
            }
        }
    }
}

/** Each verdict keeps its own badge shape, as before. */
private fun verdictSpec(verdict: Verdict): ShapeSpec = when (verdict) {
    Verdict.GENUINE -> Specs.scalloped(12, 0.07)
    Verdict.HI_RES -> Specs.Sunny
    Verdict.LOSSY_SOURCE, Verdict.UPSAMPLED -> Specs.polygon(4, 0.4)
    Verdict.POSSIBLE_LOSSY_SOURCE -> Specs.scalloped(4, 0.3, 0.8)
    Verdict.DAMAGED -> Specs.Burst
    else -> Specs.Cookie
}
