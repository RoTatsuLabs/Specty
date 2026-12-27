package com.rotatsulabs.specty.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rotatsulabs.specty.R
import com.rotatsulabs.specty.audio.AnalysisResult
import com.rotatsulabs.specty.audio.AudioInfo
import com.rotatsulabs.specty.audio.AuthenticityReport
import com.rotatsulabs.specty.audio.Codecs
import com.rotatsulabs.specty.audio.DecodedFormat
import com.rotatsulabs.specty.audio.Evidence
import com.rotatsulabs.specty.audio.LevelStats
import com.rotatsulabs.specty.audio.Verdict
import com.rotatsulabs.specty.kit.Icon
import com.rotatsulabs.specty.kit.ItemColumn
import com.rotatsulabs.specty.kit.ItemRow
import com.rotatsulabs.specty.kit.Kit
import com.rotatsulabs.specty.kit.MeterSlider
import com.rotatsulabs.specty.kit.MorphShape
import com.rotatsulabs.specty.kit.Speed
import com.rotatsulabs.specty.kit.Surface
import com.rotatsulabs.specty.kit.Text
import com.rotatsulabs.specty.kit.WavyProgress
import com.rotatsulabs.specty.morph.Specs
import com.rotatsulabs.specty.ui.components.Fmt
import com.rotatsulabs.specty.ui.components.decodedSummary
import com.rotatsulabs.specty.ui.components.effectiveDepthLabel
import com.rotatsulabs.specty.ui.components.rememberGrow
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import com.rotatsulabs.specty.kit.Motion as KitMotion

private fun f1(v: Double) = String.format(Locale.US, "%.1f", v)

/** A level with one decimal and a real minus sign; digital silence has no number. */
private fun level(db: Double): String = if (db <= -150.0) "\u2212\u221E" else f1(db).replace('-', '\u2212')

/** An icon in a small tinted square, the card's title and an optional note at the end. */
@Composable
internal fun CardHeader(icon: ImageVector, title: String, trailing: String? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier.size(32.dp).clip(Kit.shapes.medium).background(Kit.colors.surfaceContainerHighest),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = Kit.colors.primary, size = 18.dp) }
        Text(title, Modifier.weight(1f), style = Kit.typography.titleMedium)
        if (trailing != null) ValueChip(trailing)
    }
}

@Composable
private fun ValueChip(
    text: String,
    modifier: Modifier = Modifier,
    container: Color = Kit.colors.surfaceContainerHighest,
    content: Color = Kit.colors.onSurface,
) {
    Text(
        text,
        modifier.clip(CircleShape).background(container).padding(horizontal = 12.dp, vertical = 6.dp),
        color = content,
        style = Kit.typography.labelMedium,
    )
}

@Composable
internal fun Card(content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxWidth(), Kit.shapes.extraLarge, Kit.colors.surfaceContainer) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
    }
}

@Composable
internal fun Caption(text: String) {
    Text(text, color = Kit.colors.onSurfaceVariant, style = Kit.typography.bodySmall)
}

@Composable
private fun GroupItem(shape: Shape, content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape, Kit.colors.surfaceContainer) {
        Box(Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) { content() }
    }
}

/** How sure the verdict is, where in the track the cutoff was found, and what encoder it resembles. */
@Composable
internal fun ConfidenceCard(report: AuthenticityReport, info: AudioInfo) {
    if (report.verdict == Verdict.INCONCLUSIVE || report.evidence == null) return
    val label = when (report.evidence) {
        Evidence.STRONG -> stringResource(R.string.insight_conf_high)
        Evidence.MODERATE -> stringResource(R.string.insight_conf_medium)
        else -> stringResource(R.string.insight_conf_low)
    }
    Card {
        CardHeader(Icons.Rounded.Verified, stringResource(R.string.insight_confidence_title))
        Text(label, style = Kit.typography.headlineMedium)
        WavyProgress(report.confidence / 100f)
        Caption(stringResource(R.string.insight_evidence_caption))
        if (report.segmentCutoffs.size >= 2) CutoffTimeline(report, info)
        if (report.sectionsJudged > 0 && report.verdict != Verdict.LOSSY_CODEC && report.verdict != Verdict.DOLBY_ATMOS) {
            Caption(stringResource(R.string.insight_sections_match, report.sectionsAgreeing, report.sectionsJudged))
        }
        report.encoderGuess?.let { Caption(stringResource(R.string.insight_resembles, it)) }
        report.emptyAboveHz?.let { Caption(stringResource(R.string.insight_empty_above, f1(it / 1000.0), f1(info.nyquistHz / 1000.0))) }
    }
}

/** One bar per slice of the track; bar height is the cutoff as a share of Nyquist. */
@Composable
private fun CutoffTimeline(report: AuthenticityReport, info: AudioInfo) {
    val bar = Kit.colors.primary
    val none = Kit.colors.surfaceContainerHighest
    val line = Kit.colors.onSurface
    val cuts = report.segmentCutoffs
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.insight_cutoff_timeline),
                Modifier.weight(1f),
                color = Kit.colors.onSurfaceVariant,
                style = Kit.typography.labelLarge,
            )
            report.cutoffHz?.let { ValueChip(Fmt.kHz(it)) }
        }
        val reveal by rememberGrow(600)
        Canvas(Modifier.fillMaxWidth().height(72.dp)) {
            val gap = 3.dp.toPx()
            val w = (size.width - gap * (cuts.size - 1)) / cuts.size
            cuts.forEachIndexed { i, hz ->
                val x = i * (w + gap)
                if (hz <= 0f) {
                    drawRoundRect(none, Offset(x, 0f), Size(w, size.height), CornerRadius(w / 2))
                } else {
                    val h = size.height * (hz / info.nyquistHz.toFloat()).coerceIn(0.05f, 1f) * reveal.coerceIn(0f, 1f)
                    drawRoundRect(bar, Offset(x, size.height - h), Size(w, h), CornerRadius(w / 2))
                }
            }
            report.cutoffHz?.let { hz ->
                val y = size.height * (1f - (hz / info.nyquistHz).toFloat().coerceIn(0f, 1f))
                drawLine(line, Offset(0f, y), Offset(size.width, y), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            }
        }
        val found = cuts.count { it > 0f }
        Caption(
            if (found == 0) stringResource(R.string.insight_cutoff_none)
            else report.cutoffHz?.let { stringResource(R.string.insight_cutoff_found_line, found, cuts.size, f1(it / 1000.0)) }
                ?: stringResource(R.string.insight_cutoff_found, found, cuts.size),
        )
    }
}

/**
 * The facts about the file. With [full] unset, what the chips under the title already say (codec, sample rate,
 * bit depth and size) is left out.
 */
@Composable
internal fun FileCard(info: AudioInfo, decoded: DecodedFormat?, samples: Long? = null, full: Boolean = false) {
    val rows = buildList {
        if (full) {
            add(Triple(Icons.Rounded.Memory, stringResource(R.string.stat_codec), Codecs.displayName(info.codec)))
            add(Triple(Icons.Rounded.GraphicEq, stringResource(R.string.stat_sample_rate), Fmt.kHz(info.sampleRate.toDouble())))
            add(
                Triple(
                    Icons.Rounded.MusicNote,
                    stringResource(R.string.stat_source_bit_depth),
                    info.bitDepth?.let { bits -> "$bits-bit" + (info.sampleFormat?.let { " ($it)" } ?: "") } ?: stringResource(R.string.stat_na),
                ),
            )
            add(Triple(Icons.Rounded.Storage, stringResource(R.string.stat_size), Fmt.size(info.sizeBytes)))
        }
        add(Triple(Icons.Rounded.Speed, stringResource(R.string.stat_bitrate), Fmt.bitrate(info.bitrateBps)))
        add(Triple(Icons.Rounded.Speaker, stringResource(R.string.stat_channels), info.channelLabel))
        add(Triple(Icons.Rounded.Timer, stringResource(R.string.stat_duration), Fmt.duration(info.durationSec)))
        add(Triple(Icons.Rounded.Waves, stringResource(R.string.stat_nyquist), Fmt.kHz(info.nyquistHz)))
        if (!full) {
            val format = decoded ?: DecodedFormat(info.sampleRate, info.channels)
            add(Triple(Icons.Rounded.DataObject, stringResource(R.string.stat_decoded), decodedSummary(format)))
        }
        info.encoder?.let { add(Triple(Icons.Rounded.Memory, stringResource(R.string.stat_encoder), it)) }
        if (samples != null) add(Triple(Icons.Rounded.Tag, stringResource(R.string.stat_samples), Fmt.count(samples)))
    }
    val title = stringResource(R.string.card_file)
    ItemColumn(Modifier.fillMaxWidth()) {
        item { shape -> GroupItem(shape) { CardHeader(Icons.Rounded.Description, title) } }
        rows.forEach { (icon, label, value) ->
            item { shape ->
                GroupItem(shape) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            Modifier.size(32.dp).clip(Kit.shapes.medium).background(Kit.colors.surfaceContainerHighest),
                            contentAlignment = Alignment.Center,
                        ) { Icon(icon, null, tint = Kit.colors.primary, size = 18.dp) }
                        Text(label, color = Kit.colors.onSurfaceVariant, style = Kit.typography.labelLarge)
                        Text(value, Modifier.weight(1f), style = Kit.typography.titleSmall, textAlign = TextAlign.End)
                    }
                }
            }
        }
    }
}

/** Loudness and DR large, then the peaks and what the samples say about clipping and depth. */
@Composable
internal fun LevelsSummary(result: AnalysisResult) {
    val info = result.info
    val levels = result.levels
    val colors = Kit.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(Modifier.weight(1f).heightIn(min = 128.dp), RoundedCornerShape(32.dp), colors.primaryContainer) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
                    Text(stringResource(R.string.stat_loudness), style = Kit.typography.labelMedium)
                    Text(
                        levels.lufs?.let { level(it) } ?: "\u2014",
                        style = Kit.typography.headlineMedium.copy(fontSize = 52.sp, lineHeight = 60.sp, fontWeight = FontWeight.Black),
                        maxLines = 1,
                    )
                    Text(stringResource(R.string.stat_lufs), style = Kit.typography.labelMedium)
                }
            }
            levels.drTt?.let { dr ->
                var pressed by remember { mutableStateOf(false) }
                val morph by animateFloatAsState(if (pressed) 1f else 0f, KitMotion.spatial(Speed.Fast), label = "dr")
                Box(
                    Modifier
                        .size(128.dp)
                        .clip(MorphShape(Specs.Cookie, Specs.Sunny, morph))
                        .background(colors.primary)
                        // Only a morph to play with: no click, so it is not announced as a button.
                        .pointerInput(Unit) { detectTapGestures(onPress = { pressed = true; tryAwaitRelease(); pressed = false }) },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("DR${dr.roundToInt()}", color = colors.onPrimary, style = Kit.typography.headlineMedium)
                        Text(stringResource(R.string.stat_dr_meter), color = colors.onPrimary, style = Kit.typography.labelSmall)
                    }
                }
            }
        }

        val truePeak = stringResource(R.string.stat_true_peak)
        val peak = stringResource(R.string.stat_peak)
        val rms = stringResource(R.string.stat_rms)
        val range = stringResource(R.string.stat_dynamic_range)
        val over = levels.truePeakDbtp > 0.0
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                PeakTile(
                    truePeak, (if (over) "+" else "") + level(levels.truePeakDbtp), "dBTP",
                    RoundedCornerShape(24.dp, 8.dp, 8.dp, 8.dp), Modifier.weight(1f).fillMaxHeight(),
                    container = if (over) colors.errorContainer else colors.surfaceContainer,
                )
                PeakTile(peak, level(levels.peakDb), "dBFS", RoundedCornerShape(8.dp, 24.dp, 8.dp, 8.dp), Modifier.weight(1f).fillMaxHeight())
            }
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                PeakTile(rms, level(levels.rmsDb), "dBFS", RoundedCornerShape(8.dp, 8.dp, 8.dp, 24.dp), Modifier.weight(1f).fillMaxHeight())
                PeakTile(range, level(levels.dynamicRangeDb), "dB", RoundedCornerShape(8.dp, 8.dp, 24.dp, 8.dp), Modifier.weight(1f).fillMaxHeight())
            }
        }

        val clipped = levels.clippedSamples > 0L
        val effective = levels.effectiveBitDepth?.takeIf { info.isLossless }
        val clipValue = if (clipped) Fmt.count(levels.clippedSamples) else stringResource(R.string.stat_none)
        val clipLabel = stringResource(if (clipped) R.string.stat_clipped_samples else R.string.stat_clipping)
        val depthValue = effective?.let { effectiveDepthLabel(info.bitDepth, it, levels.bitDepthBasis) }
        val depthLabel = stringResource(R.string.stat_effective_depth)
        ItemRow(Modifier.fillMaxWidth(), gap = 4.dp, inner = 8.dp) {
            item { shape ->
                MiniTile(
                    Icons.Rounded.WarningAmber, clipValue, clipLabel, shape,
                    container = if (clipped) colors.errorContainer else colors.surfaceContainer,
                )
            }
            if (depthValue != null) item { shape -> MiniTile(Icons.Rounded.MusicNote, depthValue, depthLabel, shape) }
        }
    }
}

@Composable
private fun PeakTile(
    label: String,
    value: String,
    unit: String,
    shape: Shape,
    modifier: Modifier,
    container: Color = Kit.colors.surfaceContainer,
) {
    Surface(modifier, shape, container) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(label, style = Kit.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(value, Modifier.alignByBaseline(), style = Kit.typography.titleLarge, maxLines = 1)
                Text(unit, Modifier.alignByBaseline(), style = Kit.typography.labelSmall, maxLines = 1)
            }
        }
    }
}

@Composable
private fun MiniTile(icon: ImageVector, value: String, label: String, shape: Shape, container: Color = Kit.colors.surfaceContainer) {
    Surface(Modifier.fillMaxSize(), shape, container) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(icon, null, size = 20.dp)
            Column {
                Text(value, style = Kit.typography.titleMedium)
                Text(label, style = Kit.typography.labelSmall)
            }
        }
    }
}

/** Loudness and peak over time with clip markers; touch or drag to read a point. Starts on the loudest one. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TimelineCard(levels: LevelStats) {
    val t = levels.timeline ?: return
    val loudColor = Kit.colors.primary
    val peakColor = Kit.colors.primary.copy(alpha = 0.22f)
    val clipColor = Kit.colors.error
    val marker = Kit.colors.onSurface
    val hole = Kit.colors.surfaceContainer
    var picked by remember(t) { mutableStateOf(-1) }
    val reveal by rememberGrow(500)

    val audible = t.loudness.filter { it > -69.9f }
    val lo = if (audible.isEmpty()) -60f else (((audible.min() - 6f) / 10f).toInt() * 10f - 10f).coerceAtLeast(-70f)
    val hi = 0f
    val loudest = t.loudness.withIndex().maxByOrNull { it.value }?.takeIf { it.value > -69.9f }?.index ?: -1
    val sel = if (picked >= 0) picked else loudest
    val clipSlices = t.clips.count { it > 0 }

    Card {
        CardHeader(
            Icons.AutoMirrored.Rounded.ShowChart,
            stringResource(R.string.timeline_title),
            if (clipSlices > 0) stringResource(R.string.timeline_clipped_of, clipSlices, t.points) else null,
        )
        Canvas(
            Modifier.fillMaxWidth().height(128.dp)
                .pointerInput(t) {
                    detectTapGestures { p -> picked = (p.x / size.width * t.points).toInt().coerceIn(0, t.points - 1) }
                }
                .pointerInput(t) {
                    detectHorizontalDragGestures { change, _ -> picked = (change.position.x / size.width * t.points).toInt().coerceIn(0, t.points - 1) }
                },
        ) {
            fun yOf(db: Float) = size.height * (1f - ((db - lo) / (hi - lo)).coerceIn(0f, 1f) * reveal.coerceIn(0f, 1f))
            fun xOf(i: Int) = (i + 0.5f) / t.points * size.width
            val area = Path().apply {
                moveTo(0f, size.height)
                for (i in 0 until t.points) lineTo(xOf(i), yOf(t.peakDb[i]))
                lineTo(size.width, size.height)
                close()
            }
            drawPath(area, peakColor)
            val line = Path()
            for (i in 0 until t.points) if (i == 0) line.moveTo(xOf(i), yOf(t.loudness[i])) else line.lineTo(xOf(i), yOf(t.loudness[i]))
            drawPath(line, loudColor, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
            for (i in 0 until t.points) {
                if (t.clips[i] > 0) drawLine(clipColor, Offset(xOf(i), 0f), Offset(xOf(i), 10.dp.toPx()), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
            }
            if (sel >= 0) {
                val at = Offset(xOf(sel), yOf(t.loudness[sel]))
                drawLine(marker, Offset(at.x, 0f), Offset(at.x, size.height), strokeWidth = 1.5.dp.toPx())
                drawCircle(hole, 7.dp.toPx(), at)
                drawCircle(loudColor, 4.5.dp.toPx(), at)
            }
        }
        if (sel >= 0) {
            val time = Fmt.duration((sel + 0.5) / t.points * t.durationSec)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ValueChip(
                    if (picked >= 0) time else stringResource(R.string.stat_loudest) + " " + time,
                    container = Kit.colors.primary,
                    content = Kit.colors.onPrimary,
                )
                ValueChip(
                    if (t.loudness[sel] <= -69.9f) stringResource(R.string.timeline_silence)
                    else level(t.loudness[sel].toDouble()) + " LUFS",
                )
                ValueChip(stringResource(R.string.timeline_peak, level(t.peakDb[sel].toDouble())))
                if (t.clips[sel] > 0) {
                    ValueChip(
                        stringResource(R.string.timeline_clipped, t.clips[sel]),
                        container = Kit.colors.errorContainer,
                        content = Kit.colors.onErrorContainer,
                    )
                }
            }
        }
    }
}

/** Peak, RMS and range of every channel. [names] are speaker codes; without them channels are numbered. */
@Composable
internal fun ChannelsCard(levels: LevelStats, names: List<String>?) {
    val title = stringResource(R.string.stat_channels)
    ItemColumn(Modifier.fillMaxWidth()) {
        item { shape -> GroupItem(shape) { CardHeader(Icons.Rounded.Speaker, title) } }
        levels.channels.forEachIndexed { index, channel ->
            item { shape ->
                GroupItem(shape) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(40.dp).clip(CircleShape).background(Kit.colors.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(names?.getOrNull(index) ?: "${index + 1}", color = Kit.colors.onPrimaryContainer, style = Kit.typography.titleSmall)
                        }
                        Spacer(Modifier.width(14.dp))
                        ChannelValue(stringResource(R.string.stat_peak), level(channel.peakDb), Modifier.weight(1f))
                        ChannelValue(stringResource(R.string.stat_rms), level(channel.rmsDb), Modifier.weight(1f))
                        ChannelValue(stringResource(R.string.stat_range), level(channel.dynamicRangeDb), Modifier.weight(1f))
                    }
                    channel.detail?.let { ChannelReadings(it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelValue(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(label, color = Kit.colors.onSurfaceVariant, style = Kit.typography.labelSmall, maxLines = 1)
        Text(value, style = Kit.typography.titleMedium, maxLines = 1)
    }
}

/** Stereo image: correlation, left/right balance and DC offset. */
@Composable
internal fun StereoCard(levels: LevelStats) {
    val corr = levels.correlation
    val balance = levels.balanceDb
    val dc = levels.dcOffsets
    val worstDc = dc.maxOfOrNull { abs(it) } ?: 0.0
    if (corr == null && balance == null && worstDc < 1e-6) return
    val context = LocalContext.current
    Card {
        val width = corr?.let {
            stringResource(
                when {
                    it < -0.3 -> R.string.stereo_width_phase
                    it < 0.2 -> R.string.stereo_width_wide
                    it < 0.9 -> R.string.stereo_width_normal
                    else -> R.string.stereo_width_mono
                },
            )
        }
        CardHeader(Icons.Rounded.Tune, stringResource(R.string.stereo_title), width)
        if (corr != null) {
            MeterRow(
                title = stringResource(R.string.stereo_correlation),
                value = String.format(Locale.US, "%+.2f", corr),
                position = ((corr + 1.0) / 2.0).toFloat(),
                left = stringResource(R.string.stereo_out_of_phase), right = stringResource(R.string.stereo_mono),
                accent = if (corr < 0.0) Kit.colors.error else Kit.colors.primary,
            )
            val note = when {
                levels.stereo?.effectivelyMono == true -> R.string.stereo_note_fake
                corr < -0.3 -> R.string.stereo_note_phase
                corr < 0.2 -> R.string.stereo_note_wide
                corr < 0.9 -> null
                else -> R.string.stereo_note_mono
            }
            note?.let { Caption(stringResource(it)) }
        }
        if (balance != null) {
            MeterRow(
                title = stringResource(R.string.stereo_balance),
                value = if (abs(balance) < 0.05) stringResource(R.string.stereo_centred) else stringResource(if (balance > 0) R.string.stereo_balance_left else R.string.stereo_balance_right, f1(abs(balance))),
                // Positive balance means left is louder, which belongs on the left of the scale.
                position = 1f - ((balance.coerceIn(-12.0, 12.0) + 12.0) / 24.0).toFloat(),
                left = "L", right = "R",
                accent = if (abs(balance) > 3.0) Kit.colors.tertiary else Kit.colors.primary,
            )
        }
        levels.stereo?.let { StereoReadings(it) }
        val dcText = dc.withIndex().joinToString("  ") { (i, v) -> "${context.getString(R.string.channel_short, i + 1)} ${String.format(Locale.US, "%+.4f", v * 100)}%" }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.stereo_dc), color = Kit.colors.onSurfaceVariant, style = Kit.typography.labelLarge)
            Text(dcText, Modifier.weight(1f), style = Kit.typography.titleSmall, textAlign = TextAlign.End)
        }
        if (worstDc > 0.005) Caption(stringResource(R.string.stereo_dc_note))
    }
}

@Composable
private fun MeterRow(title: String, value: String, position: Float, left: String, right: String, accent: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row {
            Text(title, Modifier.weight(1f), color = Kit.colors.onSurfaceVariant, style = Kit.typography.labelLarge)
            Text(value, style = Kit.typography.titleSmall)
        }
        MeterSlider(position, accent = accent)
        Row {
            Text(left, Modifier.weight(1f), color = Kit.colors.onSurfaceVariant, style = Kit.typography.labelSmall)
            Text(right, color = Kit.colors.onSurfaceVariant, style = Kit.typography.labelSmall)
        }
    }
}
