package com.rotatsulabs.specty.ui.spectrogram

import com.rotatsulabs.specty.dev.AppLog
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.rotatsulabs.specty.R
import com.rotatsulabs.specty.audio.FreqScale
import com.rotatsulabs.specty.audio.Spectrogram
import com.rotatsulabs.specty.kit.ButtonSize
import com.rotatsulabs.specty.kit.ButtonStyle
import com.rotatsulabs.specty.kit.Icon as KitIcon
import com.rotatsulabs.specty.kit.IconButton as KitIconButton
import com.rotatsulabs.specty.kit.Kit
import com.rotatsulabs.specty.kit.Menu as KitMenu
import com.rotatsulabs.specty.kit.MenuItem as KitMenuItem
import com.rotatsulabs.specty.kit.OverlayPill
import com.rotatsulabs.specty.kit.ProgressTrack
import com.rotatsulabs.specty.kit.Surface as KitSurface
import com.rotatsulabs.specty.kit.Text as KitText
import com.rotatsulabs.specty.ui.components.Fmt
import com.rotatsulabs.specty.ui.components.rememberStorageGate
import com.rotatsulabs.specty.ui.components.viewLabels
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SpectrogramCard(
    spectrogram: Spectrogram,
    modifier: Modifier = Modifier,
    title: String = stringResource(R.string.spec_title),
    onFullscreen: ((view: Int) -> Unit)? = null,
    cutoffHz: Double? = null,
    playback: Playback? = null,
    coverUri: android.net.Uri? = null,
) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    if (selected >= spectrogram.views.size) selected = 0

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    val prefs = context.getSharedPreferences("specty", android.content.Context.MODE_PRIVATE)
    var paletteIndex by remember {
        mutableIntStateOf(prefs.getInt("spectrogram_palette", 0).coerceIn(0, SpectrogramPalette.entries.lastIndex))
    }
    val palette = SpectrogramPalette.entries[paletteIndex]
    var options by remember { mutableStateOf(SpecOptions.load(prefs)) }
    val save = rememberStorageGate {
        saving = true
        val view = selected
        val chosen = palette
        scope.launch {
            try {
                val cover = coverUri?.let { com.rotatsulabs.specty.data.CoverArt.load(context, it, 512) }
                val uri = withContext(Dispatchers.Default) {
                    val bmp = SpectrogramExporter.render(spectrogram, view, chosen, title, options, cutoffHz, cover)
                    try {
                        SpectrogramExporter.saveToGallery(context, bmp, "$title ${spectrogram.displayLabels[view]}")
                    } finally {
                        bmp.recycle()
                    }
                }
                Toast.makeText(
                    context,
                    context.getString(if (uri != null) R.string.toast_saved_gallery else R.string.toast_save_failed),
                    Toast.LENGTH_SHORT,
                ).show()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                AppLog.e("Export", e) { "Cannot save the spectrogram image" }
                Toast.makeText(context, R.string.toast_save_failed, Toast.LENGTH_SHORT).show()
            } finally {
                saving = false
            }
        }
    }

    val image by produceState<ImageBitmap?>(initialValue = null, spectrogram, selected, palette, options.log, options.range) {
        value = withContext(Dispatchers.Default) {
            SpectrogramRenderer.render(spectrogram, selected, palette, options).asImageBitmap()
        }
    }

    // Left-to-right wipe whenever a fresh image arrives (first load, channel or palette change).
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(image) {
        if (image != null) {
            reveal.snapTo(0f)
            reveal.animateTo(1f, tween(900, easing = FastOutSlowInEasing))
        }
    }

    if (playback != null) {
        val failed = playback.failed
        LaunchedEffect(failed) {
            if (failed) Toast.makeText(context, context.getString(R.string.toast_play_failed), Toast.LENGTH_SHORT).show()
        }
    }

    val measurer = rememberTextMeasurer()
    val colors = Kit.colors
    val axisColor = colors.onSurfaceVariant
    val labelStyle = Kit.typography.labelSmall.copy(
        fontWeight = FontWeight.Bold,
        color = Color.White,
        shadow = Shadow(Color.Black, blurRadius = 6f),
    )

    KitSurface(
        modifier = modifier.fillMaxWidth(),
        shape = Kit.shapes.extraLarge,
        color = colors.surfaceContainer,
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            fun set(o: SpecOptions) { options = o; o.save(prefs) }
            val labels = viewLabels(spectrogram)
            val codes = spectrogram.displayLabels
            var open by remember { mutableStateOf(false) }

            val seekable = if (playback == null) Modifier else Modifier
                .pointerInput(playback, spectrogram.durationSec) {
                    val ms = (spectrogram.durationSec * 1000).toLong()
                    detectTapGestures { p -> playback.seekTo(p.x / size.width, ms) }
                }
                .pointerInput(playback, spectrogram.durationSec) {
                    val ms = (spectrogram.durationSec * 1000).toLong()
                    detectHorizontalDragGestures { change, _ -> playback.seekTo(change.position.x / size.width, ms) }
                }
            Box {
                Canvas(Modifier.fillMaxWidth().aspectRatio(2.05f).clip(Kit.shapes.largeIncreased).then(seekable)) {
                    drawRect(Color.Black)
                    image?.let { img ->
                        clipRect(right = size.width * reveal.value) {
                            drawImage(
                                image = img,
                                srcOffset = IntOffset.Zero,
                                srcSize = IntSize(img.width, img.height),
                                dstOffset = IntOffset.Zero,
                                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                                filterQuality = FilterQuality.Medium,
                            )
                        }
                    }
                    val scrim = 36.dp.toPx()
                    drawRect(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)),
                            startY = size.height - scrim,
                            endY = size.height,
                        ),
                        topLeft = Offset(0f, size.height - scrim),
                        size = Size(size.width, scrim),
                    )

                    val inset = 10.dp.toPx()
                    // Frequency labels stay clear of the controls above and the time labels below.
                    val nyquist = spectrogram.sampleRate / 2.0
                    for (hz in FreqScale.ticks(nyquist, options.log)) {
                        val y = size.height * (1f - FreqScale.hzToFrac(hz, nyquist, options.log).toFloat())
                        val layout = measurer.measure(FreqScale.label(hz), labelStyle)
                        val labelTop = y - layout.size.height / 2f
                        if (labelTop >= 46.dp.toPx() && labelTop + layout.size.height <= size.height - 22.dp.toPx()) {
                            drawText(layout, topLeft = Offset(inset, labelTop))
                        }
                    }
                    if (options.cutoffLine && cutoffHz != null && cutoffHz < nyquist * 0.99) {
                        val y = size.height * (1f - FreqScale.hzToFrac(cutoffHz, nyquist, options.log).toFloat())
                        drawLine(
                            Color.White.copy(alpha = 0.9f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                        )
                    }

                    // Playhead
                    if (playback != null && (playback.playing || playback.positionMs > 0L) && spectrogram.durationSec > 0.0) {
                        val frac = (playback.positionMs / 1000.0 / spectrogram.durationSec).toFloat().coerceIn(0f, 1f)
                        val x = size.width * frac
                        drawLine(Color.White, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2.dp.toPx())
                    }

                    // Time labels
                    val duration = spectrogram.durationSec
                    val step = listOf(5, 10, 15, 30, 60, 120, 300, 600, 900, 1800).firstOrNull { duration / it <= 3.0 } ?: 3600
                    var t = 0
                    while (t <= duration) {
                        val layout = measurer.measure(Fmt.duration(t.toDouble()), labelStyle)
                        val x = if (t == 0) inset else size.width * (t / duration).toFloat() - layout.size.width / 2f
                        if (t == 0 || x + layout.size.width <= size.width - inset) {
                            drawText(layout, topLeft = Offset(x, size.height - 6.dp.toPx() - layout.size.height))
                        }
                        t += step
                    }
                }

                // The pills are 36 dp inside 48 dp touch targets, so these paddings put them 8 dp from the edges.
                Row(
                    Modifier.fillMaxWidth().padding(start = 8.dp, top = 2.dp, end = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box {
                        OverlayPill(onClick = { open = true }) {
                            KitIcon(Icons.AutoMirrored.Outlined.VolumeDown, null, size = 18.dp)
                            KitText(labels[selected], maxLines = 1)
                            KitIcon(Icons.Rounded.KeyboardArrowDown, null, size = 18.dp)
                        }
                        KitMenu(expanded = open, onDismiss = { open = false }) {
                            labels.forEachIndexed { index, label ->
                                val name = channelName(codes[index], spectrogram.views.size - 1)
                                KitMenuItem(
                                    text = name ?: label,
                                    selected = index == selected,
                                    onClick = { selected = index; open = false },
                                    trailing = codes[index].takeIf { name != null },
                                )
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    if (cutoffHz != null) {
                        val on = options.cutoffLine
                        val description = stringResource(R.string.spec_cutoff_tag, Fmt.kHz(cutoffHz))
                        OverlayPill(
                            onClick = { set(options.copy(cutoffLine = !on)) },
                            modifier = Modifier.semantics { contentDescription = description },
                            checked = on,
                            container = if (on) colors.primary else Color.Black.copy(alpha = 0.55f),
                            contentColor = if (on) colors.onPrimary else Color.White,
                            padding = 16.dp,
                        ) {
                            if (on) KitIcon(Icons.Rounded.Check, null, size = 18.dp)
                            KitText(Fmt.kHz(cutoffHz), maxLines = 1)
                        }
                    }
                    if (onFullscreen != null) {
                        OverlayPill(onClick = { onFullscreen(selected) }, padding = 0.dp) {
                            KitIcon(Icons.Rounded.Fullscreen, stringResource(R.string.spec_fullscreen), size = 20.dp)
                        }
                    }
                }
            }

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KitText(decibels(options.range.floor), style = Kit.typography.bodySmall, color = axisColor)
                Box(
                    Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(Brush.horizontalGradient(SpectrogramRenderer.gradientColors(palette))),
                )
                KitText(decibels(options.range.ceil), style = Kit.typography.bodySmall, color = axisColor)
            }

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (playback != null) {
                    KitIconButton(
                        onClick = { playback.toggle() },
                        icon = if (playback.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(if (playback.playing) R.string.spec_pause else R.string.spec_play),
                        style = ButtonStyle.Filled,
                        size = ButtonSize.Compact,
                        enabled = !playback.failed,
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ProgressTrack((playback.positionMs / 1000.0 / spectrogram.durationSec.coerceAtLeast(0.001)).toFloat())
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            KitText(Fmt.duration(playback.positionMs / 1000.0), style = Kit.typography.bodySmall, color = axisColor)
                            KitText(Fmt.duration(spectrogram.durationSec), style = Kit.typography.bodySmall, color = axisColor)
                        }
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
                KitIconButton(
                    onClick = { if (!saving) save() },
                    icon = Icons.Rounded.FileDownload,
                    contentDescription = stringResource(if (saving) R.string.spec_saving else R.string.save_image),
                    enabled = !saving,
                )
            }

            KitText(
                stringResource(R.string.spec_sample_rate, Fmt.kHz(spectrogram.sampleRate.toDouble())) + " · " +
                    stringResource(R.string.spec_nyquist, Fmt.kHz(spectrogram.sampleRate / 2.0)),
                style = Kit.typography.bodySmall,
                color = axisColor,
            )
        }
    }
}

private fun decibels(value: Int): String = (if (value < 0) "\u2212${-value}" else "$value") + " dBFS"

/** The speaker a channel code stands for, or null for the mix and for channels without a known place. */
@Composable
private fun channelName(code: String, channels: Int): String? {
    val res = when (code) {
        "L" -> if (channels == 2) R.string.speaker_left else R.string.speaker_front_left
        "R" -> if (channels == 2) R.string.speaker_right else R.string.speaker_front_right
        "FL" -> R.string.speaker_front_left
        "FR" -> R.string.speaker_front_right
        "C" -> R.string.speaker_center
        "LFE" -> R.string.speaker_subwoofer
        "Ls" -> R.string.speaker_surround_left
        "Rs" -> R.string.speaker_surround_right
        "Lb", "BL" -> R.string.speaker_rear_left
        "Rb", "BR" -> R.string.speaker_rear_right
        else -> return null
    }
    return stringResource(res)
}
