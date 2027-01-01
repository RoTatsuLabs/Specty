package com.rotatsulabs.specty.ui.screens

import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rotatsulabs.specty.R
import com.rotatsulabs.specty.audio.AudioInfo
import com.rotatsulabs.specty.audio.LevelStats
import com.rotatsulabs.specty.audio.MediaProbe
import com.rotatsulabs.specty.audio.ReplayGain
import com.rotatsulabs.specty.audio.SameSong
import com.rotatsulabs.specty.audio.Spot
import com.rotatsulabs.specty.audio.AnalysisResult
import com.rotatsulabs.specty.data.Track
import com.rotatsulabs.specty.kit.Kit
import com.rotatsulabs.specty.kit.Text
import com.rotatsulabs.specty.ui.components.Fmt
import com.rotatsulabs.specty.ui.components.withoutExplicitMark
import com.rotatsulabs.specty.ui.design.components.ButtonKind
import com.rotatsulabs.specty.ui.design.components.ExpressiveButton
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val SPOTS_SHOWN = 12
private const val COPIES_SHOWN = 5

/** Starting just ahead of a place lets it be heard coming. */
private const val LEAD_IN_SEC = 0.5

/** Where the track clips or drops to silence; tapping a time goes there in the spectrogram. */
@Composable
internal fun SpotsCard(levels: LevelStats, onJump: (Double) -> Unit) {
    val gaps = levels.silence?.gapSpots.orEmpty()
    if (levels.clipSpots.isEmpty() && gaps.isEmpty()) return
    Card {
        CardHeader(Icons.Rounded.Place, stringResource(R.string.spots_title))
        SpotGroup(stringResource(R.string.spots_clipping), levels.clipSpots, onJump)
        SpotGroup(stringResource(R.string.spots_gaps), gaps, onJump)
        Caption(stringResource(R.string.spots_note))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpotGroup(label: String, spots: List<Spot>, onJump: (Double) -> Unit) {
    if (spots.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = Kit.colors.onSurfaceVariant, style = Kit.typography.labelMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            spots.take(SPOTS_SHOWN).forEach { spot ->
                ExpressiveButton(Fmt.duration(spot.atSec), { onJump((spot.atSec - LEAD_IN_SEC).coerceAtLeast(0.0)) }, kind = ButtonKind.Tonal)
            }
        }
        if (spots.size > SPOTS_SHOWN) Caption(stringResource(R.string.spots_more, spots.size - SPOTS_SHOWN))
    }
}

/** How the file's ReplayGain tag compares with what its samples call for. */
@Composable
internal fun ReplayGainCard(tags: List<Pair<String, String>>, lufs: Double?) {
    val check = ReplayGain.check(tags, lufs) ?: return
    fun db(value: Double) = String.format(Locale.US, "%+.1f dB", value).replace('-', '\u2212')
    val missing = stringResource(R.string.replaygain_none)
    Card {
        CardHeader(Icons.Rounded.Tune, "ReplayGain")
        ReadingGrid(
            buildList {
                add(Reading(stringResource(R.string.replaygain_tagged), check.taggedDb?.let(::db) ?: missing))
                add(Reading(stringResource(R.string.replaygain_measured), db(check.measuredDb)))
                check.albumDb?.let { add(Reading(stringResource(R.string.replaygain_album), db(it))) }
            },
        )
        val difference = check.differenceDb
        Caption(
            when {
                difference == null -> stringResource(R.string.replaygain_untagged)
                check.matches -> stringResource(R.string.replaygain_matches)
                else -> stringResource(R.string.replaygain_off, String.format(Locale.US, "%.1f", abs(difference)))
            },
        )
    }
}

/** Bits spent along the track. Read from the file only when shown; uncompressed audio has nothing to show. */
@Composable
internal fun BitrateCard(uri: Uri, info: AudioInfo) {
    if (info.codec.startsWith("pcm_") || info.codec.startsWith("dsd_")) return
    val context = LocalContext.current.applicationContext
    val read by produceState<FloatArray?>(null, uri) {
        value = withContext(Dispatchers.IO) { MediaProbe.bitrate(context, uri, info.durationSec) }
    }
    val kbps = read ?: return
    val line = Kit.colors.primary
    val guide = Kit.colors.outlineVariant
    val top = remember(kbps) { kbps.max().coerceAtLeast(1f) }
    val average = remember(kbps) { kbps.average().toFloat() }
    val low = remember(kbps) { kbps.min() }
    fun rate(value: Float) = "${value.roundToInt()} kbps"
    Card {
        CardHeader(Icons.Rounded.Speed, stringResource(R.string.bitrate_title))
        val description = stringResource(R.string.bitrate_description, low.roundToInt(), top.roundToInt(), average.roundToInt())
        Canvas(Modifier.fillMaxWidth().height(96.dp).semantics { contentDescription = description }) {
            fun yOf(value: Float) = size.height * (1f - value / top * 0.95f)
            val path = Path()
            kbps.forEachIndexed { i, value ->
                val x = i.toFloat() / (kbps.size - 1) * size.width
                if (i == 0) path.moveTo(x, yOf(value)) else path.lineTo(x, yOf(value))
            }
            drawLine(
                guide, Offset(0f, yOf(average)), Offset(size.width, yOf(average)),
                strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
            )
            drawPath(path, line, style = Stroke(width = 2.dp.toPx()))
        }
        ReadingGrid(
            listOf(
                Reading(stringResource(R.string.bitrate_average), rate(average)),
                Reading(stringResource(R.string.bitrate_range), "${low.roundToInt()}\u2013${rate(top)}"),
            ),
        )
    }
}

/** Other files in the library that look like the same recording, one tap from a side-by-side comparison. */
@Composable
internal fun OtherCopiesCard(result: AnalysisResult, tracks: List<Track>, onCompare: (Uri) -> Unit) {
    val info = result.info
    val copies = remember(result.uri, tracks) {
        val artist = info.tags.firstOrNull { it.first.equals("artist", ignoreCase = true) }?.second
        val length = (info.durationSec * 1000).toLong()
        tracks.filter { track ->
            // The same file picked another way has the same name and size.
            track.uri != result.uri && !(track.fileName == info.displayName && track.sizeBytes == info.sizeBytes) &&
                SameSong.matches(info.title, artist, length, track.title, track.artist, track.durationMs)
        }.take(COPIES_SHOWN)
    }
    if (copies.isEmpty()) return
    Card {
        CardHeader(Icons.Rounded.LibraryMusic, stringResource(R.string.copies_title))
        copies.forEach { track ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(track.title.withoutExplicitMark(), style = Kit.typography.titleSmall, maxLines = 2)
                    Text(
                        "${track.extension} \u00B7 ${Fmt.size(track.sizeBytes)}",
                        color = Kit.colors.onSurfaceVariant,
                        style = Kit.typography.bodySmall,
                    )
                }
                ExpressiveButton(
                    stringResource(R.string.compare_title), { onCompare(track.uri) },
                    kind = ButtonKind.Tonal, icon = Icons.AutoMirrored.Rounded.CompareArrows,
                )
            }
        }
    }
}
