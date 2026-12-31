package com.rotatsulabs.specty.ui.screens

import android.net.Uri
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rotatsulabs.specty.R
import com.rotatsulabs.specty.audio.Verdict
import com.rotatsulabs.specty.audio.WindowFn
import com.rotatsulabs.specty.data.Track
import com.rotatsulabs.specty.ui.LocalRowStyle
import com.rotatsulabs.specty.ui.RowStyle
import com.rotatsulabs.specty.ui.design.Corners
import com.rotatsulabs.specty.ui.design.components.NavLabels
import com.rotatsulabs.specty.ui.design.components.SpectyNavigationBar
import com.rotatsulabs.specty.ui.design.components.VerdictLabel
import com.rotatsulabs.specty.ui.design.components.groupCorners
import com.rotatsulabs.specty.ui.spectrogram.SpectrogramPalette
import com.rotatsulabs.specty.ui.spectrogram.SpectrogramRenderer
import com.rotatsulabs.specty.ui.spectrogram.SpectrogramSample
import com.rotatsulabs.specty.ui.spectyNavItems
import com.rotatsulabs.specty.kit.FluidField
import com.rotatsulabs.specty.kit.LocalFluid
import com.rotatsulabs.specty.kit.LocalFluidField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/** The first item of a settings group: what the settings under it change. */
@Composable
private fun PreviewItem(corners: Corners, content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = corners.toShape(), color = MaterialTheme.colorScheme.surfaceContainer, content = content)
}

private val barHeights = floatArrayOf(
    0.35f, 0.55f, 0.8f, 0.62f, 0.95f, 0.7f, 0.5f, 0.76f, 0.6f, 0.88f, 0.52f, 0.66f,
    0.44f, 0.72f, 0.58f, 0.4f, 0.5f, 0.3f, 0.36f, 0.22f, 0.28f, 0.16f, 0.12f, 0.08f,
)

/** A result, a spectrum and the three accent colours, in the colours picked below. */
@Composable
internal fun ThemePreview(corners: Corners) {
    val scheme = MaterialTheme.colorScheme
    PreviewItem(corners) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                VerdictLabel(Verdict.GENUINE)
                Spacer(Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(scheme.primary, scheme.secondary, scheme.tertiary).forEach {
                        Box(Modifier.size(18.dp).clip(CircleShape).background(it))
                    }
                }
            }
            Canvas(Modifier.fillMaxWidth().height(56.dp)) {
                val step = size.width / barHeights.size
                val brush = Brush.horizontalGradient(listOf(scheme.primary, scheme.tertiary))
                barHeights.forEachIndexed { i, h ->
                    val bar = Size(step * 0.62f, size.height * h)
                    drawRoundRect(brush, Offset(i * step, size.height - bar.height), bar, CornerRadius(bar.width / 2f))
                }
            }
        }
    }
}

private fun sampleTrack(title: String, artist: String, path: String) =
    Track(Uri.parse("content://preview/$path"), title, artist, null, 247_000L, 0L, path.substringAfterLast("%2F"))

/** Two rows drawn by the library's own row, with the list settings below applied. */
@Composable
internal fun ListPreview(style: RowStyle, tracks: List<Track>, corners: Corners) {
    val title = stringResource(R.string.settings_preview_title)
    val artist = stringResource(R.string.settings_preview_sub)
    val rows = remember(tracks, title, artist) {
        val sample = sampleTrack(title, artist, "primary%3AMusic%2FSpecty%2Fsample.flac")
        List(2) { tracks.getOrNull(it) ?: sample }
    }
    PreviewItem(corners) {
        CompositionLocalProvider(LocalRowStyle provides style) {
            Column(Modifier.padding(8.dp).animateContentSize(spring(dampingRatio = 1f, stiffness = 380f)), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                rows.forEachIndexed { index, track ->
                    TrackRow(
                        track = track,
                        index = index,
                        verdict = if (index == 0) Verdict.GENUINE else Verdict.POSSIBLE_LOSSY_SOURCE,
                        onOpen = { _, _ -> },
                        corners = groupCorners(index, rows.size),
                    )
                }
            }
        }
    }
}

/** The real floating bar, so it can be held, swiped and tapped here exactly as in the library. */
@Composable
internal fun NavPreview(labels: NavLabels, corners: Corners) {
    var tab by remember { mutableIntStateOf(0) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val items = spectyNavItems()
    val fluid = LocalFluid.current
    // Its own field: the real bar under Settings is not a neighbour of this one.
    val field = remember { FluidField() }
    PreviewItem(corners) {
        CompositionLocalProvider(LocalFluidField provides field) {
            SpectyNavigationBar(
                // Search is the last item. It opens into its field as in the library, only with nothing to search.
                items, if (searching) items.lastIndex else tab,
                {
                    searching = it == items.lastIndex
                    if (!searching) {
                        tab = it
                        query = ""
                    }
                },
                Modifier.fillMaxWidth().padding(8.dp),
                separated = 1, searching = searching, query = query, onQuery = { query = it },
                placeholder = stringResource(R.string.library_search), backTo = tab,
                labels = labels, embedded = true, fluid = fluid,
            )
        }
    }
}

private const val SAMPLE_RATE = 44_100.0

/** A synthetic spectrogram drawn with the chosen window and palette, with its frequency scale and resolution. */
@Composable
internal fun SpectrogramPreview(fftSize: Int, window: WindowFn, palette: SpectrogramPalette, corners: Corners) {
    val bitmap by produceState<ImageBitmap?>(null, fftSize, window, palette) {
        value = withContext(Dispatchers.Default) {
            SpectrogramRenderer.render(SpectrogramSample.build(fftSize, window), 0, palette).asImageBitmap()
        }
    }
    val description = stringResource(R.string.settings_spec_preview_desc)
    val scheme = MaterialTheme.colorScheme
    PreviewItem(corners) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                Modifier.fillMaxWidth().height(180.dp).clip(groupCorners(0, 1).toShape()).background(Color.Black)
                    .semantics { contentDescription = description },
            ) {
                bitmap?.let {
                    Image(
                        it, contentDescription = null, modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.Low,
                    )
                }
                Column(Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.SpaceBetween) {
                    listOf("22 kHz", "11 kHz", "0").forEach {
                        Text(
                            it,
                            Modifier.background(Color.Black.copy(alpha = 0.6f), CircleShape).padding(horizontal = 8.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall, color = Color.White,
                        )
                    }
                }
            }
            Column(Modifier.padding(horizontal = 8.dp).padding(bottom = 4.dp)) {
                listOf(
                    stringResource(R.string.settings_spec_step, String.format(Locale.US, "%.1f", SAMPLE_RATE / fftSize)),
                    stringResource(R.string.settings_spec_span, String.format(Locale.US, "%.0f", fftSize * 1000 / SAMPLE_RATE)),
                ).forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant) }
            }
        }
    }
}
