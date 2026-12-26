package com.rotatsulabs.specty.ui.screens

import com.rotatsulabs.specty.ui.components.isExplicit
import com.rotatsulabs.specty.ui.components.withoutExplicitMark
import com.rotatsulabs.specty.ui.design.components.ButtonKind
import com.rotatsulabs.specty.ui.design.components.ExpressiveButton
import com.rotatsulabs.specty.ui.design.components.ExpressiveTopBar
import androidx.compose.animation.togetherWith
import com.rotatsulabs.specty.ui.design.components.ShapeLoader
import com.rotatsulabs.specty.ui.design.components.WavyProgressBar
import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.TableRows
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.Shape
import com.rotatsulabs.specty.kit.Icon
import com.rotatsulabs.specty.kit.ItemColumn
import com.rotatsulabs.specty.kit.ItemRow
import com.rotatsulabs.specty.kit.Kit
import com.rotatsulabs.specty.kit.SegmentedTabs
import com.rotatsulabs.specty.kit.Surface
import com.rotatsulabs.specty.kit.Text
import com.rotatsulabs.specty.ui.KitFromMaterial
import com.rotatsulabs.specty.ui.design.FadeThrough
import com.rotatsulabs.specty.ui.design.components.Pill
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Explicit
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rotatsulabs.specty.audio.AnalysisResult
import com.rotatsulabs.specty.audio.Codecs
import com.rotatsulabs.specty.audio.CompareMath
import com.rotatsulabs.specty.audio.Spectrogram
import com.rotatsulabs.specty.ui.CompareState
import com.rotatsulabs.specty.ui.components.Fmt
import com.rotatsulabs.specty.ui.components.Reveal
import com.rotatsulabs.specty.ui.spectrogram.SpectrogramPalette
import com.rotatsulabs.specty.ui.spectrogram.SpectrogramRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.res.stringResource
import com.rotatsulabs.specty.R
import com.rotatsulabs.specty.ui.components.failureText
import com.rotatsulabs.specty.ui.components.noteText
import com.rotatsulabs.specty.ui.components.stageText
import com.rotatsulabs.specty.ui.components.spectralEdge
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun CompareScreen(state: CompareState, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { ExpressiveTopBar(stringResource(R.string.compare_title), onBack = onBack) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            KitFromMaterial {
                when (state) {
                    is CompareState.Running -> Column(
                        Modifier.fillMaxSize().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        ShapeLoader(size = 72.dp)
                        Spacer(Modifier.height(24.dp))
                        Text(state.title, style = Kit.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(stageText(state.stage), style = Kit.typography.bodyMedium, color = Kit.colors.onSurfaceVariant)
                        Spacer(Modifier.height(16.dp))
                        WavyProgressBar(state.progress)
                    }
                    is CompareState.Failed -> Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
                        Surface(Modifier.fillMaxWidth(), Kit.shapes.extraLarge, Kit.colors.errorContainer) {
                            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(stringResource(R.string.compare_failed), style = Kit.typography.titleMedium)
                                Text(failureText(state.failure, state.detail), style = Kit.typography.bodyMedium)
                                ExpressiveButton(stringResource(R.string.action_back), onBack, kind = ButtonKind.Tonal)
                            }
                        }
                    }
                    is CompareState.Ready -> ReadyContent(state.a, state.b)
                    CompareState.Idle -> Unit
                }
            }
        }
    }
}

private enum class CompareSection(val labelRes: Int) {
    Summary(R.string.compare_tab_summary),
    Spectra(R.string.compare_tab_spectra),
}

@Composable
private fun ReadyContent(a: AnalysisResult, b: AnalysisResult) {
    var section by rememberSaveable { mutableStateOf(CompareSection.Summary) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Reveal(0) {
            ItemRow {
                item { shape -> FileTile("A", a, shape, Kit.colors.primaryContainer) }
                item { shape -> FileTile("B", b, shape, Kit.colors.tertiaryContainer) }
            }
        }
        SegmentedTabs(
            CompareSection.entries.map { stringResource(it.labelRes) },
            section.ordinal,
            { section = CompareSection.entries[it] },
            icons = listOf(Icons.Rounded.Summarize, Icons.Rounded.GraphicEq),
        )
        AnimatedContent(
            targetState = section,
            transitionSpec = { FadeThrough.enter() togetherWith FadeThrough.exit() },
            label = "compareSection",
        ) { shown ->
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (shown) {
                    CompareSection.Summary -> {
                        DiffersCard(a, b)
                        MetricsTable(a, b)
                    }
                    CompareSection.Spectra -> {
                        SpectrogramsCard(a, b)
                        DifferenceCard(a.spectrogram, b.spectrogram)
                        SpectrumCard(a.spectrogram, b.spectrogram)
                    }
                }
            }
        }
        Spacer(Modifier.navigationBarsPadding().height(16.dp))
    }
}

/** Which file a column is, its title and what the analysis made of it. */
@Composable
private fun FileTile(letter: String, r: AnalysisResult, shape: Shape, container: Color) {
    Surface(Modifier.fillMaxSize(), shape, container) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(letter, style = Kit.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                if (isExplicit(r.info.tags)) Icon(Icons.Rounded.Explicit, stringResource(R.string.explicit_label), size = 18.dp)
            }
            Text(r.info.title.withoutExplicitMark(), style = Kit.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(verdictShort(r), style = Kit.typography.labelMedium)
        }
    }
}

@Composable
private fun DiffersCard(a: AnalysisResult, b: AnalysisResult) {
    Card {
        CardHeader(Icons.AutoMirrored.Rounded.CompareArrows, stringResource(R.string.compare_differs))
        ItemColumn(outer = 16.dp) {
            CompareMath.highlights(a.authenticity, a.levels, b.authenticity, b.levels).forEach { note ->
                item { shape ->
                    Surface(Modifier.fillMaxWidth(), shape, Kit.colors.surfaceContainerHigh) {
                        Text(noteText(note), Modifier.padding(horizontal = 14.dp, vertical = 12.dp), style = Kit.typography.bodyMedium)
                    }
                }
            }
        }
    }
}

private fun palette(context: android.content.Context): SpectrogramPalette {
    val i = context.getSharedPreferences("specty", android.content.Context.MODE_PRIVATE).getInt("spectrogram_palette", 0)
    return SpectrogramPalette.entries[i.coerceIn(0, SpectrogramPalette.entries.lastIndex)]
}

@Composable
private fun SpectrogramsCard(a: AnalysisResult, b: AnalysisResult) {
    val context = LocalContext.current
    val palette = remember { palette(context) }
    Card {
        CardHeader(Icons.Rounded.GraphicEq, stringResource(R.string.compare_spectrograms))
        StackedImage("A", a.spectrogram, palette)
        StackedImage("B", b.spectrogram, palette)
        Caption(stringResource(R.string.compare_same_scale))
    }
}

@Composable
private fun StackedImage(label: String, spec: Spectrogram, palette: SpectrogramPalette) {
    val image by produceState<ImageBitmap?>(null, spec, palette) {
        value = withContext(Dispatchers.Default) { SpectrogramRenderer.render(spec, 0, palette).asImageBitmap() }
    }
    Box(Modifier.fillMaxWidth().aspectRatio(16f / 7f).clip(RoundedCornerShape(18.dp)).background(Color.Black)) {
        image?.let {
            Image(it, contentDescription = stringResource(R.string.compare_spec_cd, label), modifier = Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.Medium)
        }
        Pill(
            stringResource(R.string.compare_top_pill, label, Fmt.kHz(spec.sampleRate / 2.0)),
            Modifier.padding(8.dp).align(Alignment.TopStart),
            container = Color.Black.copy(alpha = 0.6f), content = Color.White,
        )
    }
}

/** Blue where B is quieter than A, red where it is louder, dark where they agree. */
private fun diffBitmap(diff: FloatArray, w: Int, h: Int): Bitmap {
    val pixels = IntArray(w * h)
    for (i in pixels.indices) {
        val t = (diff[i] / 30f).coerceIn(-1f, 1f)
        val base = 26
        pixels[i] = if (t >= 0f) {
            rgb(base + ((255 - base) * t).toInt(), base + ((90 - base) * t).toInt(), base + ((40 - base) * t).toInt())
        } else {
            val u = -t
            rgb(base + ((30 - base) * u).toInt(), base + ((120 - base) * u).toInt(), base + ((255 - base) * u).toInt())
        }
    }
    return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
}

private fun rgb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)

@Composable
private fun DifferenceCard(a: Spectrogram, b: Spectrogram) {
    val diff by produceState<Pair<ImageBitmap, Double>?>(null, a, b) {
        value = withContext(Dispatchers.Default) {
            val w = 480; val h = 220
            val d = CompareMath.difference(a, b, w, h)
            diffBitmap(d, w, h).asImageBitmap() to CompareMath.meanAbsolute(d)
        }
    }
    val top = min(a.sampleRate, b.sampleRate) / 2.0
    Card {
        CardHeader(Icons.Rounded.Contrast, stringResource(R.string.compare_diff_title))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.fillMaxWidth().aspectRatio(16f / 7f).clip(RoundedCornerShape(18.dp)).background(Color.Black)) {
                diff?.first?.let {
                    Image(it, contentDescription = stringResource(R.string.compare_diff_cd), modifier = Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.Medium)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.compare_b_quieter), style = Kit.typography.labelSmall, color = Color(0xFF5C9BFF))
                Text(stringResource(R.string.compare_same), style = Kit.typography.labelSmall, color = Kit.colors.onSurfaceVariant)
                Text(stringResource(R.string.compare_b_louder), style = Kit.typography.labelSmall, color = Color(0xFFFF6A40))
            }
            Caption(
                buildList {
                    diff?.second?.let { add(stringResource(R.string.compare_diff_avg, String.format(Locale.US, "%.1f", it))) }
                    add(stringResource(R.string.compare_diff_freq, Fmt.kHz(top)))
                    if (abs(a.durationSec - b.durationSec) > max(a.durationSec, b.durationSec) * 0.02) add(stringResource(R.string.compare_diff_length))
                }.joinToString(stringResource(R.string.sentence_sep)),
            )
        }
    }
}

@Composable
private fun SpectrumCard(a: Spectrogram, b: Spectrogram) {
    val curves by produceState<Pair<FloatArray, FloatArray>?>(null, a, b) {
        value = withContext(Dispatchers.Default) { CompareMath.averageSpectrum(a) to CompareMath.averageSpectrum(b) }
    }
    val colorA = Kit.colors.primary
    val colorB = Kit.colors.tertiary
    val grid = Kit.colors.outlineVariant
    val maxHz = max(a.sampleRate, b.sampleRate) / 2.0
    Card {
        CardHeader(Icons.AutoMirrored.Rounded.ShowChart, stringResource(R.string.compare_avg_title))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Canvas(Modifier.fillMaxWidth().height(170.dp)) {
                val lo = -110f; val hi = -10f
                fun y(db: Float) = size.height * (1f - ((db - lo) / (hi - lo)).coerceIn(0f, 1f))
                var db = hi
                while (db >= lo) { drawLine(grid, Offset(0f, y(db)), Offset(size.width, y(db)), 1f); db -= 20f }
                var khz = 5
                while (khz * 1000.0 < maxHz) {
                    val x = (khz * 1000.0 / maxHz * size.width).toFloat()
                    drawLine(grid, Offset(x, 0f), Offset(x, size.height), 1f)
                    khz += 5
                }
                curves?.let { (ca, cb) ->
                    fun plot(c: FloatArray, sampleRate: Int, color: Color) {
                        val nyq = sampleRate / 2.0
                        val path = Path()
                        val steps = min(c.size, 400)
                        for (s in 0 until steps) {
                            val k = s * (c.size - 1) / max(1, steps - 1)
                            val x = (k.toDouble() / (c.size - 1) * nyq / maxHz * size.width).toFloat()
                            if (s == 0) path.moveTo(x, y(c[k])) else path.lineTo(x, y(c[k]))
                        }
                        drawPath(path, color, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
                    }
                    plot(ca, a.sampleRate, colorA)
                    plot(cb, b.sampleRate, colorB)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("0", style = Kit.typography.labelSmall, color = Kit.colors.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Legend(colorA, "A"); Legend(colorB, "B")
                }
                Text(Fmt.kHz(maxHz), style = Kit.typography.labelSmall, color = Kit.colors.onSurfaceVariant)
            }
            Caption(stringResource(R.string.compare_avg_note))
        }
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(label, style = Kit.typography.labelMedium.copy(fontWeight = FontWeight.Bold))
    }
}

private class Row3(val label: String, val a: String, val b: String, val better: Int = -1)

/** Highest frequency the file keeps, for deciding which side has more top end; null when that is not known. */
private fun topEnd(r: AnalysisResult): Double? {
    val report = r.authenticity
    return report.cutoffHz ?: report.emptyAboveHz ?: r.info.nyquistHz.takeIf { report.shape == com.rotatsulabs.specty.audio.SpectrumShape.FULL_BAND }
}

@Composable
private fun MetricsTable(a: AnalysisResult, b: AnalysisResult) {
    val la = a.levels; val lb = b.levels
    val na = stringResource(R.string.stat_na)
    fun pick(x: Double?, y: Double?, higher: Boolean, margin: Double): Int {
        if (x == null || y == null || abs(x - y) < margin) return -1
        return if ((x > y) == higher) 0 else 1
    }
    val rows = listOf(
        Row3(stringResource(R.string.stat_codec), Codecs.displayName(a.info.codec), Codecs.displayName(b.info.codec)),
        Row3(stringResource(R.string.stat_sample_rate), Fmt.kHz(a.info.sampleRate.toDouble()), Fmt.kHz(b.info.sampleRate.toDouble())),
        Row3(stringResource(R.string.compare_bit_depth), a.info.bitDepth?.let { "$it-bit" } ?: na, b.info.bitDepth?.let { "$it-bit" } ?: na),
        Row3(stringResource(R.string.stat_bitrate), Fmt.bitrate(a.info.bitrateBps), Fmt.bitrate(b.info.bitrateBps)),
        Row3(stringResource(R.string.stat_duration), Fmt.duration(a.info.durationSec), Fmt.duration(b.info.durationSec)),
        Row3(stringResource(R.string.stat_size), Fmt.size(a.info.sizeBytes), Fmt.size(b.info.sizeBytes)),
        Row3(stringResource(R.string.stat_loudness), Fmt.lufs(la.lufs), Fmt.lufs(lb.lufs)),
        Row3(stringResource(R.string.stat_peak), Fmt.db(la.peakDb), Fmt.db(lb.peakDb)),
        Row3(stringResource(R.string.stat_true_peak), Fmt.dbtp(la.truePeakDbtp), Fmt.dbtp(lb.truePeakDbtp)),
        Row3(stringResource(R.string.stat_rms), Fmt.db(la.rmsDb), Fmt.db(lb.rmsDb)),
        Row3(stringResource(R.string.stat_dr_meter), la.drTt?.let { "DR${it.roundToInt()}" } ?: na, lb.drTt?.let { "DR${it.roundToInt()}" } ?: na, pick(la.drTt, lb.drTt, true, 1.0)),
        Row3(
            stringResource(R.string.stat_clipping),
            if (la.clippedSamples == 0L) stringResource(R.string.stat_none) else Fmt.count(la.clippedSamples),
            if (lb.clippedSamples == 0L) stringResource(R.string.stat_none) else Fmt.count(lb.clippedSamples),
            pick(la.clippedSamples.toDouble(), lb.clippedSamples.toDouble(), false, 1.0),
        ),
        Row3(stringResource(R.string.edge_cutoff), spectralEdge(a.authenticity).second, spectralEdge(b.authenticity).second, pick(topEnd(a), topEnd(b), true, 1000.0)),
        Row3(
            stringResource(R.string.stereo_correlation),
            la.correlation?.let { String.format(Locale.US, "%+.2f", it) } ?: na,
            lb.correlation?.let { String.format(Locale.US, "%+.2f", it) } ?: na,
        ),
    )
    Card {
        CardHeader(Icons.Rounded.TableRows, stringResource(R.string.compare_side_title))
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            Spacer(Modifier.weight(0.34f))
            Text("A", Modifier.weight(0.33f), style = Kit.typography.labelLarge, color = Kit.colors.primary)
            Text("B", Modifier.weight(0.33f), style = Kit.typography.labelLarge, color = Kit.colors.tertiary)
        }
        ItemColumn(outer = 16.dp) {
            rows.forEach { r ->
                item { shape ->
                    Surface(Modifier.fillMaxWidth(), shape, Kit.colors.surfaceContainerHigh) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(r.label, Modifier.weight(0.34f), style = Kit.typography.bodySmall, color = Kit.colors.onSurfaceVariant)
                            Cell(r.a, r.better == 0, Modifier.weight(0.33f))
                            Cell(r.b, r.better == 1, Modifier.weight(0.33f))
                        }
                    }
                }
            }
        }
        Caption(stringResource(R.string.compare_better_note))
    }
}

@Composable
private fun Cell(text: String, better: Boolean, modifier: Modifier) {
    Text(
        text, modifier,
        style = Kit.typography.bodyMedium.copy(fontFeatureSettings = "tnum", fontWeight = if (better) FontWeight.Bold else FontWeight.Normal),
        color = if (better) Kit.colors.primary else Kit.colors.onSurface,
        maxLines = 2, overflow = TextOverflow.Ellipsis,
    )
}

@Composable
private fun verdictShort(r: AnalysisResult): String {
    val v = when (r.authenticity.verdict) {
        com.rotatsulabs.specty.audio.Verdict.GENUINE -> stringResource(R.string.verdict_lossless)
        com.rotatsulabs.specty.audio.Verdict.HI_RES -> stringResource(R.string.verdict_short_hires)
        com.rotatsulabs.specty.audio.Verdict.LOSSY_SOURCE -> stringResource(R.string.verdict_short_lossy_source)
        com.rotatsulabs.specty.audio.Verdict.POSSIBLE_LOSSY_SOURCE -> stringResource(R.string.verdict_short_possible)
        com.rotatsulabs.specty.audio.Verdict.UPSAMPLED -> stringResource(R.string.verdict_short_upsampled)
        com.rotatsulabs.specty.audio.Verdict.BAND_LIMITED -> stringResource(R.string.verdict_short_band)
        com.rotatsulabs.specty.audio.Verdict.ROLLOFF -> stringResource(R.string.verdict_short_rolloff)
        com.rotatsulabs.specty.audio.Verdict.LOSSY_CODEC -> stringResource(R.string.verdict_short_codec)
        com.rotatsulabs.specty.audio.Verdict.DOLBY_ATMOS -> stringResource(R.string.verdict_atmos)
        com.rotatsulabs.specty.audio.Verdict.INCONCLUSIVE -> stringResource(R.string.verdict_head_inconclusive)
        com.rotatsulabs.specty.audio.Verdict.DAMAGED -> stringResource(R.string.verdict_head_damaged)
    }
    val evidence = when (r.authenticity.evidence) {
        com.rotatsulabs.specty.audio.Evidence.STRONG -> stringResource(R.string.insight_conf_high)
        com.rotatsulabs.specty.audio.Evidence.MODERATE -> stringResource(R.string.insight_conf_medium)
        com.rotatsulabs.specty.audio.Evidence.LIMITED -> stringResource(R.string.insight_conf_low)
        null -> null
    }
    return if (evidence != null) "$v ($evidence)" else v
}
