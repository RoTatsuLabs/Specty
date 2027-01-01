package com.rotatsulabs.specty.ui.screens

import com.rotatsulabs.specty.ui.design.components.barCorners
import com.rotatsulabs.specty.ui.design.components.HeaderAction
import com.rotatsulabs.specty.ui.design.components.HeaderPair
import com.rotatsulabs.specty.ui.components.isExplicit
import com.rotatsulabs.specty.ui.components.withoutExplicitMark
import com.rotatsulabs.specty.ui.design.SpectyShapes
import com.rotatsulabs.specty.ui.design.components.ButtonKind
import com.rotatsulabs.specty.ui.design.components.ExpressiveButton
import com.rotatsulabs.specty.ui.design.components.ExpressiveTopBar
import com.rotatsulabs.specty.ui.spectrogram.rememberPlayback
import com.rotatsulabs.specty.ui.design.components.ShapeLoader
import com.rotatsulabs.specty.ui.design.components.SpectyCard
import com.rotatsulabs.specty.ui.design.components.WavyProgressBar
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import com.rotatsulabs.specty.ui.design.rememberIsWide
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Explicit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.toShape
import com.rotatsulabs.specty.ui.toShape
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rotatsulabs.specty.R
import com.rotatsulabs.specty.audio.AnalysisResult
import com.rotatsulabs.specty.kit.Fluid
import com.rotatsulabs.specty.kit.InfoChip as KitInfoChip
import com.rotatsulabs.specty.kit.SegmentedTabs
import com.rotatsulabs.specty.ui.KitFromMaterial
import com.rotatsulabs.specty.audio.AudioInfo
import com.rotatsulabs.specty.audio.AuthenticityReport
import com.rotatsulabs.specty.audio.Codecs
import com.rotatsulabs.specty.ui.AnalysisState
import com.rotatsulabs.specty.ui.components.CoverImage
import com.rotatsulabs.specty.ui.components.Fmt
import com.rotatsulabs.specty.ui.components.failureText
import com.rotatsulabs.specty.ui.components.stageText
import com.rotatsulabs.specty.ui.components.Reveal
import com.rotatsulabs.specty.ui.design.CoverFlight
import com.rotatsulabs.specty.ui.design.coverTarget
import kotlin.math.roundToInt
import androidx.compose.runtime.remember
import com.rotatsulabs.specty.data.Track
import android.net.Uri
import com.rotatsulabs.specty.ui.spectrogram.SpectrogramCard
import com.rotatsulabs.specty.ui.design.Spacing

@Composable
fun AnalysisScreen(state: AnalysisState, onBack: () -> Unit, modifier: Modifier = Modifier, onFullscreen: (Int) -> Unit = {}, onExport: () -> Unit = {}, onCompare: () -> Unit = {}, flight: CoverFlight? = null, links: TagLinks = TagLinks.None, tracks: List<Track> = emptyList(), onCompareWith: (Uri) -> Unit = {}) {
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
                actions = {
                    if (state is AnalysisState.Done) {
                        HeaderPair(
                            first = { HeaderAction(Icons.AutoMirrored.Rounded.CompareArrows, stringResource(R.string.compare_title), onCompare, corners = barCorners(0, 2)) },
                            second = { HeaderAction(Icons.Rounded.IosShare, stringResource(R.string.analysis_export), onExport, corners = barCorners(1, 2)) },
                        )
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            KitFromMaterial {
                when (state) {
                    is AnalysisState.Running -> RunningContent(state)
                    is AnalysisState.Failed -> FailedContent(failureText(state.failure, state.detail), onBack)
                    is AnalysisState.Done -> ResultContent(state.result, onFullscreen, flight, links, tracks, onCompareWith)
                    is AnalysisState.Limited -> LimitedContent(state.info, state.report)
                    AnalysisState.Idle -> Unit
                }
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
        VerdictPanel(report)
        FileCard(info, decoded = null, full = true)
        Spacer(Modifier.height(16.dp))
    }
    }
}

private enum class ResultSection(val labelRes: Int, val icon: ImageVector) {
    Overview(R.string.analysis_tab_overview, Icons.Rounded.Dashboard),
    Levels(R.string.analysis_tab_levels, Icons.Rounded.Equalizer),
    Channels(R.string.analysis_tab_channels, Icons.Rounded.Speaker),
    Spectrogram(R.string.analysis_tab_spectrogram, Icons.Rounded.GraphicEq),
}

@Composable
private fun ResultContent(result: AnalysisResult, onFullscreen: (Int) -> Unit, flight: CoverFlight?, links: TagLinks, tracks: List<Track>, onCompareWith: (Uri) -> Unit) {
    val wide = rememberIsWide()
    var section by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(ResultSection.Overview) }
    // A place picked in the Levels tab, waiting for the spectrogram's player to take it.
    var jumpTo by remember(result.uri) { mutableStateOf<Double?>(null) }
    // Who the file is and the verdict come first; the detail sits behind a switcher so nothing is a long scroll.
    val summary: @Composable () -> Unit = {
        Hero(result, flight, links)
        Reveal(1) { VerdictPanel(result.authenticity) }
        Reveal(2) { StatRow(result) }
    }
    // A single channel has nothing to compare, so it gets no tab of its own.
    val channels = result.levels.channels.size
    val sections = ResultSection.entries.filter { it != ResultSection.Channels || channels > 1 }
    val active = if (section in sections) section else ResultSection.Overview
    val detail: @Composable () -> Unit = {
        SegmentedTabs(
            labels = sections.map { stringResource(it.labelRes) },
            selectedIndex = sections.indexOf(active),
            onSelect = { section = sections[it] },
            icons = sections.map { it.icon },
        )
        androidx.compose.animation.AnimatedContent(
            targetState = active,
            transitionSpec = { Fluid.pages(targetState.ordinal > initialState.ordinal) },
            label = "resultSection",
        ) { shown ->
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.Lg)) {
                when (shown) {
                    ResultSection.Overview -> {
                        ConfidenceCard(result.authenticity, result.info)
                        MasteringCard(result.levels, result.info.durationSec)
                        MusicCard(result.levels)
                        CoverCard(result.uri)
                        OtherCopiesCard(result, tracks, onCompareWith)
                        FileCard(result.info, result.decoded, samples = result.levels.framesPerChannel)
                    }
                    ResultSection.Levels -> {
                        LevelsSummary(result)
                        LoudnessCard(result.levels)
                        StreamingCard(result.levels)
                        SilenceCard(result.levels)
                        SpotsCard(result.levels) { at ->
                            jumpTo = at
                            section = ResultSection.Spectrogram
                        }
                        TimelineCard(result.levels)
                        BitrateCard(result.uri, result.info)
                        ReplayGainCard(result.info.tags, result.levels.lufs)
                        // Without a Channels tab, a DC offset still has to show somewhere.
                        if (channels < 2) StereoCard(result.levels)
                    }
                    ResultSection.Channels -> {
                        // The spectrogram's views are the mix followed by one per speaker.
                        val names = result.spectrogram.displayLabels.drop(1).takeIf { it.size == channels }
                        ChannelsCard(result.levels, names)
                        StereoCard(result.levels)
                    }
                    ResultSection.Spectrogram -> {
                        val playback = rememberPlayback(result.uri)
                        androidx.compose.runtime.LaunchedEffect(jumpTo) {
                            val at = jumpTo ?: return@LaunchedEffect
                            val length = result.spectrogram.durationSec
                            if (length > 0) playback.seekTo((at / length).toFloat(), (length * 1000).toLong())
                            jumpTo = null
                        }
                        SpectrogramCard(
                            result.spectrogram,
                            title = result.info.title.withoutExplicitMark(),
                            onFullscreen = onFullscreen,
                            cutoffHz = result.authenticity.cutoffHz,
                            playback = playback,
                            coverUri = result.uri,
                        )
                        SpectrumCard(result.spectrogram, result.authenticity.cutoffHz)
                    }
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
        CoverImage(
            uri = result.uri,
            shape = heroSpec.toShape(),
            modifier = Modifier
                .fillMaxSize()
                .coverTarget(flight, result.uri, heroSpec, 768),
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
                KitInfoChip(Codecs.displayName(info.codec), container = if (lossless) scheme.tertiaryContainer else scheme.secondaryContainer, content = if (lossless) scheme.onTertiaryContainer else scheme.onSecondaryContainer)
                KitInfoChip(Fmt.kHz(info.sampleRate.toDouble()))
                info.bitDepth?.let { KitInfoChip("$it-bit") }
                KitInfoChip(Fmt.size(info.sizeBytes))
            }
        }
    }
}

@Composable
private fun ExplicitMark() {
    Icon(Icons.Rounded.Explicit, contentDescription = stringResource(R.string.explicit_label), modifier = Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
}
