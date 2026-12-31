package com.rotatsulabs.specty.ui.screens

import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import com.rotatsulabs.specty.BuildConfig
import com.rotatsulabs.specty.ui.design.TermIcons
import com.rotatsulabs.specty.ui.KitFromMaterial
import androidx.compose.foundation.layout.Box
import com.rotatsulabs.specty.ui.design.underlay
import com.rotatsulabs.specty.ui.design.OverlayScreen
import com.rotatsulabs.specty.ui.design.OverlayDepth
import com.rotatsulabs.specty.ui.design.BackGesture
import kotlin.math.roundToInt
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.StrokeCap
import com.rotatsulabs.specty.ui.spectrogram.PaletteTiles
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Slider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import com.rotatsulabs.specty.data.Track
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.ScreenLockPortrait
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.ViewAgenda
import com.rotatsulabs.specty.ui.CoverShape
import com.rotatsulabs.specty.ui.toShape
import com.rotatsulabs.specty.ui.RowDensity
import com.rotatsulabs.specty.ui.RowStyle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.WaterDrop
import com.rotatsulabs.specty.kit.fluidSupported
import androidx.compose.ui.semantics.contentDescription
import com.rotatsulabs.specty.ui.spectrogram.SpectrogramPalette
import com.rotatsulabs.specty.ui.design.components.verdictStyle
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.animation.AnimatedContent
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.ui.graphics.vector.ImageVector
import com.rotatsulabs.specty.ui.design.Springy
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rotatsulabs.specty.R
import com.rotatsulabs.specty.audio.WindowFn
import com.rotatsulabs.specty.ui.components.noteRes
import com.rotatsulabs.specty.ui.AppLanguage
import kotlinx.coroutines.launch
import com.rotatsulabs.specty.ui.components.Reveal
import com.rotatsulabs.specty.ui.design.LocalThemeReveal
import com.rotatsulabs.specty.ui.design.components.ButtonKind
import com.rotatsulabs.specty.ui.design.components.ExpressiveButton
import com.rotatsulabs.specty.ui.design.components.ExpressiveTopBar
import com.rotatsulabs.specty.ui.components.OptionDropdown
import com.rotatsulabs.specty.ui.design.components.OptionSegmentedControl
import com.rotatsulabs.specty.ui.design.components.SettingBlock
import com.rotatsulabs.specty.ui.design.components.SettingGroup
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Close
import com.rotatsulabs.specty.ui.design.components.ListRow
import com.rotatsulabs.specty.ui.design.components.SettingToggleRow
import com.rotatsulabs.specty.ui.design.components.SwatchRow
import com.rotatsulabs.specty.ui.design.components.groupCorners
import com.rotatsulabs.specty.ui.design.tonal.SeedPalette
import com.rotatsulabs.specty.ui.theme.Appearance
import com.rotatsulabs.specty.ui.theme.DYNAMIC_COLOR_SUPPORTED
import com.rotatsulabs.specty.ui.theme.ThemeMode
import com.rotatsulabs.specty.ui.theme.isDarkFor

private val fftChoices = listOf(1024, 2048, 4096)
private const val SKIP_MAX_SECONDS = 180
private const val SKIP_STEP_SECONDS = 15

/** The settings tab. */
@Composable
fun SettingsScreen(
    appearance: Appearance,
    onThemeMode: (ThemeMode) -> Unit,
    onDynamicColor: (Boolean) -> Unit,
    onSeed: (SeedPalette) -> Unit,
    onPureBlack: (Boolean) -> Unit,
    onReduceMotion: (Boolean) -> Unit,
    onFluid: (Boolean) -> Unit,
    rowStyle: RowStyle,
    onDensity: (RowDensity) -> Unit,
    onCoverShape: (CoverShape) -> Unit,
    navLabels: com.rotatsulabs.specty.ui.design.components.NavLabels,
    onNavLabels: (com.rotatsulabs.specty.ui.design.components.NavLabels) -> Unit,
    onShowResult: (Boolean) -> Unit,
    onShowFormat: (Boolean) -> Unit,
    onShowFolder: (Boolean) -> Unit,
    haptics: Boolean,
    onHaptics: (Boolean) -> Unit,
    keepAwake: Boolean,
    onKeepAwake: (Boolean) -> Unit,
    autoScan: Boolean,
    onAutoScan: (Boolean) -> Unit,
    minSeconds: Int,
    onMinSeconds: (Int) -> Unit,
    chargingOnly: Boolean,
    onChargingOnly: (Boolean) -> Unit,
    fftSize: Int,
    onFftSize: (Int) -> Unit,
    windowFn: WindowFn,
    onWindowFn: (WindowFn) -> Unit,
    savedCount: Int,
    previewTracks: List<Track>,
    /** The saved verdict of every library track, null for one not checked yet. */
    libraryResults: List<Pair<Track, com.rotatsulabs.specty.audio.Verdict?>>,
    onClearCache: () -> Unit,
    developer: Boolean,
    logging: Boolean,
    onLogging: (Boolean) -> Unit,
    onOpenLog: () -> Unit,
    onDeveloperOff: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenFolders: () -> Unit,
    /** Which category is open, or null for the list. Held by the caller so a screen opened over settings returns to it. */
    section: String?,
    onSection: (String?) -> Unit,
    sectionBack: BackGesture,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val dark = isDarkFor(appearance)
    // A change of look spreads out from where it was touched. Picking what is already chosen changes nothing.
    val reveal = LocalThemeReveal.current
    fun themed(origin: Offset? = null, change: () -> Unit) {
        if (reveal == null) change() else if (origin != null) reveal.start(origin, change) else reveal.start(change = change)
    }
    val context = LocalContext.current
    var language by remember { mutableStateOf(AppLanguage.current(context)) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val open = section?.let { name -> Section.entries.firstOrNull { it.name == name } }
    var query by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }

    // Held above the section pages, so the file picker's answer still has a receiver when it comes back.
    val exportCsv = rememberCsvExport(libraryResults)

    var lastOpen by remember { mutableStateOf(open) }
    if (open != null) lastOpen = open
    val sectionDepth = remember { OverlayDepth() }
    val page: @Composable (Section?) -> Unit = { current ->
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                when (current) {
                    null -> {
                        val dynamic = appearance.dynamicColor && DYNAMIC_COLOR_SUPPORTED
                        val rows = Section.entries.filter { it != Section.Developer || developer }
                        SettingsSearchField(query, { query = it })
                        val needle = query.trim()
                        if (needle.isNotEmpty()) {
                            val hits = SETTING_HITS.filter {
                                (it.section != Section.Developer || developer) && (it.titleRes != R.string.settings_fluid || fluidSupported)
                            }.map { hit ->
                                Triple(hit, stringResource(hit.titleRes), hit.descRes?.let { stringResource(it) })
                            }.filter { (_, title, desc) -> title.contains(needle, ignoreCase = true) || (desc?.contains(needle, ignoreCase = true) == true) }
                            if (hits.isEmpty()) {
                                Text(
                                    stringResource(R.string.settings_search_none),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                )
                            } else {
                                SettingGroup(null) {
                                    hits.forEachIndexed { index, (hit, title, desc) ->
                                        ListRow(
                                            title, supporting = listOfNotNull(stringResource(hit.section.titleRes), desc).joinToString(" · "), icon = hit.icon,
                                            corners = groupCorners(index, hits.size),
                                            onClick = { if (hit.section == Section.About) onOpenAbout() else onSection(hit.section.name) },
                                            trailing = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                                        )
                                    }
                                }
                            }
                        } else Reveal(0) {
                            SettingGroup(null) {
                                rows.forEachIndexed { index, row ->
                                    val summary = when (row) {
                                        Section.Appearance -> stringResource(appearance.mode.labelRes) + " · " +
                                            (if (dynamic) stringResource(R.string.settings_dynamic_colour) else stringResource(appearance.seed.labelRes)) +
                                            " · " + stringResource(language.labelRes)
                                        Section.Spectrogram -> "$fftSize · ${windowFn.label}"
                                        Section.Library -> stringResource(R.string.settings_library_desc)
                                        Section.Scan -> stringResource(R.string.settings_scanning_desc)
                                        Section.Glossary -> stringResource(R.string.glossary_desc)
                                        Section.Developer -> if (logging) stringResource(R.string.settings_logging) else null
                                        Section.About -> stringResource(R.string.about_tagline)
                                    }
                                    ListRow(
                                        stringResource(row.titleRes), supporting = summary, icon = row.icon,
                                        corners = groupCorners(index, rows.size),
                                        onClick = { if (row == Section.About) onOpenAbout() else onSection(row.name) },
                                        trailing = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                                    )
                                }
                            }
                        }
                    }
                    Section.Appearance -> {
                        Reveal(0) {
                            // Dynamic colour needs Android 12, so older versions skip that row and always show the palette.
                            val dynamic = appearance.dynamicColor && DYNAMIC_COLOR_SUPPORTED
                            val paletteAt = if (DYNAMIC_COLOR_SUPPORTED) 3 else 2
                            val fluidRows = if (fluidSupported) 1 else 0
                            val rows = 6 + fluidRows + (if (DYNAMIC_COLOR_SUPPORTED) 1 else 0) + (if (dynamic) 0 else 1)
                            SettingGroup(null) {
                                ThemePreview(groupCorners(0, rows))
                                SettingBlock(stringResource(R.string.settings_theme), icon = Icons.Rounded.DarkMode, corners = groupCorners(1, rows)) {
                                    ChoiceTiles(
                                        ThemeMode.entries, appearance.mode, { if (it != appearance.mode) themed { onThemeMode(it) } }, { stringResource(it.labelRes) },
                                    ) { mode, tint ->
                                        Icon(
                                            when (mode) { ThemeMode.Light -> Icons.Rounded.LightMode; ThemeMode.Dark -> Icons.Rounded.DarkMode; ThemeMode.System -> Icons.Rounded.PhoneAndroid },
                                            contentDescription = null, tint = tint, modifier = Modifier.size(28.dp),
                                        )
                                    }
                                }
                                if (DYNAMIC_COLOR_SUPPORTED) {
                                    SettingToggleRow(
                                        title = stringResource(R.string.settings_dynamic_colour),
                                        checked = appearance.dynamicColor,
                                        onChecked = { checked -> themed { onDynamicColor(checked) } },
                                        icon = Icons.Rounded.Palette,
                                        corners = groupCorners(2, rows),
                                    )
                                }
                                if (!dynamic) {
                                    SettingBlock(stringResource(R.string.settings_palette), icon = Icons.Rounded.ColorLens, corners = groupCorners(paletteAt, rows)) {
                                        SwatchRow(
                                            appearance.seed, onSeed, dark = dark,
                                            onSelectAt = { seed, at -> if (seed != appearance.seed) themed(at) { onSeed(seed) } },
                                        )
                                    }
                                }
                                SettingToggleRow(
                                    title = stringResource(R.string.settings_pure_black),
                                    supporting = stringResource(R.string.settings_pure_black_desc),
                                    checked = appearance.pureBlack,
                                    enabled = dark,
                                    onChecked = { checked -> themed { onPureBlack(checked) } },
                                    icon = Icons.Rounded.Contrast,
                                    corners = groupCorners(rows - 4 - fluidRows, rows),
                                )
                                SettingToggleRow(
                                    title = stringResource(R.string.settings_reduce_motion),
                                    supporting = stringResource(R.string.settings_reduce_motion_desc),
                                    checked = appearance.reduceMotion,
                                    onChecked = onReduceMotion,
                                    icon = Icons.Rounded.Animation,
                                    corners = groupCorners(rows - 3 - fluidRows, rows),
                                )
                                if (fluidSupported) {
                                    SettingToggleRow(
                                        title = stringResource(R.string.settings_fluid),
                                        supporting = stringResource(R.string.settings_fluid_desc),
                                        checked = appearance.fluid,
                                        onChecked = onFluid,
                                        icon = Icons.Rounded.WaterDrop,
                                        corners = groupCorners(rows - 3, rows),
                                    )
                                }
                                SettingToggleRow(
                                    title = stringResource(R.string.settings_haptics),
                                    supporting = stringResource(R.string.settings_haptics_desc),
                                    checked = haptics,
                                    onChecked = onHaptics,
                                    icon = Icons.Rounded.Vibration,
                                    corners = groupCorners(rows - 2, rows),
                                )
                                SettingBlock(stringResource(R.string.settings_app_language), icon = Icons.Rounded.Language, corners = groupCorners(rows - 1, rows)) {
                                    OptionDropdown(
                                        AppLanguage.Choice.entries, language,
                                        { language = it; scope.launch { AppLanguage.change(context, it) } },
                                        { stringResource(it.labelRes) },
                                    )
                                }
                    }
                }

                        Reveal(1) {
                            SettingGroup(stringResource(R.string.settings_lists)) {
                                ListPreview(rowStyle, previewTracks, groupCorners(0, 6))
                                SettingBlock(stringResource(R.string.settings_density), icon = Icons.Rounded.ViewAgenda, corners = groupCorners(1, 6)) {
                                    OptionSegmentedControl(
                                        RowDensity.entries, rowStyle.density, onDensity,
                                        { stringResource(if (it == RowDensity.Compact) R.string.density_compact else R.string.density_comfortable) },
                                    )
                                }
                                SettingBlock(stringResource(R.string.settings_cover_shape), icon = Icons.Rounded.Image, corners = groupCorners(2, 6)) {
                                    ChoiceTiles(
                                        CoverShape.entries, rowStyle.coverShape, onCoverShape,
                                        { stringResource(when (it) { CoverShape.Rounded -> R.string.shape_rounded; CoverShape.Circle -> R.string.shape_circle; CoverShape.Cookie -> R.string.shape_cookie }) },
                                    ) { shape, tint ->
                                        androidx.compose.foundation.layout.Box(Modifier.size(36.dp).clip(shape.toShape()).background(tint.copy(alpha = 0.55f)))
                                    }
                                }
                                SettingToggleRow(
                                    title = stringResource(R.string.settings_show_result),
                                    checked = rowStyle.showResult, onChecked = onShowResult, icon = Icons.Rounded.Verified, corners = groupCorners(3, 6),
                                )
                                SettingToggleRow(
                                    title = stringResource(R.string.settings_show_format),
                                    checked = rowStyle.showFormat, onChecked = onShowFormat, icon = Icons.Rounded.AudioFile, corners = groupCorners(4, 6),
                                )
                                SettingToggleRow(
                                    title = stringResource(R.string.settings_show_folder),
                                    checked = rowStyle.showFolder, onChecked = onShowFolder, icon = Icons.Rounded.FolderOpen, corners = groupCorners(5, 6),
                                )
                            }
                        }

                    Reveal(2) {
                        SettingGroup(stringResource(R.string.settings_navigation)) {
                            NavPreview(navLabels, groupCorners(0, 2))
                            SettingBlock(stringResource(R.string.settings_tab_titles), icon = Icons.AutoMirrored.Rounded.Label, corners = groupCorners(1, 2)) {
                                ChoiceTiles(
                                    com.rotatsulabs.specty.ui.design.components.NavLabels.entries, navLabels, onNavLabels,
                                    { stringResource(when (it) { com.rotatsulabs.specty.ui.design.components.NavLabels.Always -> R.string.tab_titles_always; com.rotatsulabs.specty.ui.design.components.NavLabels.ActiveOnly -> R.string.tab_titles_active; com.rotatsulabs.specty.ui.design.components.NavLabels.Never -> R.string.tab_titles_never }) },
                                ) { labels, tint -> NavLabelsPicture(labels, tint) }
                            }
                        }
                    }

                    }
                    Section.Library -> {
                        Reveal(0) { PrivacyCard() }
                        Reveal(1) {
                            SettingGroup(null) {
                                ListRow(
                                    stringResource(R.string.library_menu_folders), supporting = stringResource(R.string.settings_library_desc), icon = Icons.Rounded.FolderOpen,
                                    corners = groupCorners(0, if (libraryResults.isEmpty()) 1 else 2), onClick = onOpenFolders,
                                    trailing = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                                )
                                if (libraryResults.isNotEmpty()) {
                                    ListRow(
                                        stringResource(R.string.library_export_csv), icon = Icons.Rounded.TableChart,
                                        corners = groupCorners(1, 2), onClick = exportCsv,
                                    )
                                }
                    }
                }

                Reveal(1) {
                    SettingGroup(stringResource(R.string.settings_storage)) {
                        SettingBlock(
                            stringResource(R.string.settings_saved_results),
                            supporting = if (savedCount == 0) stringResource(R.string.settings_cache_empty) else pluralStringResource(R.plurals.settings_cache_count, savedCount, savedCount),
                            icon = Icons.Rounded.DeleteSweep,
                            corners = groupCorners(0, 1),
                        ) {
                            StorageUsage(savedCount)
                            Spacer(Modifier.height(12.dp))
                            ExpressiveButton(stringResource(R.string.settings_clear_saved), onClearCache, kind = ButtonKind.Tonal, enabled = savedCount > 0)
                        }
                    }
                }

                    }
                    Section.Scan -> {
                        Reveal(0) {
                            SettingGroup(null) {
                                SettingToggleRow(
                                    title = stringResource(R.string.settings_scan_start),
                                    supporting = stringResource(R.string.settings_scan_start_desc),
                                    checked = autoScan,
                                    onChecked = onAutoScan,
                                    icon = Icons.Rounded.Radar,
                                    corners = groupCorners(0, 4),
                                )
                                SettingToggleRow(
                                    title = stringResource(R.string.settings_scan_charging),
                                    supporting = stringResource(R.string.settings_scan_charging_desc),
                                    checked = chargingOnly,
                                    onChecked = onChargingOnly,
                                    icon = Icons.Rounded.BatteryChargingFull,
                                    corners = groupCorners(1, 4),
                                )
                                SettingToggleRow(
                                    title = stringResource(R.string.settings_keep_awake),
                                    supporting = stringResource(R.string.settings_keep_awake_desc),
                                    checked = keepAwake,
                                    onChecked = onKeepAwake,
                                    icon = Icons.Rounded.ScreenLockPortrait,
                                    corners = groupCorners(2, 4),
                                )
                                SettingBlock(
                                    stringResource(R.string.settings_skip_short),
                                    supporting = stringResource(R.string.settings_skip_short_desc),
                                    icon = Icons.Rounded.Timer,
                                    corners = groupCorners(3, 4),
                                ) {
                                    SkipShortSlider(minSeconds, onMinSeconds)
                                }
                            }
                        }
                    }
                    Section.Spectrogram -> {
                        val preset = SpecPreset.of(fftSize, windowFn)
                        var paletteIndex by remember {
                            mutableStateOf(
                                context.getSharedPreferences("specty", android.content.Context.MODE_PRIVATE)
                                    .getInt("spectrogram_palette", 0).coerceIn(0, SpectrogramPalette.entries.lastIndex),
                            )
                        }
                        val palette = SpectrogramPalette.entries[paletteIndex]
                        Reveal(0) {
                            SettingGroup(null) {
                                SpectrogramPreview(fftSize, windowFn, palette, groupCorners(0, 5))
                                SettingBlock(
                                    stringResource(R.string.settings_preset),
                                    icon = Icons.Rounded.Tune,
                                    corners = groupCorners(1, 5),
                                ) {
                                    OptionSegmentedControl(
                                        SpecPreset.entries, preset,
                                        { if (it != SpecPreset.Custom) { onFftSize(it.fft); onWindowFn(it.window) } },
                                        { stringResource(it.labelRes) },
                                    )
                                }
                                SettingBlock(
                                    stringResource(R.string.settings_window_size),
                                    supporting = stringResource(R.string.settings_window_size_desc),
                                    icon = Icons.Rounded.Straighten,
                                    corners = groupCorners(2, 5),
                                ) {
                                    OptionSegmentedControl(fftChoices, fftSize, onFftSize, { "$it" })
                                }
                                SettingBlock(stringResource(R.string.settings_window_fn), supporting = stringResource(windowFn.noteRes), icon = Icons.Rounded.Functions, corners = groupCorners(3, 5)) {
                                    OptionDropdown(WindowFn.entries.toList(), windowFn, onWindowFn, { it.label })
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        stringResource(R.string.settings_window_apply),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                SettingBlock(
                                    stringResource(R.string.settings_spec_palette),
                                    icon = Icons.Rounded.ColorLens,
                                    corners = groupCorners(4, 5),
                                ) {
                                    KitFromMaterial {
                                        PaletteTiles(palette) {
                                            paletteIndex = it.ordinal
                                            context.getSharedPreferences("specty", android.content.Context.MODE_PRIVATE).edit().putInt("spectrogram_palette", it.ordinal).apply()
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Section.Glossary -> {
                        val terms = listOf(
                            Triple(R.string.term_true_peak, R.string.term_true_peak_body, TermIcons.TruePeak),
                            Triple(R.string.term_dynamic_range, R.string.term_dynamic_range_body, TermIcons.DynamicRange),
                            Triple(R.string.term_lufs, R.string.term_lufs_body, TermIcons.Loudness),
                            Triple(R.string.term_cutoff, R.string.term_cutoff_body, TermIcons.Cutoff),
                            Triple(R.string.term_upsampled, R.string.term_upsampled_body, TermIcons.Upsampled),
                            Triple(R.string.term_band_limited, R.string.term_band_limited_body, TermIcons.BandLimited),
                            Triple(R.string.term_rolloff, R.string.term_rolloff_body, TermIcons.BandLimited),
                        )
                        Reveal(0) {
                            KitFromMaterial { GlossaryList(terms) }
                        }
                    }
                    Section.Developer -> {
                        Reveal(0) {
                            SettingGroup(null) {
                                SettingToggleRow(
                                    title = stringResource(R.string.settings_logging),
                                    supporting = stringResource(R.string.settings_logging_desc),
                                    checked = logging,
                                    onChecked = onLogging,
                                    icon = Icons.Rounded.BugReport,
                                    corners = groupCorners(0, 3),
                                )
                                ListRow(
                                    title = stringResource(R.string.settings_log),
                                    supporting = stringResource(R.string.settings_log_desc),
                                    icon = Icons.Rounded.Terminal,
                                    corners = groupCorners(1, 3),
                                    onClick = onOpenLog,
                                )
                                ListRow(
                                    title = stringResource(R.string.settings_dev_off),
                                    supporting = stringResource(R.string.settings_dev_off_desc),
                                    icon = Icons.Rounded.Close,
                                    corners = groupCorners(2, 3),
                                    onClick = onDeveloperOff,
                                )
                            }
                    }
                    }
                    Section.About -> Unit
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().underlay(sectionDepth)) {
            ExpressiveTopBar(stringResource(R.string.settings_title), onBack = onBack)
            Box(Modifier.weight(1f)) { page(null) }
        }
        // A category opens over the list and follows the back swipe the way every other screen does.
        OverlayScreen(visible = open != null, gesture = sectionBack, depth = sectionDepth, id = "settingsSection", backdrop = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize()) {
                ExpressiveTopBar(stringResource((lastOpen ?: Section.About).titleRes), onBack = { onSection(null) })
                Box(Modifier.weight(1f)) { page(lastOpen) }
            }
        }
    }
}

/** Drags between off and three minutes; the value is only saved once the finger lifts. */
// The state-based Slider that replaces this one is still settling in the material3 beta this app is on.
@Suppress("DEPRECATION")
@Composable
private fun SkipShortSlider(seconds: Int, onChange: (Int) -> Unit) {
    var value by remember(seconds) { mutableFloatStateOf(seconds.toFloat()) }
    val shown = value.roundToInt()
    val label = if (shown == 0) stringResource(R.string.settings_skip_off) else stringResource(R.string.settings_skip_seconds, shown)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Slider(
            value = value,
            onValueChange = { value = it },
            onValueChangeFinished = { onChange(value.roundToInt()) },
            valueRange = 0f..SKIP_MAX_SECONDS.toFloat(),
            steps = SKIP_MAX_SECONDS / SKIP_STEP_SECONDS - 1,
            modifier = Modifier.weight(1f).semantics { stateDescription = label },
        )
        Text(
            label,
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = 48.dp),
        )
    }
}

/** A miniature navigation bar: a line under an item stands for its title. */
@Composable
private fun NavLabelsPicture(labels: com.rotatsulabs.specty.ui.design.components.NavLabels, tint: androidx.compose.ui.graphics.Color) {
    Canvas(Modifier.size(40.dp, 24.dp)) {
        val slot = size.width / 3
        repeat(3) { index ->
            val titled = when (labels) {
                com.rotatsulabs.specty.ui.design.components.NavLabels.Always -> true
                com.rotatsulabs.specty.ui.design.components.NavLabels.ActiveOnly -> index == 0
                com.rotatsulabs.specty.ui.design.components.NavLabels.Never -> false
            }
            val x = slot * index + slot / 2
            val y = if (titled) size.height * 0.35f else size.height / 2
            drawCircle(tint, radius = 4.dp.toPx(), center = Offset(x, y))
            if (titled) {
                drawLine(tint, Offset(x - 4.dp.toPx(), size.height * 0.8f), Offset(x + 4.dp.toPx(), size.height * 0.8f), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
            }
        }
    }
}

/** Big tiles to pick from, each with a small picture of its choice above the label, like the theme and shape pickers of other apps. */
@Composable
private fun <T> ChoiceTiles(items: List<T>, selected: T, onSelect: (T) -> Unit, label: @Composable (T) -> String, picture: @Composable (T, androidx.compose.ui.graphics.Color) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { item ->
            val on = item == selected
            val content = if (on) scheme.onSecondaryContainer else scheme.onSurfaceVariant
            androidx.compose.material3.Surface(
                onClick = { onSelect(item) },
                modifier = Modifier.weight(1f),
                shape = com.rotatsulabs.specty.ui.design.SpectyShapes.Tile.toShape(),
                color = if (on) scheme.secondaryContainer else scheme.surfaceContainerHigh,
                contentColor = content,
                border = if (on) androidx.compose.foundation.BorderStroke(2.dp, scheme.primary) else null,
            ) {
                Column(
                    Modifier.padding(vertical = 14.dp, horizontal = 4.dp),
                    horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    androidx.compose.foundation.layout.Box(Modifier.size(40.dp), contentAlignment = androidx.compose.ui.Alignment.Center) { picture(item, content) }
                    Text(label(item), style = MaterialTheme.typography.labelLarge, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                }
            }
        }
    }
}

/** Quick starting points for the window size and function; [Custom] stands for any other combination. */
private enum class SpecPreset(val labelRes: Int, val fft: Int, val window: WindowFn) {
    Fast(R.string.preset_fast, 1024, WindowFn.Hann),
    Balanced(R.string.preset_balanced, 2048, WindowFn.Hann),
    Detailed(R.string.preset_detailed, 4096, WindowFn.BlackmanHarris),
    Custom(R.string.preset_custom, 0, WindowFn.Hann);

    companion object {
        fun of(fft: Int, window: WindowFn): SpecPreset = entries.firstOrNull { it != Custom && it.fft == fft && it.window == window } ?: Custom
    }
}

/** A plain statement of what the app can read and where data goes. */
@Composable
private fun PrivacyCard() {
    val scheme = MaterialTheme.colorScheme
    androidx.compose.material3.Surface(
        Modifier.fillMaxWidth(),
        shape = com.rotatsulabs.specty.ui.design.SpectyShapes.Card.toShape(),
        color = scheme.secondaryContainer,
        contentColor = scheme.onSecondaryContainer,
    ) {
        androidx.compose.foundation.layout.Row(
            Modifier.padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(28.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.settings_privacy_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.settings_privacy_body), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** The settings categories. The settings page lists them; each opens its own page, and About opens the About screen. */
private enum class Section(val titleRes: Int, val icon: ImageVector) {
    Appearance(R.string.settings_appearance, Icons.Rounded.Palette),
    Spectrogram(R.string.settings_spectrogram, Icons.Rounded.GraphicEq),
    Library(R.string.settings_library, Icons.Rounded.LibraryMusic),
    Scan(R.string.settings_scanning, Icons.Rounded.Radar),
    Glossary(R.string.glossary_title, Icons.AutoMirrored.Rounded.MenuBook),
    Developer(R.string.settings_developer, Icons.Rounded.Terminal),
    About(R.string.about_title, Icons.Rounded.Info),
}

/** One searchable setting: what the field matches against and the category a tap opens. */
private class SettingHit(val titleRes: Int, val descRes: Int?, val section: Section, val icon: ImageVector)

private val SETTING_HITS = listOf(
    SettingHit(R.string.settings_theme, null, Section.Appearance, Icons.Rounded.DarkMode),
    SettingHit(R.string.settings_dynamic_colour, R.string.settings_dynamic_colour_desc, Section.Appearance, Icons.Rounded.Palette),
    SettingHit(R.string.settings_palette, R.string.settings_palette_desc, Section.Appearance, Icons.Rounded.ColorLens),
    SettingHit(R.string.settings_pure_black, R.string.settings_pure_black_desc, Section.Appearance, Icons.Rounded.Contrast),
    SettingHit(R.string.settings_reduce_motion, R.string.settings_reduce_motion_desc, Section.Appearance, Icons.Rounded.Animation),
    SettingHit(R.string.settings_fluid, R.string.settings_fluid_desc, Section.Appearance, Icons.Rounded.WaterDrop),
    SettingHit(R.string.settings_haptics, R.string.settings_haptics_desc, Section.Appearance, Icons.Rounded.Vibration),
    SettingHit(R.string.settings_app_language, R.string.settings_language_desc, Section.Appearance, Icons.Rounded.Language),
    SettingHit(R.string.settings_density, R.string.settings_density_desc, Section.Appearance, Icons.Rounded.ViewAgenda),
    SettingHit(R.string.settings_cover_shape, R.string.settings_cover_shape_desc, Section.Appearance, Icons.Rounded.Image),
    SettingHit(R.string.settings_show_result, R.string.settings_show_result_desc, Section.Appearance, Icons.Rounded.Verified),
    SettingHit(R.string.settings_show_format, R.string.settings_show_format_desc, Section.Appearance, Icons.Rounded.AudioFile),
    SettingHit(R.string.settings_show_folder, R.string.settings_show_folder_desc, Section.Appearance, Icons.Rounded.FolderOpen),
    SettingHit(R.string.settings_tab_titles, R.string.settings_tab_titles_desc, Section.Appearance, Icons.AutoMirrored.Rounded.Label),
    SettingHit(R.string.settings_preset, R.string.settings_preset_desc, Section.Spectrogram, Icons.Rounded.GraphicEq),
    SettingHit(R.string.settings_window_size, R.string.settings_window_size_desc, Section.Spectrogram, Icons.Rounded.Straighten),
    SettingHit(R.string.settings_window_fn, null, Section.Spectrogram, Icons.Rounded.Functions),
    SettingHit(R.string.settings_spec_palette, R.string.settings_spec_palette_desc, Section.Spectrogram, Icons.Rounded.Palette),
    SettingHit(R.string.settings_scan_start, R.string.settings_scan_start_desc, Section.Scan, Icons.Rounded.Radar),
    SettingHit(R.string.settings_scan_charging, R.string.settings_scan_charging_desc, Section.Scan, Icons.Rounded.BatteryChargingFull),
    SettingHit(R.string.settings_keep_awake, R.string.settings_keep_awake_desc, Section.Scan, Icons.Rounded.ScreenLockPortrait),
    SettingHit(R.string.settings_skip_short, R.string.settings_skip_short_desc, Section.Scan, Icons.Rounded.Timer),
    SettingHit(R.string.settings_storage, null, Section.Library, Icons.Rounded.DeleteSweep),
    SettingHit(R.string.library_export_csv, null, Section.Library, Icons.Rounded.TableChart),
    SettingHit(R.string.settings_logging, R.string.settings_logging_desc, Section.Developer, Icons.Rounded.Terminal),
    SettingHit(R.string.glossary_title, R.string.glossary_desc, Section.Glossary, Icons.AutoMirrored.Rounded.MenuBook),
    SettingHit(R.string.about_title, R.string.about_tagline, Section.About, Icons.Rounded.Info),
)

/** The pill above the settings list: typing replaces the categories with the settings that match. */
@Composable
private fun SettingsSearchField(query: String, onQuery: (String) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    androidx.compose.foundation.layout.Row(
        Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(scheme.surfaceContainerHigh)
            .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, contentDescription = null, tint = scheme.onSurfaceVariant)
        Box(Modifier.weight(1f)) {
            androidx.compose.foundation.text.BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = scheme.onSurface),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(scheme.primary),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                modifier = Modifier.fillMaxWidth(),
            )
            if (query.isEmpty()) {
                Text(stringResource(R.string.settings_search), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
            }
        }
        if (query.isNotEmpty()) {
            androidx.compose.material3.IconButton(onClick = { onQuery("") }) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.settings_search_clear), tint = scheme.onSurfaceVariant)
            }
        }
    }
}
