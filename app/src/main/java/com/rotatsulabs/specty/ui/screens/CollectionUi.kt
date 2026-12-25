package com.rotatsulabs.specty.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextAlign
import com.rotatsulabs.specty.ui.components.withoutExplicitMark
import com.rotatsulabs.specty.ui.design.components.VerdictLabel
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.rotatsulabs.specty.ui.toShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rotatsulabs.specty.R
import com.rotatsulabs.specty.audio.Verdict
import com.rotatsulabs.specty.data.Track
import com.rotatsulabs.specty.ui.components.CoverImage
import com.rotatsulabs.specty.ui.components.Fmt
import com.rotatsulabs.specty.ui.design.CoverFlight
import com.rotatsulabs.specty.ui.design.CoverSource
import com.rotatsulabs.specty.ui.design.Corners
import com.rotatsulabs.specty.ui.design.coverTarget
import com.rotatsulabs.specty.ui.design.SpectyShapes
import com.rotatsulabs.specty.ui.design.components.ExpressiveIconButton
import com.rotatsulabs.specty.ui.design.components.ExpressiveMenuItem
import com.rotatsulabs.specty.ui.theme.Motion
import com.rotatsulabs.specty.ui.design.components.ExpressiveTopBar
import com.rotatsulabs.specty.ui.design.components.MorphSurface

/** Only the tags matter on a page; the other fields are never read there. */
internal val TagFields = TrackFields<Track>(
    title = { it.title }, artist = { it.artist }, album = { it.album }, durationMs = { it.durationMs },
    sizeBytes = { it.sizeBytes }, modifiedSec = { it.modifiedSec }, format = { it.extension }, resultRank = { 0 },
)

/** Looks a page's collection up again from the library, so it follows rescans and never holds stale tracks. */
internal fun findCollection(tracks: List<Track>, id: String): LibraryCollection<Track>? {
    val kind = BrowseKind.entries.firstOrNull { id.startsWith(it.name + ":") } ?: return null
    val all = if (kind == BrowseKind.Artists) Browse.artists(tracks, TagFields) else Browse.albums(tracks, TagFields)
    return Browse.find(all, id)
}

@Composable
private fun LibraryCollection<Track>.title(): String = key ?: stringResource(
    if (kind == BrowseKind.Artists) R.string.group_unknown_artist else R.string.group_unknown_album,
)

@Composable
private fun LibraryCollection<Track>.subtitle(): String {
    val tracks = pluralStringResource(R.plurals.library_tracks, items.size, items.size)
    return if (kind == BrowseKind.Artists) {
        val albums = Browse.albums(items, TagFields).count { it.key != null }
        if (albums > 0) pluralStringResource(R.plurals.library_albums, albums, albums) + "  ·  " + tracks else tracks
    } else {
        val who = if (various) stringResource(R.string.album_various) else artist
        listOfNotNull(who, tracks).joinToString("  ·  ")
    }
}

@Composable
private fun CollectionCover(
    c: LibraryCollection<Track>, size: Modifier, sizePx: Int,
    flight: CoverFlight? = null, onBounds: (androidx.compose.ui.geometry.Rect) -> Unit = {},
) {
    val style = com.rotatsulabs.specty.ui.LocalRowStyle.current
    // The same shape as a track's cover, chosen once in Settings, so a track, an album and an artist always match.
    val shape = style.coverShape.toShape()
    val uri = c.items.first().uri
    CoverImage(
        uri = uri, shape = shape,
        modifier = size.reportBounds(onBounds).graphicsLayer { alpha = if (flight?.hides(uri) == true) 0f else 1f },
        sizePx = sizePx,
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.tertiaryContainer, contentColor = MaterialTheme.colorScheme.onTertiaryContainer) {
            Box(contentAlignment = Alignment.Center) {
                Icon(if (c.kind == BrowseKind.Artists) Icons.Rounded.Person else Icons.Rounded.Album, contentDescription = null, modifier = Modifier.size(28.dp))
            }
        }
    }
}

/** Reports where the element sits in the window, which is what a page grows out of. */
private fun Modifier.reportBounds(onBounds: (androidx.compose.ui.geometry.Rect) -> Unit): Modifier =
    this.then(Modifier.onGloballyPositioned { onBounds(it.boundsInRoot()) })

/** An album or an artist in the library's grid: the cover, the name and how many of its tracks have a result. */
@Composable
internal fun CollectionCard(
    c: LibraryCollection<Track>,
    checked: Int,
    onClick: (androidx.compose.ui.geometry.Rect?, CoverSource?) -> Unit,
    modifier: Modifier = Modifier,
    flight: CoverFlight? = null,
) {
    val style = com.rotatsulabs.specty.ui.LocalRowStyle.current
    val artist = c.kind == BrowseKind.Artists
    // Artists stand apart from albums as cookies, unless circles were chosen for every cover.
    val coverShape = when {
        style.coverShape == com.rotatsulabs.specty.ui.CoverShape.Circle -> com.rotatsulabs.specty.ui.CoverShape.Circle
        artist -> com.rotatsulabs.specty.ui.CoverShape.Cookie
        else -> style.coverShape
    }
    val rounded = coverShape == com.rotatsulabs.specty.ui.CoverShape.Rounded
    val shape = if (rounded) RoundedCornerShape(20.dp) else coverShape.toShape()
    val spec = if (rounded) {
        com.rotatsulabs.specty.ui.design.CoverSpec.rounded(20f)
    } else {
        com.rotatsulabs.specty.ui.rowCoverSpec(style.copy(coverShape = coverShape))
    }
    var coverBounds by remember { mutableStateOf<Rect?>(null) }
    var bounds by remember { mutableStateOf<Rect?>(null) }
    val scheme = MaterialTheme.colorScheme
    val align = if (artist) Alignment.CenterHorizontally else Alignment.Start
    MorphSurface(
        modifier.reportBounds { bounds = it }, corners = Corners(28.dp), color = scheme.surfaceContainerLow,
        onClick = { onClick(bounds, CoverSource(coverBounds, spec, 360)) },
    ) {
        Column(Modifier.fillMaxWidth().padding(10.dp), horizontalAlignment = align) {
            val uri = c.items.first().uri
            CoverImage(
                uri = uri, shape = shape,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f).reportBounds { coverBounds = it }
                    .graphicsLayer { alpha = if (flight?.hides(uri) == true) 0f else 1f },
                sizePx = 360,
            ) {
                Surface(Modifier.fillMaxSize(), color = scheme.tertiaryContainer, contentColor = scheme.onTertiaryContainer) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(if (artist) Icons.Rounded.Person else Icons.Rounded.Album, contentDescription = null, modifier = Modifier.size(48.dp))
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                c.title(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                minLines = if (artist) 1 else 2, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Text(
                c.subtitle(), style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = scheme.onSurfaceVariant,
            )
            if (!artist) {
                Spacer(Modifier.height(8.dp))
                CheckedBar(checked, c.items.size)
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(R.string.library_checked_of, checked, c.items.size),
                    style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** How far through checking a set of tracks is. */
@Composable
internal fun CheckedBar(checked: Int, total: Int) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(scheme.surfaceContainerHighest)) {
        if (checked > 0 && total > 0) {
            Box(Modifier.fillMaxWidth(checked / total.toFloat()).fillMaxHeight().clip(CircleShape).background(scheme.primary))
        }
    }
}

/** What a page sorts its tracks by: the library's fields without Album, which is the same for every track on a page. */
private val PAGE_SORTS = SortField.entries - SortField.Album

internal fun pageFields(verdicts: Map<String, Verdict>, keyFor: (Track) -> String) = TrackFields<Track>(
    title = { it.title }, artist = { it.artist }, album = { it.album }, durationMs = { it.durationMs },
    sizeBytes = { it.sizeBytes }, modifiedSec = { it.modifiedSec }, format = { it.extension },
    resultRank = { ResultFilter.ORDER.indexOf(ResultFilter.of(verdicts[keyFor(it)])) },
)

/**
 * The page of one album or artist, laid out like a store page. An artist opens on a full-width cover that fades into
 * the background with the name over it; an album opens on a centred cover with its title and artist under it. Both
 * then show how the tracks measured, and the tracks themselves in a flat list with thin dividers.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CollectionScreen(
    collection: LibraryCollection<Track>,
    verdicts: Map<String, Verdict>,
    keyFor: (Track) -> String,
    onBack: () -> Unit,
    onOpenTrack: (Track, Rect?, CoverSource?) -> Unit,
    onOpenCollection: (String) -> Unit,
    dockVisible: Boolean,
    flight: CoverFlight?,
    modifier: Modifier = Modifier,
    /** Carries the tapped cover from the library into this page's cover. */
    heroFlight: CoverFlight? = null,
) {
    val artistPage = collection.kind == BrowseKind.Artists
    val albums = remember(collection) {
        if (artistPage) Browse.albums(collection.items, TagFields).filter { it.key != null } else emptyList()
    }
    var sortName by rememberSaveable(collection.id) { mutableStateOf(SortField.Title.name) }
    var ascending by rememberSaveable(collection.id) { mutableStateOf(true) }
    val sort = SortField.entries.firstOrNull { it.name == sortName } ?: SortField.Title
    val fields = remember(verdicts, keyFor) { pageFields(verdicts, keyFor) }
    val tracks = remember(collection, sort, ascending, fields) { LibraryOrder.sort(collection.items, sort, ascending, fields) }
    val summary = remember(collection, verdicts, keyFor) { ResultFilter.summary(collection.items.map { verdicts[keyFor(it)] }) }
    val listState = rememberLazyListState()
    // The title joins the top bar once the hero has scrolled away, so it is never shown twice.
    val scrolled by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
    val scheme = MaterialTheme.colorScheme
    Box(modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize(), state = listState) {
            item(key = "hero") {
                CollectionHero(collection, onOpenCollection, heroFlight)
            }
            item(key = "summary") { Summary(summary) }
            if (albums.isNotEmpty()) {
                item(key = "albumsHeader") { PageHeader(stringResource(R.string.browse_albums)) }
                items(albums, key = { it.id }) { a -> AlbumCard(a, { onOpenCollection(a.id) }) }
            }
            item(key = "tracksHeader") {
                TracksBar(
                    sort = sort, ascending = ascending,
                    onSort = { sortName = it.name }, onToggleOrder = { ascending = !ascending },
                )
            }
            items(tracks.size, key = { "t" + tracks[it].uri }) { i ->
                val t = tracks[i]
                Column(Modifier.padding(horizontal = 12.dp)) {
                    PageTrackRow(
                        track = t, number = i + 1, verdict = verdicts[keyFor(t)], thumb = artistPage, flight = flight,
                        onOpen = { bounds, cover -> onOpenTrack(t, bounds, cover) },
                    )
                    if (i < tracks.size - 1) {
                        HorizontalDivider(Modifier.padding(start = if (artistPage) 72.dp else 44.dp, end = 4.dp), color = scheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }
            item(key = "bottom") { Spacer(Modifier.navigationBarsPadding().height(if (dockVisible) 130.dp else 40.dp)) }
        }
        Box(Modifier.fillMaxWidth().background(if (scrolled) scheme.surface.copy(alpha = 0.95f) else androidx.compose.ui.graphics.Color.Transparent)) {
            ExpressiveTopBar(title = if (scrolled) collection.title() else "", onBack = onBack)
        }
    }
}

/** What the page holds: "1 album  ·  10 tracks  ·  38:12", the album count only on an artist page. */
@Composable
private fun LibraryCollection<Track>.stats(): String {
    val parts = ArrayList<String>()
    if (kind == BrowseKind.Artists) {
        val n = Browse.albums(items, TagFields).count { it.key != null }
        if (n > 0) parts += pluralStringResource(R.plurals.library_albums, n, n)
    }
    parts += pluralStringResource(R.plurals.library_tracks, items.size, items.size)
    val seconds = items.sumOf { it.durationMs } / 1000.0
    if (seconds > 0) parts += Fmt.duration(seconds)
    return parts.joinToString("  ·  ")
}

/**
 * The head of the page, laid out like a Result: the cover in the chosen shape with the name, the artist and what the
 * page holds beside it. An album also names its artist in plain text, which opens the artist's page.
 */
@Composable
private fun CollectionHero(collection: LibraryCollection<Track>, onOpenCollection: (String) -> Unit, heroFlight: CoverFlight?) {
    val scheme = MaterialTheme.colorScheme
    val artistPage = collection.kind == BrowseKind.Artists
    val spec = com.rotatsulabs.specty.ui.heroCoverSpec(com.rotatsulabs.specty.ui.LocalRowStyle.current)
    val lead = collection.items.first().uri
    // The text waits for the cover to land, then fades in beside it.
    val settled by androidx.compose.animation.core.animateFloatAsState(
        if (heroFlight?.pending(lead) == true) 0f else 1f,
        androidx.compose.animation.core.tween(260), label = "heroText",
    )
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 64.dp, start = 20.dp, end = 20.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(128.dp)) {
                CoverImage(
                    uri = lead, shape = spec.toShape(),
                    modifier = Modifier.fillMaxSize().coverTarget(heroFlight, lead, spec, 768), sizePx = 768,
                ) {
                    Surface(Modifier.fillMaxSize(), color = scheme.tertiaryContainer, contentColor = scheme.onTertiaryContainer) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(if (artistPage) Icons.Rounded.Person else Icons.Rounded.Album, null, Modifier.size(48.dp))
                        }
                    }
                }
            }
            Column(Modifier.weight(1f).graphicsLayer { alpha = settled }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(collection.title(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 3, overflow = TextOverflow.Ellipsis)
                val artist = collection.artist
                when {
                    artistPage -> Unit
                    artist != null -> Text(
                        artist, style = MaterialTheme.typography.titleMedium, color = scheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { onOpenCollection(Browse.id(BrowseKind.Artists, artist)) }.padding(vertical = 2.dp),
                    )
                    collection.various -> Text(stringResource(R.string.album_various), style = MaterialTheme.typography.titleMedium, color = scheme.onSurfaceVariant)
                }
                Text(collection.stats(), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
        }
    }
}

/** The page's tracks as one bar with a chip per result, so a mostly clean album reads at a glance. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Summary(summary: List<Pair<ResultFilter, Int>>) {
    if (summary.isEmpty()) return
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ResultBar(summary)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) { summary.forEach { (kind, n) -> ResultChip(kind, n) } }
    }
}

@Composable
private fun ResultBar(summary: List<Pair<ResultFilter, Int>>) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(0.8f).height(8.dp).clip(CircleShape)) {
        summary.forEach { (kind, n) ->
            val color = when (kind) {
                ResultFilter.Lossless, ResultFilter.HiRes, ResultFilter.Atmos -> scheme.tertiary
                ResultFilter.NeedsLook, ResultFilter.LossyFormat -> scheme.error
                else -> scheme.outline
            }
            Box(Modifier.weight(n.toFloat()).fillMaxHeight().background(color))
        }
    }
}

/** One of an artist's albums as a rounded card: cover, name and what is on it. */
@Composable
private fun AlbumCard(c: LibraryCollection<Track>, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    MorphSurface(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        corners = SpectyShapes.Card, color = scheme.surfaceContainer, onClick = onClick,
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            CollectionCover(c, Modifier.size(88.dp), 264)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(c.title(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(c.stats(), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = scheme.onSurfaceVariant)
        }
    }
}

/** A track in the flat list: a number (or, on an artist page, its cover), the title, and its result. */
@Composable
private fun PageTrackRow(
    track: Track,
    number: Int,
    verdict: Verdict?,
    thumb: Boolean,
    flight: CoverFlight?,
    onOpen: (Rect?, CoverSource?) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var bounds by remember { mutableStateOf<Rect?>(null) }
    var coverBounds by remember { mutableStateOf<Rect?>(null) }
    val style = com.rotatsulabs.specty.ui.LocalRowStyle.current
    MorphSurface(
        Modifier.fillMaxWidth().onGloballyPositioned { bounds = it.boundsInRoot() },
        corners = SpectyShapes.Row, color = androidx.compose.ui.graphics.Color.Transparent,
        onClick = { onOpen(bounds, if (thumb) CoverSource(coverBounds, com.rotatsulabs.specty.ui.rowCoverSpec(style), 156) else null) },
    ) {
        Row(Modifier.padding(vertical = if (style.compact) 6.dp else 10.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (thumb) {
                CoverImage(uri = track.uri, shape = style.coverShape.toShape(),
                    modifier = Modifier.size(if (style.compact) 44.dp else 52.dp).onGloballyPositioned { coverBounds = it.boundsInRoot() }
                        .graphicsLayer { alpha = if (flight?.hides(track.uri) == true) 0f else 1f },
                    sizePx = 156,
                ) {
                    Surface(Modifier.fillMaxSize(), color = scheme.tertiaryContainer) {}
                }
                Spacer(Modifier.width(16.dp))
            } else {
                Text(
                    number.toString(), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center, modifier = Modifier.width(28.dp),
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(track.title.withoutExplicitMark(), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val parts = if (thumb) {
                    listOfNotNull(track.album?.trim()?.takeIf { it.isNotEmpty() }, Fmt.duration(track.durationMs / 1000.0))
                } else {
                    listOfNotNull(Fmt.duration(track.durationMs / 1000.0), track.extension.takeIf { style.showFormat && it.isNotEmpty() })
                }
                Text(
                    parts.joinToString("  ·  "), style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            if (verdict != null && style.showResult) {
                Spacer(Modifier.width(8.dp))
                VerdictLabel(verdict)
            }
        }
    }
}

/** One kind of result and how many of the page's tracks have it. Good results use the tertiary colour, ones to check the error colour. */
@Composable
private fun ResultChip(kind: ResultFilter, count: Int) {
    val scheme = MaterialTheme.colorScheme
    val (container, content) = when (kind) {
        ResultFilter.Lossless, ResultFilter.HiRes, ResultFilter.Atmos -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        ResultFilter.NeedsLook, ResultFilter.LossyFormat -> scheme.errorContainer to scheme.onErrorContainer
        else -> scheme.secondaryContainer to scheme.onSecondaryContainer
    }
    Surface(shape = SpectyShapes.Pill.toShape(), color = container, contentColor = content) {
        Text(
            "$count  " + stringResource(kind.labelRes),
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        )
    }
}

/** The "Tracks" heading with its own sort, so a page can be ordered without touching the library's order. */
@Composable
private fun TracksBar(sort: SortField, ascending: Boolean, onSort: (SortField) -> Unit, onToggleOrder: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val rotation by animateFloatAsState(if (ascending) 0f else 180f, Motion.spatial(), label = "pageSortArrow")
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.browse_tracks), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        Box {
            MorphSurface(Modifier.heightIn(min = 36.dp), corners = SpectyShapes.Pill, color = MaterialTheme.colorScheme.secondaryContainer, onClick = { menu = true }) {
                Box(Modifier.heightIn(min = 36.dp).padding(horizontal = 16.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
                    Text(stringResource(sort.labelRes()), style = MaterialTheme.typography.labelLarge)
                }
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = RoundedCornerShape(20.dp)) {
                PAGE_SORTS.forEach { key ->
                    ExpressiveMenuItem(
                        text = { Text(stringResource(key.labelRes()), fontWeight = if (key == sort) FontWeight.Bold else FontWeight.Normal) },
                        checked = key == sort,
                        onClick = { menu = false; onSort(key) },
                    )
                }
            }
        }
        Spacer(Modifier.width(6.dp))
        ExpressiveIconButton(
            Icons.Rounded.KeyboardArrowUp,
            stringResource(if (ascending) R.string.library_ascending else R.string.library_descending),
            onToggleOrder,
            iconModifier = Modifier.rotate(rotation),
        )
    }
}

@Composable
private fun PageHeader(text: String) {
    Text(
        text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 4.dp),
    )
}
