package com.rotatsulabs.specty.ui.screens

import com.rotatsulabs.specty.ui.components.isExplicit
import com.rotatsulabs.specty.ui.components.withoutExplicitMark
import com.rotatsulabs.specty.ui.design.Corners
import com.rotatsulabs.specty.ui.design.SpectyShapes
import com.rotatsulabs.specty.ui.design.components.ButtonKind
import com.rotatsulabs.specty.ui.design.components.ExpressiveButton
import com.rotatsulabs.specty.ui.design.components.ExpressiveIconButton
import com.rotatsulabs.specty.ui.design.components.ExpressiveTopBar
import com.rotatsulabs.specty.ui.design.components.IconBadge
import com.rotatsulabs.specty.ui.design.components.MetricTile
import com.rotatsulabs.specty.ui.design.components.MorphSurface
import com.rotatsulabs.specty.ui.design.components.Pill
import com.rotatsulabs.specty.ui.spectrogram.rememberPlayback
import com.rotatsulabs.specty.ui.design.components.ShapeLoader
import com.rotatsulabs.specty.ui.design.components.SpectyCard
import com.rotatsulabs.specty.ui.design.components.WavyProgressBar
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import com.rotatsulabs.specty.ui.design.rememberIsWide
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Explicit
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.toShape
import com.rotatsulabs.specty.ui.toShape
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.rotatsulabs.specty.R
import com.rotatsulabs.specty.audio.AnalysisResult
import com.rotatsulabs.specty.audio.AudioInfo
import com.rotatsulabs.specty.audio.AuthenticityReport
import com.rotatsulabs.specty.audio.DecodedFormat
import com.rotatsulabs.specty.audio.Codecs
import com.rotatsulabs.specty.audio.Verdict
import com.rotatsulabs.specty.ui.AnalysisState
import com.rotatsulabs.specty.ui.components.CoverImage
import com.rotatsulabs.specty.ui.components.Fmt
import com.rotatsulabs.specty.ui.components.decodedSummary
import com.rotatsulabs.specty.ui.components.effectiveDepthLabel
import com.rotatsulabs.specty.ui.components.failureText
import com.rotatsulabs.specty.ui.components.noteText
import com.rotatsulabs.specty.ui.components.stageText
import com.rotatsulabs.specty.ui.components.spectralEdge
import com.rotatsulabs.specty.ui.components.Reveal
import com.rotatsulabs.specty.ui.components.pressScale
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.sp
import com.rotatsulabs.specty.ui.design.CoverFlight
import com.rotatsulabs.specty.ui.design.coverTarget
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.draw.scale
import kotlin.math.roundToInt
import com.rotatsulabs.specty.ui.components.Stat
import com.rotatsulabs.specty.ui.components.StatGrid
import com.rotatsulabs.specty.ui.spectrogram.SpectrogramCard
import com.rotatsulabs.specty.ui.theme.Motion
import com.rotatsulabs.specty.ui.design.Spacing
import com.rotatsulabs.specty.ui.design.FadeThrough
import androidx.compose.animation.togetherWith
import kotlinx.coroutines.delay

@Composable
fun AnalysisScreen(state: AnalysisState, onBack: () -> Unit, onReanalyse: () -> Unit, modifier: Modifier = Modifier, onFullscreen: (Int) -> Unit = {}, onExport: () -> Unit = {}, flight: CoverFlight? = null, links: TagLinks = TagLinks.None) {
    val title = when (state) {
        is AnalysisState.Running -> state.title
        is AnalysisState.Failed -> state.title
        else -> ""
    }
    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            ExpressiveTopBar(
                title = title,
                onBack = onBack,
                modifier = Modifier,
                actions = {
                    if (state is AnalysisState.Done) {
                        ExpressiveIconButton(Icons.Rounded.IosShare, stringResource(R.string.analysis_export), onExport, tonal = false)
                        var spins by remember { mutableStateOf(0) }
                        val spin by animateFloatAsState(spins * 360f, spring(dampingRatio = 0.6f, stiffness = 120f), label = "spin")
                        ExpressiveIconButton(
                            Icons.Rounded.Refresh, stringResource(R.string.analysis_again), { spins++; onReanalyse() },
                            tonal = false, iconModifier = Modifier.graphicsLayer { rotationZ = spin },
                        )
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                is AnalysisState.Running -> RunningContent(state)
                is AnalysisState.Failed -> FailedContent(failureText(state.failure, state.detail), onBack)
                is AnalysisState.Done -> ResultContent(state.result, onFullscreen, flight, links)
                is AnalysisState.Limited -> LimitedContent(state.info, state.report)
                AnalysisState.Idle -> Unit
            }
        }
    }
}

@Composable
private fun RunningContent(state: AnalysisState.Running) {
    Column(
        Modifier.fillMaxSize().padding(Spacing.Xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        ShapeLoader(size = 72.dp)
        Spacer(Modifier.height(Spacing.Xl))
        Text(
            state.title.withoutExplicitMark(),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(Spacing.Xs))
        Text(stageText(state.stage), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(Spacing.Xl))
        WavyProgressBar(state.progress, Modifier.widthIn(max = 360.dp))
        Spacer(Modifier.height(Spacing.Sm))
        Text(
            "${(state.progress * 100).roundToInt()}%",
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun FailedContent(message: String, onBack: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        SpectyCard(corners = SpectyShapes.Hero, color = scheme.errorContainer) {
            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = scheme.onErrorContainer)
            Spacer(Modifier.height(8.dp))
            Text(stringResource(R.string.analysis_failed_title), style = MaterialTheme.typography.titleMedium, color = scheme.onErrorContainer)
            Spacer(Modifier.height(4.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium, color = scheme.onErrorContainer)
            Spacer(Modifier.height(12.dp))
            ExpressiveButton(stringResource(R.string.action_back), onBack, kind = ButtonKind.Tonal)
        }
    }
}

/** A lossy file this device cannot decode: file facts and the container-based verdict, with the reason nothing else is shown. */
@Composable
private fun LimitedContent(info: AudioInfo, report: AuthenticityReport) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(
        Modifier.widthIn(max = 720.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(info.title.withoutExplicitMark(), style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            if (isExplicit(info.tags)) ExplicitMark()
        }
        VerdictCard(report)
        FileCard(info, decoded = null, showDecoded = false)
        Spacer(Modifier.height(16.dp))
    }
    }
}

private enum class ResultSection(val labelRes: Int) {
    Overview(R.string.analysis_tab_overview),
    Levels(R.string.analysis_tab_levels),
    Spectrogram(R.string.analysis_tab_spectrogram),
}

@Composable
private fun ResultContent(result: AnalysisResult, onFullscreen: (Int) -> Unit, flight: CoverFlight?, links: TagLinks) {
    val wide = rememberIsWide()
    var section by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(ResultSection.Overview) }
    // Who the file is and the verdict come first; the detail sits behind a switcher so nothing is a long scroll.
    val summary: @Composable () -> Unit = {
        Hero(result, flight, links)
        Reveal(1) { VerdictCard(result.authenticity) }
        Reveal(2) { MetricTiles(result) }
    }
    val detail: @Composable () -> Unit = {
        com.rotatsulabs.specty.ui.design.components.OptionSegmentedControl(
            ResultSection.entries, section, { section = it }, { stringResource(it.labelRes) }, Modifier.fillMaxWidth(),
        )
        androidx.compose.animation.AnimatedContent(
            targetState = section,
            transitionSpec = { FadeThrough.enter() togetherWith FadeThrough.exit() },
            label = "resultSection",
        ) { shown ->
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.Lg)) {
                when (shown) {
                    ResultSection.Overview -> {
                        ConfidenceCard(result.authenticity, result.info)
                        FileCard(result.info, result.decoded)
                    }
                    ResultSection.Levels -> {
                        LevelsCard(result)
                        TimelineCard(result.levels)
                        ChannelsCard(result)
                        StereoCard(result.levels)
                    }
                    ResultSection.Spectrogram -> SpectrogramCard(
                        result.spectrogram,
                        title = result.info.title.withoutExplicitMark(),
                        onFullscreen = onFullscreen,
                        cutoffHz = result.authenticity.cutoffHz,
                        playback = rememberPlayback(result.uri),
                        coverUri = result.uri,
                    )
                }
            }
        }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        if (wide) {
            Row(
                Modifier.widthIn(max = 1200.dp).fillMaxSize().padding(horizontal = Spacing.Gutter),
                horizontalArrangement = Arrangement.spacedBy(Spacing.Lg),
            ) {
                Column(
                    Modifier.weight(0.8f).fillMaxSize().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
                ) { summary(); Spacer(Modifier.height(Spacing.Lg)) }
                Column(
                    Modifier.weight(1.2f).fillMaxSize().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
                ) { detail(); Spacer(Modifier.height(Spacing.Lg)) }
            }
        } else {
            Column(
                Modifier.widthIn(max = 720.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Spacing.Gutter),
                verticalArrangement = Arrangement.spacedBy(Spacing.Lg),
            ) {
                summary()
                detail()
                Spacer(Modifier.height(Spacing.Lg))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Hero(result: AnalysisResult, flight: CoverFlight?, links: TagLinks) {
    val info = result.info
    val verdict = result.authenticity.verdict
    val scheme = MaterialTheme.colorScheme
    // When the cover flies in from the library it must already sit at rest, so only the rest of the hero reveals.
    val shared = flight != null && flight.shares(result.uri)
    val heroSpec = com.rotatsulabs.specty.ui.heroCoverSpec(com.rotatsulabs.specty.ui.LocalRowStyle.current)
    val cover: @Composable () -> Unit = {
        val coverSource = remember { MutableInteractionSource() }
        CoverImage(
            uri = result.uri,
            shape = heroSpec.toShape(),
            modifier = Modifier
                .fillMaxSize()
                .coverTarget(flight, result.uri, heroSpec, 768)
                .pressScale(coverSource, 0.94f)
                .clickable(interactionSource = coverSource, indication = null) { },
            sizePx = 768,
        ) {
            Surface(Modifier.fillMaxSize(), color = scheme.tertiaryContainer, contentColor = scheme.onTertiaryContainer) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(72.dp))
                }
            }
        }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.Md)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.Lg), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(116.dp)) { if (shared) cover() else Reveal(0) { cover() } }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.Xs)) {
                Reveal(1) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.Sm)) {
                        Text(
                            info.title.withoutExplicitMark(),
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (isExplicit(info.tags)) ExplicitMark()
                    }
                }
                TagLine(info, links)
            }
        }
        Reveal(2) {
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val lossless = info.isLossless
                InfoChip(Codecs.displayName(info.codec), if (lossless) scheme.tertiaryContainer else scheme.secondaryContainer, if (lossless) scheme.onTertiaryContainer else scheme.onSecondaryContainer)
                InfoChip(Fmt.kHz(info.sampleRate.toDouble()))
                info.bitDepth?.let { InfoChip("$it-bit") }
                InfoChip(Fmt.size(info.sizeBytes))
                when {
                    info.isDolbyAtmos -> QualityBadge(stringResource(R.string.badge_atmos), Icons.Rounded.SurroundSound, scheme.primary, scheme.tertiary)
                }
            }
        }
    }
}

/** Quality tag (Dolby Atmos, Lossless, Hi-Res Lossless): a gradient capsule that pops in, with a pulsing icon and a light sweep. */
@Composable
private fun QualityBadge(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, from: Color, to: Color) {
    val scheme = MaterialTheme.colorScheme
    val transition = rememberInfiniteTransition(label = "quality")
    val sweep by transition.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(3200, easing = LinearEasing), RepeatMode.Restart),
        label = "sweep",
    )
    val pulse by transition.animateFloat(
        1f, 1.22f,
        infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse",
    )
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val pop by animateFloatAsState(if (shown) 1f else 0f, spring(dampingRatio = 0.45f, stiffness = 300f), label = "atmosPop")
    Row(
        Modifier
            .graphicsLayer {
                scaleX = pop
                scaleY = pop
            }
            .clip(CircleShape)
            .background(Brush.horizontalGradient(listOf(from, to)))
            .drawWithContent {
                drawContent()
                val x = size.width * (sweep * 1.8f - 0.4f)
                drawRect(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = 0.38f), Color.Transparent),
                        startX = x - size.width * 0.25f,
                        endX = x + size.width * 0.25f,
                    ),
                )
            }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            modifier = Modifier.size(16.dp).graphicsLayer {
                scaleX = pulse
                scaleY = pulse
            },
            tint = scheme.onPrimary,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            color = scheme.onPrimary,
        )
    }
}

@Composable
private fun InfoChip(
    text: String,
    container: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    content: Color = MaterialTheme.colorScheme.onSurface,
) = Pill(text, container = container, content = content)

@Composable
private fun VerdictCard(report: AuthenticityReport) {
    val scheme = MaterialTheme.colorScheme
    val (container, content, icon, headline) = when (report.verdict) {
        Verdict.GENUINE -> Quad(scheme.tertiaryContainer, scheme.onTertiaryContainer, Icons.Rounded.Verified, stringResource(R.string.verdict_head_genuine))
        Verdict.HI_RES -> Quad(scheme.primaryContainer, scheme.onPrimaryContainer, Icons.Rounded.HighQuality, stringResource(R.string.verdict_head_hires))
        Verdict.LOSSY_SOURCE -> Quad(scheme.errorContainer, scheme.onErrorContainer, Icons.Rounded.Warning, stringResource(R.string.verdict_head_lossy_source))
        Verdict.POSSIBLE_LOSSY_SOURCE -> Quad(scheme.secondaryContainer, scheme.onSecondaryContainer, Icons.Rounded.WarningAmber, stringResource(R.string.verdict_head_possible))
        Verdict.UPSAMPLED -> Quad(scheme.errorContainer, scheme.onErrorContainer, Icons.Rounded.Warning, stringResource(R.string.verdict_head_upsampled))
        // Observations about the spectrum, not findings about the source: neutral colours and no warning icon.
        Verdict.BAND_LIMITED -> Quad(scheme.surfaceContainerHigh, scheme.onSurface, Icons.Rounded.Info, stringResource(R.string.verdict_head_band))
        Verdict.ROLLOFF -> Quad(scheme.surfaceContainerHigh, scheme.onSurface, Icons.Rounded.Info, stringResource(R.string.verdict_head_rolloff))
        Verdict.LOSSY_CODEC -> Quad(scheme.surfaceContainerHigh, scheme.onSurface, Icons.Rounded.Info, stringResource(R.string.verdict_head_codec))
        Verdict.DOLBY_ATMOS -> Quad(scheme.inverseSurface, scheme.inverseOnSurface, Icons.Rounded.SurroundSound, stringResource(R.string.verdict_atmos))
        Verdict.INCONCLUSIVE -> Quad(scheme.surfaceContainerHigh, scheme.onSurface, Icons.Rounded.Info, stringResource(R.string.verdict_head_inconclusive))
        Verdict.DAMAGED -> Quad(scheme.errorContainer, scheme.onErrorContainer, Icons.Rounded.Warning, stringResource(R.string.verdict_head_damaged))
    }
    var popped by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(350)
        popped = true
    }
    val pop by animateFloatAsState(if (popped) 1f else 0f, spring(dampingRatio = 0.4f, stiffness = 260f), label = "verdictPop")
    SpectyCard(modifier = Modifier.fillMaxWidth(), corners = SpectyShapes.Hero, color = container) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides content) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Top) {
                IconBadge(icon, Modifier.scale(pop), container = content.copy(alpha = 0.14f), content = content, shape = verdictShape(report.verdict), size = 56.dp)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(headline, style = MaterialTheme.typography.titleMedium)
                    Text(noteText(report.notes), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun ExplicitMark() {
    Icon(Icons.Rounded.Explicit, contentDescription = stringResource(R.string.explicit_label), modifier = Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

private data class Quad(val container: Color, val content: Color, val icon: ImageVector, val headline: String)

/** Three headline numbers as a joined row of tiles, with large radii outside and small ones between. */
@Composable
private fun MetricTiles(result: AnalysisResult) {
    val levels = result.levels
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        val tiles = listOf(
            Triple(stringResource(R.string.stat_dynamic_range), Fmt.db(levels.dynamicRangeDb), SpectyShapes.TileStart),
            Triple(stringResource(R.string.stat_loudness), Fmt.lufs(levels.lufs), SpectyShapes.TileMiddle),
            Triple(stringResource(R.string.stat_true_peak), Fmt.dbtp(levels.truePeakDbtp), SpectyShapes.TileEnd),
        )
        val colours = listOf(
            scheme.primaryContainer to scheme.onPrimaryContainer,
            scheme.secondaryContainer to scheme.onSecondaryContainer,
            scheme.tertiaryContainer to scheme.onTertiaryContainer,
        )
        tiles.forEachIndexed { i, (label, text, corners) ->
            MetricTile(
                label, text.substringBeforeLast(' '), Modifier.weight(1f),
                unit = text.substringAfterLast(' ', "").ifEmpty { null }, corners = corners,
                container = colours[i].first, content = colours[i].second, countUp = true, onClick = {},
            )
        }
    }
}


@Composable
internal fun SectionCard(title: String, content: @Composable () -> Unit) {
    SpectyCard(Modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(16.dp))
        content()
    }
}

@Composable
private fun FileCard(info: AudioInfo, decoded: DecodedFormat?, showDecoded: Boolean = true) {
    SectionCard(stringResource(R.string.card_file)) {
        StatGrid(
            listOfNotNull(
                Stat(Icons.Rounded.Memory, stringResource(R.string.stat_codec), Codecs.displayName(info.codec)),
                Stat(Icons.Rounded.GraphicEq, stringResource(R.string.stat_sample_rate), Fmt.kHz(info.sampleRate.toDouble())),
                Stat(
                    Icons.Rounded.MusicNote, stringResource(R.string.stat_source_bit_depth),
                    info.bitDepth?.let { bits -> "$bits-bit" + (info.sampleFormat?.let { " ($it)" } ?: "") } ?: stringResource(R.string.stat_na),
                ),
                if (showDecoded) {
                    Stat(Icons.Rounded.DataObject, stringResource(R.string.stat_decoded), decodedSummary(decoded ?: DecodedFormat(info.sampleRate, info.channels)))
                } else {
                    null
                },
                Stat(Icons.Rounded.Speed, stringResource(R.string.stat_bitrate), Fmt.bitrate(info.bitrateBps)),
                Stat(Icons.Rounded.Speaker, stringResource(R.string.stat_channels), info.channelLabel),
                Stat(Icons.Rounded.Timer, stringResource(R.string.stat_duration), Fmt.duration(info.durationSec)),
                Stat(Icons.Rounded.Waves, stringResource(R.string.stat_nyquist), Fmt.kHz(info.nyquistHz)),
                Stat(Icons.Rounded.Storage, stringResource(R.string.stat_size), Fmt.size(info.sizeBytes)),
            ),
        )
    }
}

@Composable
private fun LevelsCard(result: AnalysisResult) {
    val info = result.info
    val levels = result.levels
    val stats = buildList {
        add(Stat(Icons.AutoMirrored.Rounded.ShowChart, stringResource(R.string.stat_dynamic_range), Fmt.db(levels.dynamicRangeDb)))
        levels.drTt?.let { add(Stat(Icons.AutoMirrored.Rounded.ShowChart, stringResource(R.string.stat_dr_meter), "DR${it.roundToInt()}")) }
        add(Stat(Icons.Rounded.Equalizer, stringResource(R.string.stat_peak), Fmt.db(levels.peakDb)))
        add(Stat(Icons.Rounded.BarChart, stringResource(R.string.stat_rms), Fmt.db(levels.rmsDb)))
        add(Stat(Icons.AutoMirrored.Rounded.VolumeUp, stringResource(R.string.stat_lufs), Fmt.lufs(levels.lufs)))
        add(Stat(Icons.Rounded.WarningAmber, stringResource(R.string.stat_true_peak), Fmt.dbtp(levels.truePeakDbtp)))
        add(
            Stat(
                Icons.Rounded.ErrorOutline,
                stringResource(R.string.stat_clipping),
                if (levels.clippedSamples == 0L) stringResource(R.string.stat_no_clipping) else stringResource(R.string.stat_clip_samples, Fmt.count(levels.clippedSamples)),
            ),
        )
        val (edgeLabel, edgeValue) = spectralEdge(result.authenticity)
        add(Stat(Icons.Rounded.FilterAlt, edgeLabel, edgeValue))
        add(Stat(Icons.Rounded.Tag, stringResource(R.string.stat_samples), Fmt.count(levels.framesPerChannel)))
        val effective = levels.effectiveBitDepth
        if (info.isLossless && effective != null) {
            add(Stat(Icons.Rounded.MusicNote, stringResource(R.string.stat_effective_depth), effectiveDepthLabel(info.bitDepth, effective, levels.bitDepthBasis)))
        }
    }
    SectionCard(stringResource(R.string.card_levels)) { StatGrid(stats) }
}

@Composable
private fun ChannelsCard(result: AnalysisResult) {
    SectionCard(stringResource(R.string.card_channels)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            result.levels.channels.forEachIndexed { index, channel ->
                MorphSurface(Modifier.fillMaxWidth(), Corners(20.dp), MaterialTheme.colorScheme.surfaceContainerHigh, morphOnPress = false) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Pill(stringResource(R.string.channel_short, index + 1))
                        Spacer(Modifier.width(14.dp))
                        Text(
                            buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                    append(Fmt.perChannel(channel.peakDb, channel.rmsDb, channel.dynamicRangeDb))
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }
}

/** Each verdict gets its own Material shape, so the badge reads before the icon does. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun verdictShape(verdict: Verdict): androidx.compose.ui.graphics.Shape =
    when (verdict) {
        Verdict.GENUINE -> androidx.compose.material3.MaterialShapes.Cookie12Sided
        Verdict.HI_RES -> androidx.compose.material3.MaterialShapes.Sunny
        Verdict.LOSSY_SOURCE, Verdict.UPSAMPLED -> androidx.compose.material3.MaterialShapes.Diamond
        Verdict.POSSIBLE_LOSSY_SOURCE -> androidx.compose.material3.MaterialShapes.Clover4Leaf
        else -> androidx.compose.material3.MaterialShapes.Cookie9Sided
    }.toShape()

