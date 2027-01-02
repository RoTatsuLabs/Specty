package com.rotatsulabs.specty.ui

import androidx.compose.foundation.interaction.collectIsDraggedAsState
import com.rotatsulabs.specty.dev.AppLog
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import com.rotatsulabs.specty.R
import com.rotatsulabs.specty.ui.design.components.SpectyNavigationBar
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.unit.dp
import com.rotatsulabs.specty.ui.components.AnalysisDock
import com.rotatsulabs.specty.ui.components.withoutExplicitMark
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.unit.Dp
import com.rotatsulabs.specty.ui.design.AdaptiveMath
import com.rotatsulabs.specty.ui.design.CenteredPane
import com.rotatsulabs.specty.ui.screens.AboutScreen
import com.rotatsulabs.specty.ui.screens.AnalysisScreen
import com.rotatsulabs.specty.ui.screens.LibraryScreen
import com.rotatsulabs.specty.ui.screens.SettingsScreen
import com.rotatsulabs.specty.ui.design.CoverFlight
import com.rotatsulabs.specty.ui.design.CoverFlightLayer
import com.rotatsulabs.specty.ui.design.BackGesture
import com.rotatsulabs.specty.ui.design.OverlayDepth
import com.rotatsulabs.specty.ui.design.OverlayScreen
import com.rotatsulabs.specty.ui.design.PredictiveBack
import com.rotatsulabs.specty.ui.design.underlay
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import com.rotatsulabs.specty.ui.theme.Motion
import com.rotatsulabs.specty.ui.theme.MotionTokens

@Composable
fun SpectyApp(viewModel: MainViewModel, onPickFile: () -> Unit, onPickFolder: () -> Unit, onPickExcluded: () -> Unit, onPickCompare: () -> Unit, onPickPair: () -> Unit) {
    val analysis by viewModel.analysis.collectAsStateWithLifecycle()
    val library by viewModel.library.collectAsStateWithLifecycle()
    val fftSize by viewModel.fftSize.collectAsStateWithLifecycle()
    val windowFn by viewModel.windowFn.collectAsStateWithLifecycle()
    val appearance by viewModel.appearance.collectAsStateWithLifecycle()
    val verdicts by viewModel.cachedVerdicts.collectAsStateWithLifecycle()
    val batch by viewModel.batch.collectAsStateWithLifecycle()
    val developer by viewModel.developer.collectAsStateWithLifecycle()
    val autoScan by viewModel.autoScan.collectAsStateWithLifecycle()
    val minSeconds by viewModel.minSeconds.collectAsStateWithLifecycle()
    val rowStyle by viewModel.rowStyle.collectAsStateWithLifecycle()
    val haptics by viewModel.haptics.collectAsStateWithLifecycle()
    val chargingOnly by viewModel.chargingOnly.collectAsStateWithLifecycle()
    val pagePose = remember { com.rotatsulabs.specty.ui.design.OverlayPose() }
    val analysisPose = remember { com.rotatsulabs.specty.ui.design.OverlayPose() }
    val navLabels by viewModel.navLabels.collectAsStateWithLifecycle()
    val keepAwake by viewModel.keepAwake.collectAsStateWithLifecycle()
    val logging by viewModel.logging.collectAsStateWithLifecycle()
    val compare by viewModel.compare.collectAsStateWithLifecycle()
    val compareHeld = remember { object { var state: CompareState = CompareState.Idle } }
    if (compare !is CompareState.Idle) compareHeld.state = compare
    val pageFlight = remember { CoverFlight() }
    val flight = remember { CoverFlight() }
    var dockBounds by remember { mutableStateOf<Rect?>(null) }
    // The destinations of the bottom bar: see [Tabs].
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var lastTab by rememberSaveable { mutableIntStateOf(0) }
    // The list the library shows: tracks, albums or artists, kept while search is open.
    var listTab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    val searchFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    // Search is its own tab: the field opens focused, and leaving the tab clears it so the library shows in full again.
    LaunchedEffect(tab) { if (tab != Tabs.SEARCH) lastTab = tab; if (tab <= Tabs.ARTISTS) listTab = tab }
    LaunchedEffect(tab) { if (tab == Tabs.SEARCH) searchFocus.requestFocus() else { focusManager.clearFocus(); query = "" } }
    // Tracks, albums and artists are pages side by side: a tap on the bar scrolls to one, a swipe moves the bar.
    val pager = androidx.compose.foundation.pager.rememberPagerState(initialPage = listTab) { Tabs.ARTISTS + 1 }
    val reducedMotion = com.rotatsulabs.specty.ui.theme.LocalReducedMotion.current
    // While the pages travel to a tab chosen on the bar, the page they happen to be on is not a choice. A scroll cut
    // short by the next one reports it as settled, which used to undo the new tab.
    var scrollingForBar by remember { mutableStateOf(false) }
    LaunchedEffect(listTab) {
        if (pager.settledPage == listTab && !pager.isScrollInProgress) return@LaunchedEffect
        scrollingForBar = true
        if (reducedMotion) {
            pager.scrollToPage(listTab)
        } else {
            // No bounce: the page stops where it is going without passing it.
            pager.animateScrollToPage(listTab, animationSpec = androidx.compose.animation.core.spring(dampingRatio = 1f, stiffness = 380f))
        }
        scrollingForBar = false
    }
    LaunchedEffect(pager) {
        androidx.compose.runtime.snapshotFlow { pager.settledPage }.collect { page ->
            if (page != listTab && !scrollingForBar) {
                listTab = page
                if (tab == Tabs.SEARCH) lastTab = page else tab = page
            }
        }
    }
    // The bar's highlight rides the pager only while a finger moved it. A tap or a slide on the bar has its own
    // animation, which the pages scrolling to catch up must not pull back.
    val pagerDragged by pager.interactionSource.collectIsDraggedAsState()
    var swiping by remember { mutableStateOf(false) }
    LaunchedEffect(pager) {
        androidx.compose.runtime.snapshotFlow { pagerDragged to pager.isScrollInProgress }.collect { (dragged, scrolling) ->
            if (dragged) {
                swiping = true
                scrollingForBar = false
            } else if (!scrolling) {
                swiping = false
            }
        }
    }
    var barHeightPx by remember { mutableIntStateOf(0) }
    var showAbout by rememberSaveable { mutableStateOf(false) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showFolders by rememberSaveable { mutableStateOf(false) }
    var settingsSection by rememberSaveable { mutableStateOf<String?>(null) }
    var showLog by rememberSaveable { mutableStateOf(false) }
    var showLicences by rememberSaveable { mutableStateOf(false) }
    var showExport by rememberSaveable { mutableStateOf(false) }
    // Pages of albums and artists, newest last; an artist page can open one of its albums on top of itself.
    var pagesRaw by rememberSaveable { mutableStateOf("") }
    var viewerView by rememberSaveable { mutableStateOf<Int?>(null) }
    // Hashing every track is not free, so remember each key for as long as the settings it depends on stay put.
    val keyFor = remember(fftSize, windowFn) {
        val memo = HashMap<com.rotatsulabs.specty.data.Track, String>()
        val lookup: (com.rotatsulabs.specty.data.Track) -> String = { track ->
            memo.getOrPut(track) { viewModel.cacheKey(track.uri, track.sizeBytes, track.modifiedSec, fftSize, windowFn) }
        }
        lookup
    }
    val analysisOpen by viewModel.viewing.collectAsStateWithLifecycle()
    val queued by viewModel.queued.collectAsStateWithLifecycle()
    val dockVisible = !analysisOpen && analysis !is AnalysisState.Idle
    // One line per change of screen, so a log shows the way to whatever went wrong.
    val where = "tab=$tab analysis=$analysisOpen(${analysis.javaClass.simpleName}) compare=${compare.javaClass.simpleName} " +
        "settings=$showSettings section=$settingsSection about=$showAbout folders=$showFolders log=$showLog " +
        "licences=$showLicences export=$showExport viewer=$viewerView pages=${pagesRaw.replace('\n', '>')}"
    LaunchedEffect(where) { AppLog.d("Nav") { where } }

    // Keep the last non-idle state around so the screen can animate out with its content intact.
    val held = remember { object { var state: AnalysisState = AnalysisState.Idle } }
    if (analysisOpen) held.state = analysis
    val dockHeld = remember { object { var state: AnalysisState = AnalysisState.Idle } }
    if (dockVisible) dockHeld.state = analysis

    // Drop a stale viewer request if the analysis it belonged to is gone.
    val viewerResult = (held.state as? AnalysisState.Done)?.result
    if (viewerView != null && (viewerResult == null || !analysisOpen)) viewerView = null
    val viewerHeld = remember { object { var view: Int = 0 } }
    viewerView?.let { viewerHeld.view = it }

    // Each screen that covers another follows its own back swipe. Registered bottom to top: the last one enabled wins.
    val depth = remember { OverlayDepth() }
    val analysisBack = remember { BackGesture() }
    // The screen stays on while a file or the library is being analysed, if that is allowed.
    val screen = androidx.compose.ui.platform.LocalView.current
    // A scan waiting for the charger does no work, so it must not hold the screen on.
    val busy = batch.running && batch.note != com.rotatsulabs.specty.batch.ScanNote.Charger || analysis is AnalysisState.Running
    androidx.compose.runtime.SideEffect { screen.keepScreenOn = keepAwake && busy }
    androidx.compose.runtime.DisposableEffect(screen) { onDispose { screen.keepScreenOn = false } }
    val aboutBack = remember { BackGesture() }
    val compareBack = remember { BackGesture() }
    val viewerBack = remember { BackGesture() }
    val logBack = remember { BackGesture() }
    val settingsBack = remember { BackGesture() }
    val foldersBack = remember { BackGesture() }
    val sectionBack = remember { BackGesture() }
    val exportBack = remember { BackGesture() }
    val pageBack = remember { BackGesture() }
    val licencesBack = remember { BackGesture() }
    val pages = pagesRaw.split('\n').filter { it.isNotEmpty() }
    val pageHeld = remember { object { var id: String = "" } }
    pages.lastOrNull()?.let { pageHeld.id = it }
    // Registered first, so every screen above the tabs handles back before this does.
    androidx.activity.compose.BackHandler(enabled = tab != 0) { tab = 0 }
    // Lowest first. A screen opened from another must come after it, so it takes the back swipe first.
    PredictiveBack(pageBack, enabled = pages.isNotEmpty()) { pagesRaw = pages.dropLast(1).joinToString("\n") }
    PredictiveBack(analysisBack, enabled = analysisOpen) { viewModel.closeAnalysis() }
    PredictiveBack(settingsBack, enabled = showSettings) { showSettings = false }
    // Inside settings, back first leaves a category for the list of categories.
    PredictiveBack(sectionBack, enabled = showSettings && settingsSection != null) { settingsSection = null }
    PredictiveBack(aboutBack, enabled = showAbout) { showAbout = false }
    PredictiveBack(logBack, enabled = showLog) { showLog = false }
    PredictiveBack(foldersBack, enabled = showFolders) { showFolders = false }
    PredictiveBack(licencesBack, enabled = showLicences) { showLicences = false }
    PredictiveBack(exportBack, enabled = showExport) { showExport = false }
    PredictiveBack(compareBack, enabled = compare !is CompareState.Idle) { viewModel.closeCompare() }
    PredictiveBack(viewerBack, enabled = viewerView != null) { viewerView = null }

    val openTrack = { track: com.rotatsulabs.specty.data.Track, bounds: Rect?, cover: com.rotatsulabs.specty.ui.design.CoverSource? ->
        // From a list the result always eases in the same way, around the cover that flies when there is one. Only the
        // dock, which has no cover to follow, grows the result out of itself.
        flight.begin(track.uri, cover)
        viewModel.analyze(track.uri)
    }

    // The artist and album named in an analysis open their page when the library holds one. The analysis closes first
    // so the page is what is left on screen.
    // Covers are decoded ahead of the scroll, so a fast fling meets them already in memory instead of a blank.
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    LaunchedEffect(library.tracks) {
        val uris = library.tracks.take(300).map { it.uri }
        com.rotatsulabs.specty.data.CoverArt.prefetch(appContext, uris, 180)
        com.rotatsulabs.specty.data.CoverArt.prefetch(appContext, uris.take(60), 360)
    }
    val pageIds = remember(library.tracks) {
        val tags = com.rotatsulabs.specty.ui.screens.TagFields
        (com.rotatsulabs.specty.ui.screens.Browse.artists(library.tracks, tags) + com.rotatsulabs.specty.ui.screens.Browse.albums(library.tracks, tags))
            .filter { it.key != null }.map { it.id }.toSet()
    }
    val links = com.rotatsulabs.specty.ui.screens.TagLinks(
        canOpen = { kind, name -> com.rotatsulabs.specty.ui.screens.Browse.id(kind, name.trim()) in pageIds },
        onOpen = { kind, name ->
            val id = com.rotatsulabs.specty.ui.screens.Browse.id(kind, name.trim())
            viewModel.closeAnalysis()
            if (pages.lastOrNull() != id) pagesRaw = (pages + id).joinToString("\n")
        },
    )

    val fluid = com.rotatsulabs.specty.kit.LocalFluid.current

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize()) {
            Surface(Modifier.fillMaxSize().underlay(depth), color = MaterialTheme.colorScheme.surface) {
                Box(Modifier.fillMaxSize()) {
                    val barDp = with(LocalDensity.current) { barHeightPx.toDp() }
                    // The tab content runs under the floating bar, so nothing blocks the space around the pills.
                    androidx.compose.runtime.CompositionLocalProvider(com.rotatsulabs.specty.ui.theme.LocalNavBarInset provides barDp) {
                    Box(Modifier.fillMaxSize().consumeWindowInsets(WindowInsets.navigationBars)) {
                        LibraryScreen(
                            state = library,
                            onLoad = viewModel::loadLibrary,
                            onOpen = openTrack,
                            onOpenCollection = { id, bounds, cover ->
                                // With a cover flying in, the page fades in around it instead of stretching out of the row.
                                val first = com.rotatsulabs.specty.ui.screens.findCollection(library.tracks, id)?.items?.firstOrNull()
                                if (first != null) pageFlight.begin(cover?.uri ?: first.uri, cover)
                                pagesRaw = (pages + id).joinToString("\n")
                            },
                            flight = flight,
                            onPickFile = onPickFile,
                            onPickFolder = onPickFolder,
                            onOpenSettings = { settingsSection = null; showSettings = true },
                            dockVisible = dockVisible,
                            searching = tab == Tabs.SEARCH,
                            pager = pager,
                            pageFlight = pageFlight,
                            query = query,
                            verdicts = verdicts,
                            keyFor = keyFor,
                            batch = batch,
                            onScanAll = viewModel::scanLibrary,
                            onCompare = { a, b -> viewModel.compareTracks(a.uri, b.uri) },
                            onCancelScan = viewModel::cancelScan,
                            onDismissScan = viewModel::dismissScanSummary,
                        )
                    }
                    }
                    val navItems = com.rotatsulabs.specty.ui.spectyNavItems()
                    SpectyNavigationBar(
                        navItems, tab, { swiping = false; if (it <= Tabs.ARTISTS && it != listTab) scrollingForBar = true; tab = it }, Modifier.align(Alignment.BottomCenter).onSizeChanged { barHeightPx = it.height },
                        separated = 1,
                        searching = tab == Tabs.SEARCH,
                        query = query,
                        onQuery = { query = it },
                        placeholder = stringResource(R.string.library_search),
                        focusRequester = searchFocus,
                        backTo = lastTab,
                        labels = navLabels,
                        follow = { if (swiping && tab != Tabs.SEARCH) pager.currentPage + pager.currentPageOffsetFraction else null },
                        fluid = fluid,
                    )
                }
            }

            // An album or artist grows out of the row or tile that was tapped, the way a result does from a track.
            OverlayScreen(visible = pages.isNotEmpty(), gesture = pageBack, depth = depth, id = "pages", readout = pagePose) {
                PaneSurface(AdaptiveMath.LIBRARY_MAX.dp) {
                    // Moving between pages (an album to its artist and back) slides the new page in over the old one.
                    androidx.compose.animation.AnimatedContent(
                        targetState = pageHeld.id to pages.size,
                        contentKey = { it.first },
                        transitionSpec = {
                            com.rotatsulabs.specty.kit.Fluid.pages(targetState.second >= initialState.second)
                        },
                        label = "pageSwap",
                    ) { (id, _) ->
                        com.rotatsulabs.specty.ui.screens.findCollection(library.tracks, id)?.let { page ->
                            com.rotatsulabs.specty.ui.screens.CollectionScreen(
                                collection = page,
                                verdicts = verdicts,
                                keyFor = keyFor,
                                onBack = { pagesRaw = pages.dropLast(1).joinToString("\n") },
                                onOpenTrack = openTrack,
                                onOpenCollection = { next -> pagesRaw = (pages + next).joinToString("\n") },
                                dockVisible = dockVisible,
                                flight = flight,
                                heroFlight = pageFlight,
                                modifier = Modifier.background(MaterialTheme.colorScheme.surface),
                            )
                        }
                    }
                }
            }
        }

        // As fluid the dock drips out of the bar by itself; sliding and fading it as well would clip the drop.
        val drips = fluid && !reducedMotion
        AnimatedVisibility(
            visible = dockVisible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = if (drips) EnterTransition.None else slideInVertically(Motion.spatial()) { it } + fadeIn(Motion.effects()) + scaleIn(Motion.spatial(), initialScale = 0.92f),
            exit = if (drips) ExitTransition.None else slideOutVertically(Motion.spatial()) { it } + fadeOut(Motion.effects()) + scaleOut(Motion.spatial(), targetScale = 0.92f),
        ) {
            val out by transition.animateFloat(
                transitionSpec = {
                    if (targetState == EnterExitState.Visible) spring(dampingRatio = 0.75f, stiffness = 160f) else spring(dampingRatio = 1f, stiffness = 250f)
                },
                label = "dockDrip",
            ) { if (it == EnterExitState.Visible) 1f else 0f }
            AnalysisDock(
                state = dockHeld.state,
                onOpen = { flight.clear(); viewModel.openResult() },
                onDismiss = viewModel::closeAnalysis,
                queued = queued,
                fluid = fluid,
                reveal = { if (drips) out else 1f },
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .padding(bottom = with(LocalDensity.current) { barHeightPx.toDp() })
                    .padding(horizontal = 12.dp, vertical = 12.dp)
                    .onGloballyPositioned { dockBounds = it.boundsInRoot() },
            )
        }

        OverlayScreen(visible = analysisOpen, gesture = analysisBack, depth = depth, id = "analysis", readout = analysisPose) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface, contentColor = MaterialTheme.colorScheme.onSurface) {
                Box(Modifier.navigationBarsPadding()) {
                    AnalysisScreen(held.state, onBack = viewModel::closeAnalysis, onFullscreen = { viewerView = it }, onExport = { showExport = true }, onCompare = onPickCompare, flight = flight, links = links, tracks = library.tracks, onCompareWith = { other -> held.state.let { if (it is AnalysisState.Done) viewModel.compareTracks(it.result.uri, other) } })
                }
            }
        }

        CoverFlightLayer(pageFlight, open = pages.isNotEmpty(), currentUri = pageFlight.uri.takeIf { pages.size <= 1 }, pose = pagePose)

        CoverFlightLayer(flight, open = analysisOpen, currentUri = viewerResult?.uri, pose = analysisPose)

        OverlayScreen(visible = showSettings, gesture = settingsBack, depth = depth, id = "settings", backdrop = MaterialTheme.colorScheme.surface) {
            PaneSurface {
                SettingsScreen(
                    appearance = appearance,
                    onThemeMode = viewModel::setThemeMode,
                    onDynamicColor = viewModel::setDynamicColor,
                    onSeed = viewModel::setSeed,
                    onPureBlack = viewModel::setPureBlack,
                    onReduceMotion = viewModel::setReduceMotion,
                    onFluid = viewModel::setFluid,
                    rowStyle = rowStyle,
                    onDensity = viewModel::setDensity,
                    onCoverShape = viewModel::setCoverShape,
                    navLabels = navLabels,
                    onNavLabels = viewModel::setNavLabels,
                    onShowResult = viewModel::setShowResult,
                    onShowFormat = viewModel::setShowFormat,
                    onShowFolder = viewModel::setShowFolder,
                    haptics = haptics,
                    onHaptics = viewModel::setHaptics,
                    keepAwake = keepAwake,
                    onKeepAwake = viewModel::setKeepAwake,
                    autoScan = autoScan,
                    onAutoScan = viewModel::setAutoScan,
                    minSeconds = minSeconds,
                    onMinSeconds = viewModel::setMinSeconds,
                    chargingOnly = chargingOnly,
                    onChargingOnly = viewModel::setChargingOnly,
                    fftSize = fftSize,
                    onFftSize = viewModel::setFftSize,
                    windowFn = windowFn,
                    onWindowFn = viewModel::setWindowFn,
                    savedCount = verdicts.size,
                    previewTracks = library.tracks.take(2),
                    libraryResults = remember(library.tracks, verdicts, keyFor) { library.tracks.map { it to verdicts[keyFor(it)] } },
                    onClearCache = viewModel::clearCache,
                    developer = developer,
                    logging = logging,
                    onLogging = viewModel::setLogging,
                    onOpenLog = { showLog = true },
                    onDeveloperOff = { viewModel.setDeveloper(false); showLog = false },
                    onOpenAbout = { showAbout = true },
                    onOpenFolders = { showFolders = true },
                    section = settingsSection,
                    onSection = { settingsSection = it },
                    sectionBack = sectionBack,
                    onBack = { showSettings = false },
                )
            }
        }

        OverlayScreen(visible = showFolders, gesture = foldersBack, depth = depth, id = "folders", backdrop = MaterialTheme.colorScheme.surface) {
            PaneSurface {
                com.rotatsulabs.specty.ui.screens.FoldersScreen(
                    included = library.folders,
                    excluded = library.excluded,
                    onAddIncluded = onPickFolder,
                    onRemoveIncluded = viewModel::removeFolder,
                    onAddExcluded = onPickExcluded,
                    onRemoveExcluded = viewModel::includeFolder,
                    onBack = { showFolders = false },
                )
            }
        }

        OverlayScreen(visible = showExport, gesture = exportBack, depth = depth, id = "export", backdrop = MaterialTheme.colorScheme.surface) {
            PaneSurface(1200.dp) {
                (held.state as? AnalysisState.Done)?.result?.let { result ->
                    com.rotatsulabs.specty.ui.screens.ExportScreen(result = result, appearance = appearance, onBack = { showExport = false })
                }
            }
        }

        OverlayScreen(visible = showAbout, gesture = aboutBack, depth = depth, id = "about", backdrop = MaterialTheme.colorScheme.surface) {
            PaneSurface {
                AboutScreen(
                    developer = developer,
                    onUnlockDeveloper = { viewModel.setDeveloper(true) },
                    onOpenLicences = { showLicences = true },
                    onBack = { showAbout = false },
                )
            }
        }

        OverlayScreen(visible = showLicences, gesture = licencesBack, depth = depth, id = "licences", backdrop = MaterialTheme.colorScheme.surface) {
            PaneSurface {
                com.rotatsulabs.specty.ui.screens.LicensesScreen(onBack = { showLicences = false })
            }
        }

        OverlayScreen(visible = showLog, gesture = logBack, depth = depth, id = "log", backdrop = MaterialTheme.colorScheme.surface) {
            PaneSurface {
                com.rotatsulabs.specty.ui.screens.DeveloperLogScreen(onBack = { showLog = false })
            }
        }

        OverlayScreen(
            visible = compare !is CompareState.Idle,
            gesture = compareBack,
            depth = depth,
            id = "compare",
        ) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                Box(Modifier.navigationBarsPadding()) {
                    CenteredPane(maxWidth = 900.dp) {
                        com.rotatsulabs.specty.ui.screens.CompareScreen(compareHeld.state, onBack = viewModel::closeCompare)
                    }
                }
            }
        }

        // Leaves quickly: the viewer holds the screen in landscape until it is gone.
        OverlayScreen(
            visible = viewerView != null && viewerResult != null,
            gesture = viewerBack,
            depth = depth,
            id = "viewer",
            exit = tween(220, easing = MotionTokens.EmphasizedAccelerate),
        ) {
            if (viewerResult != null) {
                Surface(Modifier.fillMaxSize(), color = androidx.compose.ui.graphics.Color.Black) {
                    com.rotatsulabs.specty.ui.spectrogram.SpectrogramViewer(
                        spectrogram = viewerResult.spectrogram,
                        title = viewerResult.info.title.withoutExplicitMark(),
                        initialView = viewerHeld.view,
                        onClose = { viewerView = null },
                        cutoffHz = viewerResult.authenticity.cutoffHz,
                    )
                }
            }
        }
    }
}

/** A transparent surface that keeps an overlay screen to a readable column and centres it on wide windows. */
@Composable
private fun PaneSurface(maxWidth: Dp = AdaptiveMath.READABLE.dp, content: @Composable () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = androidx.compose.ui.graphics.Color.Transparent, contentColor = MaterialTheme.colorScheme.onSurface) {
        CenteredPane(maxWidth = maxWidth, content = content)
    }
}
