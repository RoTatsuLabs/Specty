package com.rotatsulabs.specty.ui.screens

import com.rotatsulabs.specty.ui.KitFromMaterial
import com.rotatsulabs.specty.kit.MenuItem
import com.rotatsulabs.specty.kit.Menu
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import com.rotatsulabs.specty.kit.MenuDivider
import com.rotatsulabs.specty.ui.toShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import android.net.Uri
import com.rotatsulabs.specty.ui.design.CoverSource
import com.rotatsulabs.specty.ui.design.Corners
import com.rotatsulabs.specty.ui.design.coverTarget
import com.rotatsulabs.specty.ui.design.SpectyShapes
import com.rotatsulabs.specty.ui.design.components.ExpressiveTopBar
import com.rotatsulabs.specty.ui.design.components.MorphSurface
import com.rotatsulabs.specty.ui.design.components.groupCorners
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import com.rotatsulabs.specty.audio.AlbumPattern
import com.rotatsulabs.specty.data.ResultCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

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
private fun LibraryCollection<Track>.trackCount(): String = pluralStringResource(R.plurals.library_tracks, items.size, items.size)

/** "1 album  ·  12 tracks", the album count left out when no track names one. */
@Composable
private fun LibraryCollection<Track>.artistCounts(): String {
    val albums = remember(this) { Browse.albums(items, TagFields).count { it.key != null } }
    val tracks = trackCount()
    return if (albums > 0) pluralStringResource(R.plurals.library_albums, albums, albums) + "  ·  " + tracks else tracks
}

/** Reports where the element sits in the window, which is what a page grows out of. */
private fun Modifier.reportBounds(onBounds: (androidx.compose.ui.geometry.Rect) -> Unit): Modifier =
    this.then(Modifier.onGloballyPositioned { onBounds(it.boundsInRoot()) })

/** The cover of a collection, or its initial on a tone picked from the name, so two without art still look apart. */
@Composable
private fun CollectionArt(
    collection: LibraryCollection<Track>,
    shape: Shape,
    sizePx: Int,
    initial: TextStyle,
    modifier: Modifier = Modifier,
    uri: Uri = collection.items.first().uri,
) {
    val scheme = MaterialTheme.colorScheme
    val tones = listOf(
        scheme.primaryContainer to scheme.onPrimaryContainer,
        scheme.secondaryContainer to scheme.onSecondaryContainer,
        scheme.tertiaryContainer to scheme.onTertiaryContainer,
    )
    val (container, content) = tones[Math.floorMod(collection.id.hashCode(), tones.size)]
    CoverImage(uri = uri, shape = shape, modifier = modifier, sizePx = sizePx) {
        Box(Modifier.fillMaxSize().clip(shape).background(container), contentAlignment = Alignment.Center) {
            val name = collection.key
            if (name == null) {
                Icon(if (collection.kind == BrowseKind.Artists) Icons.Rounded.Person else Icons.Rounded.Album, null, Modifier.fillMaxSize(0.4f), tint = content)
            } else {
                Text(String(Character.toChars(name.codePointAt(0))).uppercase(), style = initial, color = content)
            }
        }
    }
}

/**
 * Where a collection stands, as small as it can be said: how many tracks need a look, else a tick once all are checked,
 * else how far checking got. Nothing before the first track is checked.
 */
@Composable
private fun CheckState(verdicts: List<Verdict?>, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val checked = verdicts.count { it != null }
    if (checked == 0) return
    val problems = verdicts.count { ResultFilter.of(it) == ResultFilter.NeedsLook }
    val (container, content) = when {
        problems > 0 -> scheme.errorContainer to scheme.onErrorContainer
        checked == verdicts.size -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        else -> scheme.surfaceContainerHighest to scheme.onSurface
    }
    val label = when {
        problems > 0 -> stringResource(R.string.filter_needs_look) + ": $problems"
        else -> stringResource(R.string.library_checked_of, checked, verdicts.size)
    }
    Surface(modifier.semantics(mergeDescendants = true) { contentDescription = label }, shape = CircleShape, color = container, contentColor = content) {
        Row(
            Modifier.heightIn(min = 26.dp).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            when {
                problems > 0 -> {
                    Icon(Icons.Rounded.PriorityHigh, null, Modifier.size(16.dp))
                    Text("$problems", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(end = 4.dp))
                }
                checked == verdicts.size -> Icon(Icons.Rounded.Check, null, Modifier.padding(horizontal = 1.dp).size(16.dp))
                else -> Text("$checked/${verdicts.size}", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 4.dp))
            }
        }
    }
}

/** An album in a grid: the cover carries it, with the name under it and no box around the pair. */
@Composable
internal fun AlbumCard(
    c: LibraryCollection<Track>,
    verdicts: List<Verdict?>,
    onClick: (androidx.compose.ui.geometry.Rect?, CoverSource?) -> Unit,
    modifier: Modifier = Modifier,
    flight: CoverFlight? = null,
    /** False on an artist's page, where the name would only repeat. */
    showArtist: Boolean = true,
) {
    val style = com.rotatsulabs.specty.ui.LocalRowStyle.current
    val spec = com.rotatsulabs.specty.ui.heroCoverSpec(style)
    var coverBounds by remember { mutableStateOf<Rect?>(null) }
    var bounds by remember { mutableStateOf<Rect?>(null) }
    val scheme = MaterialTheme.colorScheme
    MorphSurface(
        modifier.reportBounds { bounds = it }, corners = Corners(24.dp), color = Color.Transparent,
        contentColor = scheme.onSurface,
        onClick = { onClick(bounds, CoverSource(coverBounds, spec, 360, c.items.first().uri)) },
    ) {
        Column(Modifier.fillMaxWidth().padding(6.dp)) {
            val uri = c.items.first().uri
            Box {
                CollectionArt(
                    c, spec.toShape(), 360, MaterialTheme.typography.displayMedium,
                    Modifier.fillMaxWidth().aspectRatio(1f).reportBounds { coverBounds = it }
                        .graphicsLayer { alpha = if (flight?.hides(uri) == true) 0f else 1f },
                )
                CheckState(verdicts, Modifier.align(Alignment.BottomEnd).padding(8.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text(c.title(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val who = if (c.various) stringResource(R.string.album_various) else c.artist
            Text(
                who?.takeIf { showArtist } ?: c.trackCount(),
                style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = scheme.onSurfaceVariant,
            )
        }
    }
}

/** An artist as one row of a connected list: a round picture, the name and what the library holds by them. */
@Composable
internal fun ArtistRow(
    c: LibraryCollection<Track>,
    verdicts: List<Verdict?>,
    corners: Corners,
    onClick: (androidx.compose.ui.geometry.Rect?, CoverSource?) -> Unit,
    modifier: Modifier = Modifier,
    flight: CoverFlight? = null,
) {
    var coverBounds by remember { mutableStateOf<Rect?>(null) }
    var bounds by remember { mutableStateOf<Rect?>(null) }
    val scheme = MaterialTheme.colorScheme
    MorphSurface(
        modifier.fillMaxWidth().reportBounds { bounds = it }, corners = corners, color = scheme.surfaceContainerLow,
        onClick = { onClick(bounds, CoverSource(coverBounds, com.rotatsulabs.specty.ui.design.CoverSpec.Circle, 192, c.items.first().uri)) },
    ) {
        Row(
            Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val uri = c.items.first().uri
            CollectionArt(
                c, CircleShape, 192, MaterialTheme.typography.headlineSmall,
                Modifier.size(64.dp).reportBounds { coverBounds = it }
                    .graphicsLayer { alpha = if (flight?.hides(uri) == true) 0f else 1f },
            )
            Column(Modifier.weight(1f)) {
                Text(c.title(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(c.artistCounts(), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            CheckState(verdicts)
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = scheme.onSurfaceVariant)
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
 * The page of one album or artist: the cover large in the middle with the name under it, the results once there are
 * any, an artist's albums side by side, then the tracks as one segmented group.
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
    val context = LocalContext.current
    // Read off the saved results, so it only speaks once enough of the album has been checked.
    val pattern by produceState<AlbumPattern.Found?>(null, collection, verdicts, keyFor) {
        value = if (collection.kind != BrowseKind.Albums) null else withContext(Dispatchers.IO) {
            val cache = ResultCache.get(context)
            val cutoffs = collection.items.flatMap { track ->
                val result = cache.load(keyFor(track), track.uri)
                if (result == null || result.info.isLossy) emptyList() else listOf(result.authenticity.cutoffHz)
            }
            AlbumPattern.find(cutoffs)
        }
    }
    // One format for the whole page is said once at the top instead of on every row.
    val format = remember(collection) { collection.items.map { it.extension }.distinct().singleOrNull()?.takeIf { it.isNotEmpty() } }
    val listState = rememberLazyListState()
    // The title joins the top bar once the hero has scrolled away, so it is never shown twice.
    val scrolled by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
    val scheme = MaterialTheme.colorScheme
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(Modifier.widthIn(max = 760.dp).fillMaxSize(), state = listState) {
            item(key = "hero") {
                CollectionHero(collection, format, onOpenCollection, heroFlight)
            }
            // Nothing to report until a track has a result.
            if (summary.any { it.first != ResultFilter.Unchecked }) item(key = "summary") { Summary(summary) }
            pattern?.let { found -> item(key = "pattern") { PatternNote(found) } }
            if (albums.isNotEmpty()) {
                item(key = "albumsHeader") { PageHeader(stringResource(R.string.browse_albums)) }
                item(key = "albums") {
                    LazyRow(contentPadding = PaddingValues(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(albums, key = { it.id }) { a ->
                            AlbumCard(
                                c = a, verdicts = a.items.map { verdicts[keyFor(it)] },
                                onClick = { _, _ -> onOpenCollection(a.id) },
                                modifier = Modifier.width(156.dp),
                                showArtist = false,
                            )
                        }
                    }
                }
            }
            item(key = "tracksHeader") {
                TracksBar(
                    sort = sort, ascending = ascending,
                    onSort = { sortName = it.name }, onToggleOrder = { ascending = !ascending },
                )
            }
            items(tracks.size, key = { "t" + tracks[it].uri }) { i ->
                val t = tracks[i]
                Box(Modifier.padding(horizontal = 16.dp, vertical = 1.dp)) {
                    PageTrackRow(
                        track = t, number = i + 1, verdict = verdicts[keyFor(t)], thumb = artistPage, flight = flight,
                        format = t.extension.takeIf { format == null && it.isNotEmpty() },
                        corners = groupCorners(i, tracks.size),
                        onOpen = { bounds, cover -> onOpenTrack(t, bounds, cover) },
                    )
                }
            }
            item(key = "bottom") { Spacer(Modifier.navigationBarsPadding().height(if (dockVisible) 148.dp else 40.dp)) }
        }
        Box(Modifier.fillMaxWidth().background(if (scrolled) scheme.surface.copy(alpha = 0.95f) else Color.Transparent)) {
            ExpressiveTopBar(title = if (scrolled) collection.title() else "", onBack = onBack)
        }
    }
}

/**
 * The head of the page: the cover large and centred, the name under it, then what the page holds. An album names its
 * artist on a pill that opens the artist's page.
 */
@Composable
private fun CollectionHero(
    collection: LibraryCollection<Track>,
    format: String?,
    onOpenCollection: (String) -> Unit,
    heroFlight: CoverFlight?,
) {
    val scheme = MaterialTheme.colorScheme
    val artistPage = collection.kind == BrowseKind.Artists
    val spec = if (artistPage) {
        com.rotatsulabs.specty.ui.design.CoverSpec.Circle
    } else {
        com.rotatsulabs.specty.ui.heroCoverSpec(com.rotatsulabs.specty.ui.LocalRowStyle.current)
    }
    // The picture that was tapped, when it is one of this page's; the list sorts tracks its own way.
    val tapped = heroFlight?.uri
    val lead = tapped?.takeIf { uri -> collection.items.any { it.uri == uri } } ?: collection.items.first().uri
    // A short screen (a phone on its side) keeps room for the name and the tracks.
    val window = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.height
    val short = with(androidx.compose.ui.platform.LocalDensity.current) { window.toDp() } < 500.dp
    // The text waits for the cover to land, then fades in under it.
    val settled by animateFloatAsState(
        if (heroFlight?.pending(lead) == true) 0f else 1f,
        androidx.compose.animation.core.tween(260), label = "heroText",
    )
    Column(
        Modifier.fillMaxWidth().coverWash(lead, settled, scheme.surface).statusBarsPadding().padding(top = 64.dp, start = 24.dp, end = 24.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CollectionArt(
            collection, spec.toShape(), 768, MaterialTheme.typography.displayLarge,
            Modifier.size(if (short) 132.dp else if (artistPage) 176.dp else 232.dp).coverTarget(heroFlight, lead, spec, 768),
            uri = lead,
        )
        Column(
            Modifier.padding(top = 20.dp).graphicsLayer { alpha = settled },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                collection.title(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center, maxLines = 3, overflow = TextOverflow.Ellipsis,
            )
            val artist = collection.artist
            if (!artistPage && artist != null) {
                MorphSurface(
                    corners = SpectyShapes.Pill, color = scheme.secondaryContainer,
                    onClick = { onOpenCollection(Browse.id(BrowseKind.Artists, artist)) },
                ) {
                    Text(
                        artist, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    )
                }
            } else if (!artistPage && collection.various) {
                Text(stringResource(R.string.album_various), style = MaterialTheme.typography.titleMedium, color = scheme.onSurfaceVariant)
            }
            val counts = if (artistPage) collection.artistCounts() else collection.trackCount()
            val seconds = collection.items.sumOf { it.durationMs } / 1000.0
            Text(
                listOfNotNull(counts, seconds.takeIf { it > 0 }?.let { Fmt.duration(it) }, format).joinToString("  ·  "),
                style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * The cover's colours washed across the top of its page. The picture is shrunk to a few pixels and stretched back, so
 * only soft areas of colour remain, fading into [surface].
 */
@Composable
private fun Modifier.coverWash(uri: Uri, strength: Float, surface: Color): Modifier {
    val context = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val wash by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, uri) {
        val art = com.rotatsulabs.specty.data.CoverArt.load(context, uri, 180)
        value = art?.let {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                val half = android.graphics.Bitmap.createScaledBitmap(it, 48, 48, true)
                android.graphics.Bitmap.createScaledBitmap(half, 12, 12, true).asImageBitmap()
            }
        }
    }
    val image = wash ?: return this
    return clipToBounds().drawBehind {
        val side = maxOf(size.width, size.height).toInt()
        drawImage(
            image,
            dstOffset = androidx.compose.ui.unit.IntOffset((size.width.toInt() - side) / 2, (size.height.toInt() - side) / 2),
            dstSize = androidx.compose.ui.unit.IntSize(side, side),
            alpha = 0.4f * strength,
            filterQuality = androidx.compose.ui.graphics.FilterQuality.High,
        )
        drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(0.25f to Color.Transparent, 1f to surface))
    }
}

/** The page's tracks as one bar with a chip per result, so a mostly clean album reads at a glance. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Summary(summary: List<Pair<ResultFilter, Int>>) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ResultBar(summary)
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) { summary.forEach { (kind, n) -> ResultChip(kind, n) } }
    }
}

@Composable
private fun ResultBar(summary: List<Pair<ResultFilter, Int>>) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape)) {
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

/** What the album's tracks have in common that one track cannot show. */
@Composable
private fun PatternNote(found: AlbumPattern.Found) {
    val kHz = String.format(Locale.US, "%.1f", found.cutoffHz / 1000.0)
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Text(
            stringResource(R.string.album_pattern, found.matching, found.checked, kHz),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(16.dp),
        )
    }
}

/** A track in the group: its number (or, on an artist page, its cover), the title and result, and the length. */
@Composable
private fun PageTrackRow(
    track: Track,
    number: Int,
    verdict: Verdict?,
    thumb: Boolean,
    flight: CoverFlight?,
    format: String?,
    corners: Corners,
    onOpen: (Rect?, CoverSource?) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    var bounds by remember { mutableStateOf<Rect?>(null) }
    var coverBounds by remember { mutableStateOf<Rect?>(null) }
    val style = com.rotatsulabs.specty.ui.LocalRowStyle.current
    MorphSurface(
        Modifier.fillMaxWidth().onGloballyPositioned { bounds = it.boundsInRoot() },
        corners = corners, color = scheme.surfaceContainerLow,
        onClick = { onOpen(bounds, if (thumb) CoverSource(coverBounds, com.rotatsulabs.specty.ui.rowCoverSpec(style), 156) else null) },
    ) {
        Row(
            Modifier.heightIn(min = if (style.compact) 52.dp else 64.dp).padding(vertical = 8.dp, horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (thumb) {
                CoverImage(uri = track.uri, shape = style.coverShape.toShape(),
                    modifier = Modifier.size(if (style.compact) 40.dp else 48.dp).onGloballyPositioned { coverBounds = it.boundsInRoot() }
                        .graphicsLayer { alpha = if (flight?.hides(track.uri) == true) 0f else 1f },
                    sizePx = 156,
                ) {
                    Surface(Modifier.fillMaxSize(), color = scheme.tertiaryContainer) {}
                }
                Spacer(Modifier.width(14.dp))
            } else {
                Text(
                    number.toString(), style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"), color = scheme.primary,
                    textAlign = TextAlign.Center, modifier = Modifier.width(28.dp),
                )
                Spacer(Modifier.width(10.dp))
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(track.title.withoutExplicitMark(), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val detail = listOfNotNull(
                    track.album?.trim()?.takeIf { thumb && it.isNotEmpty() },
                    format?.takeIf { style.showFormat },
                ).joinToString("  ·  ")
                val result = verdict?.takeIf { style.showResult }
                if (result != null || detail.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (result != null) VerdictLabel(result)
                        if (detail.isNotEmpty()) {
                            Text(
                                detail, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            Text(
                Fmt.duration(track.durationMs / 1000.0),
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"), color = scheme.onSurfaceVariant,
            )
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

/** The "Tracks" heading with its own sort on one button, so a page can be ordered without touching the library's order. */
@Composable
private fun TracksBar(sort: SortField, ascending: Boolean, onSort: (SortField) -> Unit, onToggleOrder: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var covered by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.browse_tracks), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        Box {
            MorphSurface(
                Modifier.graphicsLayer { alpha = if (covered) 0f else 1f },
                corners = SpectyShapes.Pill, color = scheme.surfaceContainerHigh, onClick = { menu = true },
            ) {
                Row(
                    Modifier.heightIn(min = 40.dp).padding(start = 16.dp, end = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(stringResource(sort.labelRes()), style = MaterialTheme.typography.labelLarge)
                    Icon(
                        if (ascending) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        stringResource(if (ascending) R.string.library_ascending else R.string.library_descending),
                        Modifier.size(18.dp),
                    )
                }
            }
            KitFromMaterial {
                Menu(expanded = menu, onDismiss = { menu = false }, onCover = { covered = it }) {
                    PAGE_SORTS.forEach { key ->
                        MenuItem(stringResource(key.labelRes()), key == sort, { menu = false; onSort(key) })
                    }
                    MenuDivider()
                    MenuItem(
                        stringResource(if (ascending) R.string.library_ascending else R.string.library_descending), null, onToggleOrder,
                        icon = if (ascending) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    )
                }
            }
        }
    }
}

@Composable
private fun PageHeader(text: String) {
    Text(
        text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 24.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
    )
}
