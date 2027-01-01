package com.rotatsulabs.specty.ui.screens

import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rotatsulabs.specty.R
import com.rotatsulabs.specty.audio.ChannelDetail
import com.rotatsulabs.specty.audio.CompareMath
import com.rotatsulabs.specty.audio.Insights
import com.rotatsulabs.specty.audio.LevelStats
import com.rotatsulabs.specty.audio.Spectrogram
import com.rotatsulabs.specty.audio.StereoDetail
import com.rotatsulabs.specty.audio.Tone
import com.rotatsulabs.specty.data.CoverArt
import com.rotatsulabs.specty.kit.Kit
import com.rotatsulabs.specty.kit.Text
import com.rotatsulabs.specty.ui.components.Fmt
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The app's reference level: the one Apple Music's Sound Check brings tracks to. */
private const val REFERENCE_LUFS = -16.0

/** A cover with a side below this looks soft when shown large. */
private const val SMALL_COVER_PX = 500

private val NOTES = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

private fun decimal(v: Double) = if (v <= -150.0) "\u2212\u221E" else String.format(Locale.US, "%.1f", v).replace('-', '\u2212')

private fun signed(v: Double) = (if (v > 0.05) "+" else "") + decimal(v)

/** One measurement: what it is, its value, and where in the track it happened. */
internal class Reading(val label: String, val value: String, val note: String? = null)

/** Readings two to a row. */
@Composable
internal fun ReadingGrid(readings: List<Reading>) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        readings.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { reading ->
                    Column(Modifier.weight(1f)) {
                        Text(reading.label, color = Kit.colors.onSurfaceVariant, style = Kit.typography.labelMedium)
                        Text(reading.value, style = Kit.typography.titleMedium)
                        reading.note?.let { Text(it, color = Kit.colors.onSurfaceVariant, style = Kit.typography.labelSmall) }
                    }
                }
                if (pair.size == 1) Column(Modifier.weight(1f)) {}
            }
        }
    }
}

/** One channel's peaks, overs, clipping and DR. */
@Composable
internal fun ChannelReadings(detail: ChannelDetail) {
    val at = stringResource(R.string.measure_at)
    fun at(seconds: Double) = String.format(at, Fmt.duration(seconds))
    ReadingGrid(
        buildList {
            add(Reading(stringResource(R.string.measure_true_peak), "${signed(detail.truePeakDbtp)} dBTP", at(detail.truePeakAtSec)))
            add(Reading(stringResource(R.string.measure_peak_at), Fmt.duration(detail.peakAtSec)))
            add(Reading(stringResource(R.string.measure_overs), detail.overs.toString()))
            add(Reading(stringResource(R.string.measure_clip_runs), detail.clippedRuns.toString()))
            detail.dr?.let { add(Reading("DR", decimal(it))) }
        },
    )
}

/** How much the channels differ and how long they cancel each other. */
@Composable
internal fun StereoReadings(stereo: StereoDetail) {
    ReadingGrid(
        buildList {
            add(Reading(stringResource(R.string.measure_side_mid), "${decimal(stereo.sideToMidDb)} dB"))
            stereo.highSideToMidDb?.let { add(Reading(stringResource(R.string.measure_side_mid_highs), "${decimal(it)} dB")) }
            add(Reading(stringResource(R.string.measure_out_of_phase), "${stereo.outOfPhaseSeconds} s"))
        },
    )
}

/** Quiet time at both ends and inside the track. */
@Composable
internal fun SilenceCard(levels: LevelStats) {
    val silence = levels.silence ?: return
    Card {
        CardHeader(Icons.Rounded.HourglassEmpty, stringResource(R.string.measure_silence))
        ReadingGrid(
            listOf(
                Reading(stringResource(R.string.measure_silence_start), "${decimal(silence.leadingSec)} s"),
                Reading(stringResource(R.string.measure_silence_end), "${decimal(silence.trailingSec)} s"),
                Reading(stringResource(R.string.measure_gaps), silence.gaps.toString()),
                Reading(stringResource(R.string.measure_gaps_total), "${decimal(silence.gapsSec)} s"),
            ),
        )
    }
}

/** Average and peak level at every frequency, with the cutoff the verdict found. */
@Composable
internal fun SpectrumCard(spectrogram: Spectrogram, cutoffHz: Double?) {
    val curves by produceState<Pair<FloatArray, FloatArray>?>(null, spectrogram) {
        value = withContext(Dispatchers.Default) { CompareMath.averageSpectrum(spectrogram) to Insights.peakSpectrum(spectrogram) }
    }
    val (average, peak) = curves ?: return
    val nyquist = spectrogram.sampleRate / 2.0
    val averageColor = Kit.colors.primary
    val peakColor = Kit.colors.tertiary
    val cutoffColor = Kit.colors.error
    val grid = Kit.colors.outlineVariant
    Card {
        CardHeader(Icons.AutoMirrored.Rounded.ShowChart, stringResource(R.string.measure_spectrum))
        Canvas(Modifier.fillMaxWidth().height(160.dp)) {
            val floor = Spectrogram.MIN_DB.toFloat()
            fun y(db: Float) = size.height * (1f - ((db - floor) / -floor).coerceIn(0f, 1f))
            fun curve(values: FloatArray) = Path().apply {
                values.forEachIndexed { i, v ->
                    val x = size.width * i / (values.size - 1).coerceAtLeast(1)
                    if (i == 0) moveTo(x, y(v)) else lineTo(x, y(v))
                }
            }
            for (i in 1..3) drawLine(grid, Offset(0f, size.height * i / 4f), Offset(size.width, size.height * i / 4f))
            drawPath(curve(peak), peakColor, style = Stroke(1.dp.toPx()))
            drawPath(curve(average), averageColor, style = Stroke(2.dp.toPx()))
            cutoffHz?.let {
                val x = (size.width * (it / nyquist)).toFloat().coerceIn(0f, size.width)
                val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
                drawLine(cutoffColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.5.dp.toPx(), pathEffect = dash)
            }
        }
        Row {
            listOf(0.0, nyquist / 2, nyquist).forEachIndexed { i, hz ->
                Text(
                    "${decimal(hz / 1000)} kHz",
                    Modifier.weight(1f),
                    color = Kit.colors.onSurfaceVariant,
                    style = Kit.typography.labelSmall,
                    textAlign = listOf(TextAlign.Start, TextAlign.Center, TextAlign.End)[i],
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(stringResource(R.string.measure_average), color = averageColor, style = Kit.typography.labelMedium)
            Text(stringResource(R.string.stat_peak), color = peakColor, style = Kit.typography.labelMedium)
            cutoffHz?.let {
                Text("${stringResource(R.string.spec_cutoff)} ${decimal(it / 1000)} kHz", color = cutoffColor, style = Kit.typography.labelMedium)
            }
        }
    }
    ToneCard(Insights.tone(average, spectrogram.sampleRate))
}

/** Where the energy sits, band by band. */
@Composable
private fun ToneCard(tone: Tone) {
    Card {
        CardHeader(Icons.Rounded.Equalizer, stringResource(R.string.measure_tone))
        ToneRow("Sub", tone.subDb)
        ToneRow("Bass", tone.bassDb)
        ToneRow("Mid", tone.midDb)
        ToneRow("Treble", tone.trebleDb)
        ToneRow("Air", tone.airDb)
    }
}

@Composable
private fun ToneRow(name: String, db: Double) {
    // The bar spans 48 dB below the whole signal.
    ScoreRow(name, "${decimal(db)} dB", ((db + 48.0) / 48.0).toFloat())
}

/** A name, a bar and its figure on one line. */
@Composable
private fun ScoreRow(name: String, value: String, fraction: Float) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(name, Modifier.width(96.dp), color = Kit.colors.onSurfaceVariant, style = Kit.typography.labelLarge, maxLines = 1)
        Box(Modifier.weight(1f).height(8.dp).clip(CircleShape).background(Kit.colors.surfaceContainerHighest)) {
            Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().background(Kit.colors.primary))
        }
        Text(value, Modifier.width(72.dp), style = Kit.typography.titleSmall, textAlign = TextAlign.End, maxLines = 1)
    }
}

/** One score for how the track was mastered, and the three parts it is made of. */
@Composable
internal fun MasteringCard(levels: LevelStats, durationSec: Double) {
    val mastering = Insights.mastering(levels, durationSec) ?: return
    Card {
        CardHeader(Icons.Rounded.Grade, stringResource(R.string.measure_mastering), "${mastering.score}/100")
        ScoreRow(stringResource(R.string.measure_dynamics), "${mastering.dynamics}/50", mastering.dynamics / 50f)
        ScoreRow(stringResource(R.string.measure_headroom), "${mastering.peaks}/25", mastering.peaks / 25f)
        ScoreRow(stringResource(R.string.measure_clipping), "${mastering.clipping}/25", mastering.clipping / 25f)
        Caption(stringResource(R.string.measure_mastering_note))
    }
}

/** Tempo and key, when they were heard. */
@Composable
internal fun MusicCard(levels: LevelStats) {
    val music = levels.music ?: return
    val readings = buildList {
        music.bpm?.let { add(Reading("BPM", String.format(Locale.US, "%.0f", it))) }
        music.pitchClass?.let {
            val mode = stringResource(if (music.minor) R.string.measure_minor else R.string.measure_major)
            add(Reading(stringResource(R.string.measure_key), "${NOTES[it]} $mode"))
        }
    }
    Card {
        CardHeader(Icons.Rounded.MusicNote, stringResource(R.string.measure_music))
        ReadingGrid(readings)
    }
}

/** How much the loudness moves, its loudest moments and the gain that would level the track. */
@Composable
internal fun LoudnessCard(levels: LevelStats) {
    val details = levels.loudnessDetails ?: return
    val at = stringResource(R.string.measure_at)
    fun at(seconds: Double) = String.format(at, Fmt.duration(seconds))
    val readings = buildList {
        details.range?.let { add(Reading(stringResource(R.string.measure_range), "${decimal(it)} LU")) }
        add(Reading(stringResource(R.string.measure_momentary), "${decimal(details.maxMomentary)} LUFS", at(details.maxMomentaryAtSec)))
        details.maxShortTerm?.let { add(Reading(stringResource(R.string.measure_short_term), "${decimal(it)} LUFS", at(details.maxShortTermAtSec))) }
        levels.lufs?.let {
            add(Reading(stringResource(R.string.measure_plr), "${decimal(levels.truePeakDbtp - it)} dB"))
            add(Reading(stringResource(R.string.measure_gain), "${signed(REFERENCE_LUFS - it)} dB", stringResource(R.string.measure_gain_note)))
        }
    }
    Card {
        CardHeader(Icons.Rounded.Speed, stringResource(R.string.measure_loudness))
        ReadingGrid(readings)
    }
}

/** How far each service would turn the track down or up to reach its own level. */
@Composable
internal fun StreamingCard(levels: LevelStats) {
    val lufs = levels.lufs ?: return
    // Spotify lifts a quiet track only as far as 1 dB below full scale; the other two are shown as turning down only.
    val wanted = -14.0 - lufs
    val room = max(0.0, -1.0 - levels.truePeakDbtp)
    val spotify = min(wanted, room)
    val limited = if (wanted > room + 0.05) stringResource(R.string.measure_streaming_limited) else null
    Card {
        CardHeader(Icons.Rounded.CloudQueue, stringResource(R.string.measure_streaming))
        ReadingGrid(
            listOf(
                Reading("Apple Music", "${signed(min(0.0, REFERENCE_LUFS - lufs))} dB", "\u221216 LUFS"),
                Reading("Spotify", "${signed(spotify)} dB", limited ?: "\u221214 LUFS"),
                Reading("YouTube", "${signed(min(0.0, wanted))} dB", "\u221214 LUFS"),
            ),
        )
        Caption(stringResource(R.string.measure_streaming_note))
    }
}

/** The picture inside the file's tags, and whether it is large enough to look sharp. */
@Composable
internal fun CoverCard(uri: Uri) {
    val context = LocalContext.current.applicationContext
    // A one-item list once the file has been read, so "still reading" and "no cover" stay apart.
    val read by produceState<List<CoverArt.Embedded?>?>(null, uri) { value = listOf(CoverArt.inspect(context, uri)) }
    val result = read ?: return
    val art = result.first()
    Card {
        CardHeader(Icons.Rounded.Image, stringResource(R.string.measure_cover))
        if (art == null) {
            Caption(stringResource(R.string.measure_cover_none))
        } else {
            ReadingGrid(
                listOf(
                    Reading(stringResource(R.string.measure_cover_resolution), "${art.width} \u00D7 ${art.height}"),
                    Reading(stringResource(R.string.measure_cover_format), art.mime?.substringAfter('/')?.uppercase(Locale.US) ?: stringResource(R.string.stat_na)),
                    Reading(stringResource(R.string.stat_size), Fmt.size(art.bytes.toLong())),
                ),
            )
            if (min(art.width, art.height) < SMALL_COVER_PX) Caption(stringResource(R.string.measure_cover_small))
        }
    }
}
