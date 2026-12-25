package com.rotatsulabs.specty.ui.screens

import com.rotatsulabs.specty.ui.components.withoutExplicitMark
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import com.rotatsulabs.specty.ui.design.SpectyShapes
import com.rotatsulabs.specty.ui.design.components.ExpressiveMenuItem
import com.rotatsulabs.specty.ui.design.components.ButtonKind
import com.rotatsulabs.specty.ui.design.components.EmptyState
import com.rotatsulabs.specty.ui.design.components.ExpressiveButton
import com.rotatsulabs.specty.ui.design.components.ExpressiveIconButton
import com.rotatsulabs.specty.ui.design.components.MorphSurface
import com.rotatsulabs.specty.ui.design.components.Pill
import com.rotatsulabs.specty.ui.design.components.ShapeLoader
import com.rotatsulabs.specty.ui.design.components.SpectyCard
import com.rotatsulabs.specty.ui.design.components.VerdictLabel
import com.rotatsulabs.specty.ui.design.components.WavyProgressBar
import android.Manifest
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.draw.clip
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import com.rotatsulabs.specty.ui.design.AdaptiveMath
import com.rotatsulabs.specty.ui.design.rememberWidthDp
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreVert
import com.rotatsulabs.specty.batch.BatchScanner
import com.rotatsulabs.specty.batch.ScanNote
import com.rotatsulabs.specty.batch.res
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.rotatsulabs.specty.ui.toShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.annotation.StringRes
import com.rotatsulabs.specty.R
import com.rotatsulabs.specty.audio.Verdict
import com.rotatsulabs.specty.data.Track
import com.rotatsulabs.specty.ui.LibraryState
import com.rotatsulabs.specty.ui.components.CoverImage
import com.rotatsulabs.specty.ui.components.Fmt
import com.rotatsulabs.specty.ui.design.CoverFlight
import com.rotatsulabs.specty.ui.design.CoverSource
import com.rotatsulabs.specty.ui.theme.Motion
import kotlin.math.PI
import kotlin.math.sin
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import com.rotatsulabs.specty.ui.design.Corners
import com.rotatsulabs.specty.ui.design.components.verdictStyle

@StringRes
internal fun SortField.labelRes(): Int = when (this) {
    SortField.Title -> R.string.sort_title
    SortField.Artist -> R.string.sort_artist
    SortField.Album -> R.string.sort_album
    SortField.Duration -> R.string.sort_length
    SortField.Size -> R.string.sort_size
    SortField.Modified -> R.string.sort_modified
    SortField.Result -> R.string.sort_result
}

/** Results from the ones worth a look down to tracks not checked yet; this is the order of the Result sort. */
private val RESULT_ORDER = ResultFilter.ORDER

/**
 * The main screen: a header that stays put and three pages under it, tracks, albums and artists, that slide past
 * each other. Search filters whichever is showing.
 */
@Composable
fun LibraryScreen(
    state: LibraryState,
    onLoad: (force: Boolean) -> Unit,
    onOpen: (Track, androidx.compose.ui.geometry.Rect?, CoverSource?) -> Unit,
    onPickFile: () -> Unit,
    onPickFolder: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenCollection: (String, Rect?, CoverSource?) -> Unit = { _, _, _ -> },
    /** Carries a tapped album or artist cover into its page; the tapped cover hides while it flies. */
    pageFlight: CoverFlight? = null,
    /** The tracks, albums and artists pages, in [BrowseKind] order; swiping moves between them. */
    pager: PagerState,
    verdicts: Map<String, Verdict>,
    keyFor: (Track) -> String,
    batch: BatchScanner.State = BatchScanner.State(),
    onScanAll: () -> Unit = {},
    onCancelScan: () -> Unit = {},
    onDismissScan: () -> Unit = {},
    onCompare: (Track, Track) -> Unit = { _, _ -> },
    dockVisible: Boolean = false,
    flight: CoverFlight? = null,
    searching: Boolean = false,
    /** The text typed in the Search tab's field, which the app draws at the bottom of the screen. */
    query: String = "",
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val hasFolders = state.folders.isNotEmpty()
    LaunchedEffect(Unit) { onLoad(false) }
    // Notifications are optional: the scan runs either way, the permission only shows its progress.
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onScanAll() }
    val startScan = {
        // The permission only exists from Android 13.
        val allowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (allowed) onScanAll() else notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    // The layout is remembered between launches; the filter and the picks only for this visit.
    val prefs = remember { context.getSharedPreferences("specty", Context.MODE_PRIVATE) }
    var stored by remember { mutableStateOf(LibraryView.load(prefs)) }
    val layout = stored.copy(browse = browseAt(pager.currentPage))
    val setLayout = { next: LibraryView -> stored = next; next.save(prefs) }
    var filterMask by rememberSaveable { mutableStateOf(0) }
    var pickedRaw by rememberSaveable { mutableStateOf("") }
    val filters = remember(filterMask) { ResultFilter.fromMask(filterMask) }

    val verdictByTrack = remember(state.tracks, verdicts, keyFor) {
        state.tracks.associate { it.uri.toString() to verdicts[keyFor(it)] }
    }

    val filterCounts = remember(verdictByTrack) { ResultFilter.counts(verdictByTrack.values) }

    val unscanned = remember(verdictByTrack) { verdictByTrack.values.count { it == null } }

    val fields = remember(verdictByTrack) {
        TrackFields<Track>(
            title = { it.title }, artist = { it.artist }, album = { it.album }, durationMs = { it.durationMs },
            sizeBytes = { it.sizeBytes }, modifiedSec = { it.modifiedSec }, format = { it.extension },
            resultRank = { RESULT_ORDER.indexOf(ResultFilter.of(verdictByTrack[it.uri.toString()])) },
        )
    }
    val visible = remember(state.tracks, fields, query, layout.sort, layout.ascending, filters) {
        val searched = if (query.isBlank()) {
            state.tracks
        } else {
            state.tracks.filter {
                it.title.contains(query, ignoreCase = true) ||
                    (it.artist?.contains(query, ignoreCase = true) == true) ||
                    (it.album?.contains(query, ignoreCase = true) == true)
            }
        }
        val filtered = searched.filter { filters.accepts(verdictByTrack[it.uri.toString()]) }
        LibraryOrder.sort(filtered, layout.sort, layout.ascending, fields)
    }
    val collectionsOf = remember(visible, layout.ascending, fields) {
        BrowseKind.entries.associateWith { kind ->
            val list = when (kind) {
                BrowseKind.Albums -> Browse.albums(visible, fields)
                BrowseKind.Artists -> Browse.artists(visible, fields)
                BrowseKind.Tracks -> emptyList()
            }
            if (layout.ascending) list else list.reversed()
        }
    }

    val picks = remember(pickedRaw, state.tracks) {
        ComparePicks.decode(pickedRaw).mapNotNull { id -> state.tracks.firstOrNull { it.uri.toString() == id } }
    }
    val pickedIds = remember(picks) { picks.map { it.uri.toString() }.toSet() }
    val selecting = picks.isNotEmpty()
    BackHandler(enabled = selecting) { pickedRaw = "" }
    val pickHaptic = LocalHapticFeedback.current
    val togglePick = { track: Track ->
        pickHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
        pickedRaw = ComparePicks.encode(ComparePicks.toggle(ComparePicks.decode(pickedRaw), track.uri.toString()))
    }
    val hasTracks = hasFolders && state.error == null && state.tracks.isNotEmpty()

    val columns = AdaptiveMath.columns(rememberWidthDp())
    val navBar = com.rotatsulabs.specty.ui.theme.LocalNavBarInset.current
    Box(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Header(
                subtitle = when {
                    state.tracks.isEmpty() -> null
                    layout.browse == BrowseKind.Albums -> collectionsOf.getValue(BrowseKind.Albums).size.let { pluralStringResource(R.plurals.library_albums, it, it) }
                    layout.browse == BrowseKind.Artists -> collectionsOf.getValue(BrowseKind.Artists).size.let { pluralStringResource(R.plurals.library_artists, it, it) }
                    else -> pluralStringResource(R.plurals.library_tracks, state.tracks.size, state.tracks.size)
                },
                canRescan = hasFolders,
                onRescan = { onLoad(true) },
                onPickFile = onPickFile,
                onSettings = onOpenSettings,
                sortButton = { shape ->
                    if (hasTracks) {
                        LayoutMenu(
                            shape = shape,
                            browse = layout.browse, sort = layout.sort, ascending = layout.ascending, grid = layout.grid,
                            onSort = { setLayout(layout.copy(sort = it)) },
                            onToggleOrder = { setLayout(layout.copy(ascending = !layout.ascending)) },
                            onToggleGrid = { setLayout(layout.copy(grid = !layout.grid)) },
                        )
                    }
                },
            )
            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { page ->
                val kind = browseAt(page)
                val collections = collectionsOf.getValue(kind)
                val wide = layout.grid || kind != BrowseKind.Tracks
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    LazyColumn(
                        Modifier.fillMaxSize().widthIn(max = (if (wide) AdaptiveMath.LIBRARY_MAX else 760).dp),
                        state = rememberLazyListState(),
                    ) {
                        // The tracks page always offers the filters; the others only show them while one is on.
                        if (hasTracks && (kind == BrowseKind.Tracks || filters.isNotEmpty())) {
                            item(key = "filters") {
                                FilterChips(
                                    selected = filters,
                                    counts = filterCounts,
                                    onToggle = { f -> filterMask = ResultFilter.toMask(if (f in filters) filters - f else filters + f) },
                                    onClear = { filterMask = 0 },
                                )
                            }
                        }
                        if (batch.running || batch.finished) {
                            item(key = "batch") {
                                BatchCard(batch, onCancel = onCancelScan, onDismiss = onDismissScan)
                            }
                        } else if (hasTracks && kind == BrowseKind.Tracks && unscanned > 0 && filters.isEmpty() && query.isBlank()) {
                            item(key = "unchecked") { CheckCard(state.tracks.size - unscanned, state.tracks.size, startScan) }
                        }
                        when {
                            !hasFolders -> item(key = "folders") {
                                Box(Modifier.fillParentMaxHeight(0.6f).fillMaxWidth()) { FolderPrompt(onPickFolder) }
                            }
                            state.loading && state.tracks.isEmpty() -> item(key = "loading") {
                                Box(Modifier.fillParentMaxHeight(0.6f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    ShapeLoader(size = 56.dp)
                                }
                            }
                            state.error != null -> item(key = "error") {
                                Box(Modifier.fillParentMaxHeight(0.5f).fillMaxWidth()) { Message(state.error.ifEmpty { stringResource(R.string.library_error) }) }
                            }
                            state.tracks.isEmpty() -> item(key = "empty") {
                                Box(Modifier.fillParentMaxHeight(0.5f).fillMaxWidth()) {
                                    Message(stringResource(R.string.library_empty_folders))
                                }
                            }
                            visible.isEmpty() && filters.isNotEmpty() -> item(key = "nofilter") {
                                Box(Modifier.fillParentMaxHeight(0.5f).fillMaxWidth()) { FilterEmpty(onClear = { filterMask = 0 }) }
                            }
                            visible.isEmpty() -> item(key = "nomatch") {
                                Box(Modifier.fillParentMaxHeight(0.4f).fillMaxWidth()) { Message(stringResource(R.string.library_no_match)) }
                            }
                            kind != BrowseKind.Tracks -> {
                                itemsIndexed(collections.chunked(columns), key = { _, row -> "c" + row.first().id }) { _, row ->
                                    Row(
                                        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)
                                            .animateItem(fadeInSpec = null, fadeOutSpec = null, placementSpec = Motion.spatial()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        row.forEach { c ->
                                            CollectionCard(
                                                c,
                                                checked = c.items.count { verdictByTrack[it.uri.toString()] != null },
                                                onClick = { b, cover -> onOpenCollection(c.id, b, cover) },
                                                modifier = Modifier.weight(1f),
                                                flight = pageFlight,
                                            )
                                        }
                                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                            layout.grid -> {
                                itemsIndexed(visible.chunked(columns), key = { _, pair -> "g" + pair.first().uri.toString() }) { rowIndex, pair ->
                                    Row(
                                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                                            .animateItem(fadeInSpec = null, fadeOutSpec = null, placementSpec = Motion.spatial()),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    ) {
                                        pair.forEachIndexed { i, track ->
                                            TrackTile(
                                                track, rowIndex * columns + i, verdictByTrack[track.uri.toString()], { b, c -> onOpen(track, b, c) },
                                                Modifier.weight(1f), flight,
                                                selected = track.uri.toString() in pickedIds, selecting = selecting, onToggle = { togglePick(track) },
                                            )
                                        }
                                        repeat(columns - pair.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                            }
                            else -> {
                                itemsIndexed(visible, key = { _, t -> t.uri.toString() }) { index, track ->
                                    TrackRow(
                                        track, index, verdictByTrack[track.uri.toString()], { b, c -> onOpen(track, b, c) },
                                        Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null, placementSpec = Motion.spatial())
                                            .padding(start = 8.dp, end = 8.dp, bottom = 2.dp),
                                        flight,
                                        selected = track.uri.toString() in pickedIds, selecting = selecting, onToggle = { togglePick(track) },
                                        corners = segmentCorners(index, visible.size),
                                    )
                                }
                            }
                        }
                        item(key = "bottom") { Spacer(Modifier.height(navBar + (if (dockVisible) 128.dp else 24.dp))) }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = selecting,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(Motion.spatial()) { it } + fadeIn(Motion.effects()),
            exit = slideOutVertically(Motion.spatial()) { it } + fadeOut(Motion.effects()),
        ) {
            PickBar(
                count = picks.size,
                onClear = { pickedRaw = "" },
                onCompare = {
                    if (picks.size == ComparePicks.MAX) {
                        onCompare(picks[0], picks[1])
                        pickedRaw = ""
                    }
                },
                modifier = Modifier.padding(bottom = com.rotatsulabs.specty.ui.theme.LocalNavBarInset.current + (if (dockVisible) 112.dp else 0.dp)),
            )
        }
    }
}

// ---- header --------------------------------------------------------------------------------

private fun browseAt(page: Int): BrowseKind = BrowseKind.entries[page.coerceIn(0, BrowseKind.entries.lastIndex)]

/** Large outer corners on the first and last row of a group, small ones where rows meet. */
private fun segmentCorners(index: Int, count: Int): Corners {
    val top = if (index == 0) 24.dp else 6.dp
    val bottom = if (index == count - 1) 24.dp else 6.dp
    return Corners(top, top, bottom, bottom)
}

/** The title, what the page holds, and two joined buttons: sort and more. */
@Composable
private fun Header(
    subtitle: String?,
    canRescan: Boolean,
    onRescan: () -> Unit,
    onPickFile: () -> Unit,
    onSettings: () -> Unit,
    sortButton: @Composable (Corners) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.nav_library), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold, maxLines = 1)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            sortButton(Corners(24.dp, 8.dp, 8.dp, 24.dp))
            Box {
                HeaderButton(Icons.Rounded.MoreVert, stringResource(R.string.library_more), Corners(8.dp, 24.dp, 24.dp, 8.dp)) { menu = true }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = RoundedCornerShape(20.dp)) {
                    ExpressiveMenuItem(
                        text = { Text(stringResource(R.string.library_analyse)) },
                        leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null) },
                        onClick = { menu = false; onPickFile() },
                    )
                    if (canRescan) {
                        ExpressiveMenuItem(
                            text = { Text(stringResource(R.string.library_menu_rescan)) },
                            leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                            onClick = { menu = false; onRescan() },
                        )
                    }
                    ExpressiveMenuItem(
                        text = { Text(stringResource(R.string.settings_title)) },
                        leadingIcon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                        onClick = { menu = false; onSettings() },
                    )
                }
            }
        }
    }
}

@Composable
private fun HeaderButton(icon: ImageVector, description: String, corners: Corners, onClick: () -> Unit) {
    MorphSurface(
        Modifier.size(48.dp), corners = corners,
        color = MaterialTheme.colorScheme.surfaceContainer, onClick = onClick, role = Role.Button,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(icon, contentDescription = description) }
    }
}

/** How much of the library has a result, with the way to get the rest. */
@Composable
private fun CheckCard(checked: Int, total: Int, onCheck: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
        shape = RoundedCornerShape(24.dp),
        color = scheme.surfaceContainerHigh,
    ) {
        Row(
            Modifier.padding(start = 18.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.library_checked_of, checked, total), style = MaterialTheme.typography.titleMedium)
                CheckedBar(checked, total)
            }
            ExpressiveButton(stringResource(R.string.library_check_all), onCheck)
        }
    }
}

/** The app icon, drawn live: three overlapping sound bars that keep moving. */
@Composable
internal fun EqualizerMark(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "equalizer")
    val phase = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )
    val gap = MaterialTheme.colorScheme.surface
    Canvas(modifier.size(96.dp)) {
        val u = size.width / 108f
        // x, centre y, width, height and gradient of each bar; the tall one is drawn last, so it sits in front.
        class Bar(val x: Float, val cy: Float, val h: Float, val top: Color, val bottom: Color)
        val bars = listOf(
            Bar(21f, 55f, 38f, Color(0xFF7FA8FF), Color(0xFF3D6BFF)),
            Bar(61f, 62f, 44f, Color(0xFF5CE0C0), Color(0xFF2F9BFF)),
            Bar(41f, 54f, 66f, Color(0xFFFFC24D), Color(0xFFFF4F87)),
        )
        bars.forEachIndexed { i, bar ->
            val h = bar.h * (0.88f + 0.12f * sin(phase.value * 2f * PI.toFloat() + i * 2.1f)) * u
            val top = bar.cy * u - h / 2f
            val left = bar.x * u
            val w = 25f * u
            drawRoundRect(gap, Offset(left - 1.7f * u, top - 1.7f * u), Size(w + 3.4f * u, h + 3.4f * u), androidx.compose.ui.geometry.CornerRadius(w / 2f + 1.7f * u))
            drawRoundRect(
                brush = androidx.compose.ui.graphics.Brush.verticalGradient(listOf(bar.top, bar.bottom), startY = top, endY = top + h),
                topLeft = Offset(left, top), size = Size(w, h), cornerRadius = androidx.compose.ui.geometry.CornerRadius(w / 2f),
            )
        }
    }
}

// ---- batch scan ----------------------------------------------------------------------------------

@Composable
private fun BatchCard(batch: BatchScanner.State, onCancel: () -> Unit, onDismiss: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    SpectyCard(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        corners = SpectyShapes.Card,
        color = scheme.secondaryContainer,
    ) {
        androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalContentColor provides scheme.onSecondaryContainer) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        when {
                            batch.running -> stringResource(R.string.scan_running)
                            batch.cancelled -> stringResource(R.string.scan_cancelled)
                            batch.note != ScanNote.None -> stringResource(R.string.scan_stopped)
                            else -> stringResource(R.string.scan_finished)
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    val summary = buildList {
                        add(stringResource(R.string.scan_analysed, batch.done))
                        if (batch.skipped > 0) add(stringResource(R.string.scan_skipped, batch.skipped))
                        if (batch.flagged > 0) add(stringResource(R.string.scan_flagged, batch.flagged))
                        if (batch.failed > 0) add(stringResource(R.string.scan_failed, batch.failed))
                    }.joinToString(stringResource(R.string.scan_sep))
                    val noteText = if (batch.note == ScanNote.None) "" else stringResource(batch.note.res, batch.noteDetail)
                    Text(
                        if (batch.running && batch.note != ScanNote.None) noteText else
                        if (batch.running && batch.current.isNotEmpty()) batch.current else
                            if (batch.note != ScanNote.None) stringResource(R.string.scan_with_note, summary, noteText) else summary,
                        style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (batch.running) {
                    ExpressiveButton(stringResource(R.string.action_cancel), onCancel, kind = ButtonKind.Text)
                } else {
                    ExpressiveIconButton(Icons.Rounded.Close, stringResource(R.string.action_dismiss), onDismiss, tonal = false)
                }
            }
            if (batch.running) {
                Spacer(Modifier.height(10.dp))
                WavyProgressBar(batch.fraction, color = scheme.onSecondaryContainer, track = scheme.onSecondaryContainer.copy(alpha = 0.18f))
                Spacer(Modifier.height(6.dp))
                Text(stringResource(R.string.scan_progress, batch.processed, batch.total), style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

// ---- library health ---------------------------------------------------------------------------

// ---- search, filters, section bar ---------------------------------------------------------------

/** Sort, order and list or grid, in one menu next to the filter button. */
@Composable
private fun LayoutMenu(
    shape: Corners,
    browse: BrowseKind,
    sort: SortField,
    ascending: Boolean,
    grid: Boolean,
    onSort: (SortField) -> Unit,
    onToggleOrder: () -> Unit,
    onToggleGrid: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val rotation by animateFloatAsState(if (ascending) 0f else 180f, Motion.spatial(), label = "sortArrow")
    Box {
        HeaderButton(Icons.AutoMirrored.Rounded.Sort, stringResource(R.string.library_sort_by), shape) { menu = true }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = RoundedCornerShape(20.dp)) {
            if (browse == BrowseKind.Tracks) {
                MenuLabel(stringResource(R.string.library_sort_by))
                SortField.entries.forEach { key ->
                    ExpressiveMenuItem(
                        text = { Text(stringResource(key.labelRes()), fontWeight = if (key == sort) FontWeight.Bold else FontWeight.Normal) },
                        checked = key == sort,
                        onClick = { menu = false; onSort(key) },
                    )
                }
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
            }
            ExpressiveMenuItem(
                text = { Text(stringResource(if (ascending) R.string.library_ascending else R.string.library_descending)) },
                leadingIcon = { Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = null, modifier = Modifier.rotate(rotation)) },
                onClick = { onToggleOrder() },
            )
            if (browse == BrowseKind.Tracks) {
                ExpressiveMenuItem(
                    text = { Text(stringResource(if (grid) R.string.library_show_list else R.string.library_show_grid)) },
                    leadingIcon = { Icon(if (grid) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView, contentDescription = null) },
                    onClick = { menu = false; onToggleGrid() },
                )
            }
        }
    }
}

// ---- tracks -----------------------------------------------------------------------------------------

@Composable
internal fun CoverFallback(track: Track) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.MusicNote, contentDescription = null, modifier = Modifier.size(28.dp))
        }
    }
}

/** Flat row: no card, just cover, text and a trailing badge. Pressing morphs the corners. */
@Composable
internal fun TrackRow(
    track: Track,
    index: Int,
    verdict: Verdict?,
    onOpen: (Rect?, CoverSource?) -> Unit,
    modifier: Modifier = Modifier,
    flight: CoverFlight? = null,
    selected: Boolean = false,
    selecting: Boolean = false,
    onToggle: () -> Unit = {},
    corners: Corners = SpectyShapes.Row,
) {
    var bounds by remember { mutableStateOf<Rect?>(null) }
    var coverBounds by remember { mutableStateOf<Rect?>(null) }
    val style = com.rotatsulabs.specty.ui.LocalRowStyle.current
    val cover = if (style.compact) 44.dp else 56.dp
    MorphSurface(
        modifier = modifier.fillMaxWidth().onGloballyPositioned { bounds = it.boundsInRoot() },
        corners = corners,
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        animateColor = selecting,
        onClick = { if (selecting) onToggle() else onOpen(bounds, CoverSource(coverBounds, com.rotatsulabs.specty.ui.rowCoverSpec(style), 180)) },
        onLongClick = onToggle,
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = if (style.compact) 6.dp else 10.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                CoverImage(
                    uri = track.uri,
                    shape = style.coverShape.toShape(),
                    modifier = Modifier
                        .size(cover)
                        .onGloballyPositioned { coverBounds = it.boundsInRoot() }
                        .graphicsLayer { alpha = if (flight?.hides(track.uri) == true) 0f else 1f },
                    sizePx = 180,
                ) { CoverFallback(track) }
                if (selected) {
                    SelectMark(Modifier.align(Alignment.BottomEnd))
                } else if (verdict != null && style.showResult) {
                    CoverBadge(verdict, Modifier.align(Alignment.BottomEnd).offset(4.dp, 4.dp))
                }
            }
            Column(Modifier.weight(1f)) {
                Text(track.title.withoutExplicitMark(), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val parts = listOfNotNull(
                    track.artist,
                    Fmt.duration(track.durationMs / 1000.0),
                    track.extension.takeIf { style.showFormat && it.isNotEmpty() },
                )
                Text(
                    parts.joinToString("  ·  "), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (style.showFolder) trackFolder(track)?.let {
                    Text(
                        it, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** A track's result as a small mark on the corner of its cover, which leaves the title the full width. */
@Composable
private fun CoverBadge(verdict: Verdict, modifier: Modifier = Modifier) {
    val look = verdictStyle(verdict) ?: return
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier.size(22.dp).background(scheme.surfaceContainerLow, CircleShape).padding(2.dp).background(look.accent, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(look.icon, contentDescription = look.label, modifier = Modifier.size(12.dp), tint = scheme.surface)
    }
}

/** The folder a track is in, read from its document address, such as "Music/Laufey/Bewitched"; null when it cannot be told. */
internal fun trackFolder(track: Track): String? {
    val id = track.uri.lastPathSegment ?: return null
    val path = id.substringAfter(':', id).substringBeforeLast('/', "")
    return path.takeIf { it.isNotEmpty() }
}

/** Cover-first tile for the grid view, with the format and verdict laid over the artwork. */
@Composable
private fun TrackTile(
    track: Track,
    index: Int,
    verdict: Verdict?,
    onOpen: (Rect?, CoverSource?) -> Unit,
    modifier: Modifier = Modifier,
    flight: CoverFlight? = null,
    selected: Boolean = false,
    selecting: Boolean = false,
    onToggle: () -> Unit = {},
) {
    var bounds by remember { mutableStateOf<Rect?>(null) }
    var coverBounds by remember { mutableStateOf<Rect?>(null) }
    MorphSurface(
        modifier = modifier
            .onGloballyPositioned { bounds = it.boundsInRoot() },
        corners = SpectyShapes.Tile,
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
        animateColor = selecting,
        onClick = { if (selecting) onToggle() else onOpen(bounds, CoverSource(coverBounds, com.rotatsulabs.specty.ui.design.CoverSpec.rounded(20f), 420)) },
        onLongClick = onToggle,
    ) {
        Column(Modifier.padding(bottom = 6.dp)) {
            Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
                CoverImage(
                    uri = track.uri,
                    shape = SpectyShapes.Tile.toShape(),
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { coverBounds = it.boundsInRoot() }
                        .graphicsLayer { alpha = if (flight?.hides(track.uri) == true) 0f else 1f },
                    sizePx = 420,
                ) { CoverFallback(track) }
                if (verdict != null) Box(Modifier.align(Alignment.TopEnd).padding(10.dp)) { VerdictBadge(verdict) }
                if (selected) SelectMark(Modifier.align(Alignment.TopStart).padding(10.dp))
                if (track.extension.isNotEmpty()) {
                    Pill(
                        track.extension,
                        Modifier.align(Alignment.BottomStart).padding(10.dp),
                        container = Color.Black.copy(alpha = 0.55f),
                        content = Color.White,
                    )
                }
            }
            Text(
                track.title.withoutExplicitMark(),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 10.dp),
            )
            Text(
                track.artist ?: Fmt.duration(track.durationMs / 1000.0),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
        }
    }
}


@Composable
private fun MenuLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

/** Tick on the cover of a track picked for comparing. */
@Composable
private fun SelectMark(modifier: Modifier = Modifier) {
    Box(
        modifier.size(22.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onPrimary)
    }
}

/** Replaces the analyse button while tracks are picked: how many, and the way to compare or let go. */
@Composable
private fun PickBar(count: Int, onClear: () -> Unit, onCompare: () -> Unit, modifier: Modifier = Modifier) {
    MorphSurface(
        modifier.fillMaxWidth().padding(16.dp),
        corners = SpectyShapes.Card,
        color = MaterialTheme.colorScheme.secondaryContainer,
        morphOnPress = false,
        shadowElevation = 6.dp,
    ) {
        Row(Modifier.padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            ExpressiveIconButton(Icons.Rounded.Close, stringResource(R.string.pick_clear), onClear, tonal = false)
            Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                Text(stringResource(R.string.pick_count, count), style = MaterialTheme.typography.titleMedium)
                if (count < ComparePicks.MAX) {
                    Text(
                        stringResource(R.string.pick_one_more),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f),
                    )
                }
            }
            ExpressiveButton(stringResource(R.string.pick_compare), onCompare, enabled = count == ComparePicks.MAX)
        }
    }
}

@Composable
private fun VerdictBadge(verdict: Verdict) = VerdictLabel(verdict)

@Composable
private fun FolderPrompt(onPick: () -> Unit) {
    EmptyState(
        icon = Icons.Rounded.FolderOpen,
        title = stringResource(R.string.library_prompt_title),
        message = stringResource(R.string.library_prompt_message),
        modifier = Modifier.fillMaxSize(),
        action = { ExpressiveButton(stringResource(R.string.library_choose_folder), onPick) },
    )
}

@Composable
private fun Message(text: String) {
    EmptyState(icon = Icons.Rounded.MusicNote, title = stringResource(R.string.library_empty_title), message = text, modifier = Modifier.fillMaxSize())
}

