package com.rotatsulabs.specty.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rotatsulabs.specty.R
import com.rotatsulabs.specty.audio.AnalysisFailure
import com.rotatsulabs.specty.audio.AnalysisResult
import com.rotatsulabs.specty.audio.AnalysisStage
import com.rotatsulabs.specty.audio.AudioAnalyzer
import com.rotatsulabs.specty.audio.AudioInfo
import com.rotatsulabs.specty.audio.AuthenticityReport
import com.rotatsulabs.specty.audio.Failure
import com.rotatsulabs.specty.audio.LimitedAnalysisException
import com.rotatsulabs.specty.audio.MediaProbe
import com.rotatsulabs.specty.audio.Verdict
import com.rotatsulabs.specty.audio.WindowFn
import com.rotatsulabs.specty.batch.BatchScanner
import com.rotatsulabs.specty.data.LibraryFolder
import com.rotatsulabs.specty.data.LibraryFolders
import com.rotatsulabs.specty.data.LibraryRepository
import com.rotatsulabs.specty.data.ResultCache
import com.rotatsulabs.specty.data.Track
import com.rotatsulabs.specty.ui.design.tonal.SeedPalette
import com.rotatsulabs.specty.ui.theme.Appearance
import com.rotatsulabs.specty.ui.theme.ThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import com.rotatsulabs.specty.dev.AppLog
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface AnalysisState {
    data object Idle : AnalysisState
    data class Running(val uri: Uri, val title: String, val stage: AnalysisStage, val progress: Float) : AnalysisState
    data class Done(val result: AnalysisResult, val cached: Boolean = false) : AnalysisState
    /** [failure] is set for problems the app words itself; otherwise [detail] is the system's own message, if any. */
    data class Failed(val title: String, val failure: Failure?, val detail: String?) : AnalysisState
    /** The file was read, but its audio cannot be decoded here, so only what the container shows is reported. */
    data class Limited(val title: String, val info: AudioInfo, val report: AuthenticityReport) : AnalysisState
}

sealed interface CompareState {
    data object Idle : CompareState
    data class Running(val title: String, val stage: AnalysisStage, val progress: Float) : CompareState
    data class Ready(val a: AnalysisResult, val b: AnalysisResult) : CompareState
    data class Failed(val failure: Failure?, val detail: String?) : CompareState
}

data class LibraryState(
    val loaded: Boolean = false,
    val loading: Boolean = false,
    val tracks: List<Track> = emptyList(),
    val error: String? = null,
    /** The folders the library is built from. Empty until the person picks one. */
    val folders: List<LibraryFolder> = emptyList(),
    /** Folders left out of the library, with everything below them. */
    val excluded: List<LibraryFolder> = emptyList(),
)

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val analyzer = AudioAnalyzer(app)
    private val cache = ResultCache.get(app)
    private var lastUri: Uri? = null
    private val prefs = app.getSharedPreferences("specty", Context.MODE_PRIVATE)

    init {
        viewModelScope.launch(Dispatchers.IO) { AudioAnalyzer.sweepStale(app) }
    }

    private val _developer = MutableStateFlow(prefs.getBoolean(AppLog.KEY_DEVELOPER, false))
    val developer: StateFlow<Boolean> = _developer.asStateFlow()
    private val _logging = MutableStateFlow(prefs.getBoolean(AppLog.KEY_DEVELOPER, false) && prefs.getBoolean(AppLog.KEY_LOGGING, true))
    val logging: StateFlow<Boolean> = _logging.asStateFlow()

    fun setDeveloper(enabled: Boolean) {
        _developer.value = enabled
        prefs.edit().putBoolean(AppLog.KEY_DEVELOPER, enabled).apply()
        // Developer mode is opened to look for trouble, so it starts recording at once.
        setLogging(enabled)
    }

    fun setLogging(enabled: Boolean) {
        if (enabled) AppLog.enabled = true
        AppLog.i("Dev") { "Logging ${if (enabled) "on" else "off"}" }
        _logging.value = enabled
        AppLog.enabled = enabled
        prefs.edit().putBoolean(AppLog.KEY_LOGGING, enabled).apply()
        if (enabled) AppLog.session()
    }

    private val _analysis = MutableStateFlow<AnalysisState>(AnalysisState.Idle)
    val analysis: StateFlow<AnalysisState> = _analysis.asStateFlow()

    private val _viewing = MutableStateFlow(false)
    /** True while the full result screen is open; otherwise progress and results live in the dock. */
    val viewing: StateFlow<Boolean> = _viewing.asStateFlow()

    fun openResult() {
        if (_analysis.value.let { it is AnalysisState.Done || it is AnalysisState.Limited }) _viewing.value = true
    }

    private val folderStore = LibraryFolders(app, app.getString(R.string.storage_internal))
    private var libraryJob: Job? = null
    private val _library = MutableStateFlow(LibraryState(folders = folderStore.list(), excluded = folderStore.excluded()))
    val library: StateFlow<LibraryState> = _library.asStateFlow()

    private val _fftSize = MutableStateFlow(prefs.getInt(KEY_FFT, 2048))
    val fftSize: StateFlow<Int> = _fftSize.asStateFlow()

    private val _windowFn = MutableStateFlow(WindowFn.entries.getOrElse(prefs.getInt(KEY_WINDOW, 0)) { WindowFn.Hann })
    val windowFn: StateFlow<WindowFn> = _windowFn.asStateFlow()

    fun setWindowFn(w: WindowFn) {
        _windowFn.value = w
        prefs.edit().putInt(KEY_WINDOW, w.ordinal).apply()
    }

    private val _appearance = MutableStateFlow(
        Appearance(
            mode = ThemeMode.entries.getOrElse(prefs.getInt(KEY_THEME, 0)) { ThemeMode.System },
            dynamicColor = prefs.getBoolean(KEY_DYNAMIC, true),
            pureBlack = prefs.getBoolean(KEY_BLACK, false),
            seed = SeedPalette.entries.getOrElse(prefs.getInt(KEY_SEED, 0)) { SeedPalette.Violet },
            reduceMotion = prefs.getBoolean(KEY_REDUCE, false),
            fluid = prefs.getBoolean(KEY_FLUID, false),
        ),
    )
    val appearance: StateFlow<Appearance> = _appearance.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        _appearance.value = _appearance.value.copy(mode = mode)
        prefs.edit().putInt(KEY_THEME, mode.ordinal).apply()
    }

    fun setDynamicColor(enabled: Boolean) {
        _appearance.value = _appearance.value.copy(dynamicColor = enabled)
        prefs.edit().putBoolean(KEY_DYNAMIC, enabled).apply()
    }

    fun setSeed(seed: SeedPalette) {
        _appearance.value = _appearance.value.copy(seed = seed)
        prefs.edit().putInt(KEY_SEED, seed.ordinal).apply()
    }

    fun setFluid(enabled: Boolean) {
        _appearance.value = _appearance.value.copy(fluid = enabled)
        prefs.edit().putBoolean(KEY_FLUID, enabled).apply()
    }

    fun setReduceMotion(enabled: Boolean) {
        _appearance.value = _appearance.value.copy(reduceMotion = enabled)
        prefs.edit().putBoolean(KEY_REDUCE, enabled).apply()
    }

    private val _autoScan = MutableStateFlow(prefs.getBoolean(KEY_AUTO_SCAN, false))
    /** Scan new and changed tracks each time the library loads. */
    val autoScan: StateFlow<Boolean> = _autoScan.asStateFlow()

    fun setAutoScan(enabled: Boolean) {
        _autoScan.value = enabled
        prefs.edit().putBoolean(KEY_AUTO_SCAN, enabled).apply()
    }

    private val _minSeconds = MutableStateFlow(prefs.getInt(KEY_MIN_SECONDS, 0))
    /** Library scans skip files shorter than this many seconds; 0 keeps everything. */
    val minSeconds: StateFlow<Int> = _minSeconds.asStateFlow()

    fun setMinSeconds(seconds: Int) {
        _minSeconds.value = seconds
        prefs.edit().putInt(KEY_MIN_SECONDS, seconds).apply()
    }

    private val _rowStyle = MutableStateFlow(
        RowStyle(
            density = RowDensity.entries.getOrElse(prefs.getInt(KEY_DENSITY, 0)) { RowDensity.Comfortable },
            coverShape = CoverShape.entries.getOrElse(prefs.getInt(KEY_COVER_SHAPE, 0)) { CoverShape.Rounded },
            showResult = prefs.getBoolean(KEY_SHOW_RESULT, true),
            showFormat = prefs.getBoolean(KEY_SHOW_FORMAT, true),
            showFolder = prefs.getBoolean(KEY_SHOW_FOLDER, false),
        ),
    )
    /** How track lists look. */
    val rowStyle: StateFlow<RowStyle> = _rowStyle.asStateFlow()

    fun setDensity(density: RowDensity) {
        _rowStyle.value = _rowStyle.value.copy(density = density)
        prefs.edit().putInt(KEY_DENSITY, density.ordinal).apply()
    }

    fun setCoverShape(shape: CoverShape) {
        _rowStyle.value = _rowStyle.value.copy(coverShape = shape)
        prefs.edit().putInt(KEY_COVER_SHAPE, shape.ordinal).apply()
    }

    fun setShowResult(show: Boolean) {
        _rowStyle.value = _rowStyle.value.copy(showResult = show)
        prefs.edit().putBoolean(KEY_SHOW_RESULT, show).apply()
    }

    fun setShowFormat(show: Boolean) {
        _rowStyle.value = _rowStyle.value.copy(showFormat = show)
        prefs.edit().putBoolean(KEY_SHOW_FORMAT, show).apply()
    }

    fun setShowFolder(show: Boolean) {
        _rowStyle.value = _rowStyle.value.copy(showFolder = show)
        prefs.edit().putBoolean(KEY_SHOW_FOLDER, show).apply()
    }

    private val _navLabels = MutableStateFlow(
        com.rotatsulabs.specty.ui.design.components.NavLabels.entries.firstOrNull { it.name == prefs.getString(KEY_NAV_LABELS, null) }
            ?: com.rotatsulabs.specty.ui.design.components.NavLabels.Always,
    )
    /** When the bottom bar's destinations show their names. */
    val navLabels: StateFlow<com.rotatsulabs.specty.ui.design.components.NavLabels> = _navLabels.asStateFlow()

    fun setNavLabels(labels: com.rotatsulabs.specty.ui.design.components.NavLabels) {
        _navLabels.value = labels
        prefs.edit().putString(KEY_NAV_LABELS, labels.name).apply()
    }

    private val _haptics = MutableStateFlow(prefs.getBoolean(KEY_HAPTICS, true))
    /** Whether taps and slides are felt. */
    val haptics: StateFlow<Boolean> = _haptics.asStateFlow()

    fun setHaptics(enabled: Boolean) {
        _haptics.value = enabled
        prefs.edit().putBoolean(KEY_HAPTICS, enabled).apply()
    }

    private val _chargingOnly = MutableStateFlow(prefs.getBoolean(KEY_CHARGING_ONLY, false))
    /** Library scans wait until the phone is plugged in. A running scan follows a change. */
    val chargingOnly: StateFlow<Boolean> = _chargingOnly.asStateFlow()

    fun setChargingOnly(enabled: Boolean) {
        _chargingOnly.value = enabled
        BatchScanner.chargingOnly = enabled
        prefs.edit().putBoolean(KEY_CHARGING_ONLY, enabled).apply()
    }

    private val _keepAwake = MutableStateFlow(prefs.getBoolean(KEY_KEEP_AWAKE, true))
    /** Keep the screen on while an analysis or a library scan runs. */
    val keepAwake: StateFlow<Boolean> = _keepAwake.asStateFlow()

    fun setKeepAwake(enabled: Boolean) {
        _keepAwake.value = enabled
        prefs.edit().putBoolean(KEY_KEEP_AWAKE, enabled).apply()
    }

    fun setPureBlack(enabled: Boolean) {
        _appearance.value = _appearance.value.copy(pureBlack = enabled)
        prefs.edit().putBoolean(KEY_BLACK, enabled).apply()
    }

    private var analysisJob: Job? = null

    /** Tracks tapped while another one is being analysed, in tap order. They run one after another instead of replacing it. */
    private val waiting = ArrayDeque<Uri>()
    private val _queued = MutableStateFlow(0)
    /** How many tracks wait behind the one being analysed. */
    val queued: StateFlow<Int> = _queued.asStateFlow()

    /** Starts the next waiting track, if any. Called when the current one is finished, whatever the outcome. */
    private fun advance() {
        val next = waiting.removeFirstOrNull() ?: return
        _queued.value = waiting.size
        start(next)
    }

    private val _compare = MutableStateFlow<CompareState>(CompareState.Idle)
    val compare: StateFlow<CompareState> = _compare.asStateFlow()
    private var compareJob: Job? = null

    /** The saved result for [uri] when there is one, otherwise a fresh analysis that is saved for next time. */
    private suspend fun savedOrAnalysed(uri: Uri, onStage: (title: String, stage: AnalysisStage, progress: Float) -> Unit): AnalysisResult {
        val meta = withContext(Dispatchers.IO) { MediaProbe.queryMeta(getApplication(), uri) }
        val fft = _fftSize.value
        val key = cache.keyOf(uri, meta.sizeBytes, meta.modified, fft, _windowFn.value)
        if (meta.sizeBytes > 0) {
            withContext(Dispatchers.IO) { cache.load(key, uri) }?.let {
                AppLog.d("Compare") { "Cache hit for $uri" }
                return it
            }
        }
        val title = titleOf(uri, meta.displayName)
        val result = analyzer.analyze(uri, fft, _windowFn.value) { stage, progress -> onStage(title, stage, progress) }
        if (meta.sizeBytes > 0) withContext(Dispatchers.IO) { cache.save(key, result) }
        return result
    }

    private fun runCompare(load: suspend () -> Pair<AnalysisResult, AnalysisResult>) {
        compareJob?.cancel()
        compareJob = viewModelScope.launch {
            try {
                AppLog.i("Compare") { "Start" }
                val (a, b) = load()
                AppLog.i("Compare") { "Ready: \"${a.info.title}\" ${a.authenticity.verdict} vs \"${b.info.title}\" ${b.authenticity.verdict}" }
                _compare.value = CompareState.Ready(a, b)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                AppLog.e("Compare", e) { "Failed: ${(e as? AnalysisFailure)?.failure}" }
                _compare.value = CompareState.Failed((e as? AnalysisFailure)?.failure, e.message)
            }
        }
    }

    private val showProgress = { title: String, stage: AnalysisStage, progress: Float ->
        _compare.value = CompareState.Running(title, stage, progress)
    }

    /** Analyses [second] (or loads it from the cache) and shows it next to the result currently open. */
    fun startCompare(second: Uri) {
        val first = (_analysis.value as? AnalysisState.Done)?.result ?: return
        runCompare { first to savedOrAnalysed(second, showProgress) }
    }

    /** Shows two library tracks side by side, analysing whichever has no saved result yet. */
    fun compareTracks(first: Uri, second: Uri) {
        runCompare { savedOrAnalysed(first, showProgress) to savedOrAnalysed(second, showProgress) }
    }

    fun closeCompare() {
        compareJob?.cancel()
        _compare.value = CompareState.Idle
    }

    /** Progress of the background library scan. */
    val batch: StateFlow<BatchScanner.State> = BatchScanner.state

    /** Queues the tracks with no saved result: new files, and files whose size or date changed since they were scanned. */
    fun scanLibrary() {
        val fft = _fftSize.value
        val window = _windowFn.value
        val shortest = _minSeconds.value * 1000L
        val todo = _library.value.tracks.filter { it.durationMs >= shortest }.filter { !(it.sizeBytes > 0 && cache.contains(cache.keyOf(it.uri, it.sizeBytes, it.modifiedSec, fft, window))) }
        AppLog.i("Scan") { "Queued ${todo.size} of ${_library.value.tracks.size} tracks, FFT $fft, window $window, shortest $shortest ms" }
        BatchScanner.start(getApplication(), todo, fft, window, _chargingOnly.value)
    }

    fun cancelScan() {
        AppLog.i("Scan") { "Cancel asked" }
        BatchScanner.cancel(getApplication())
    }

    fun dismissScanSummary() = BatchScanner.dismissSummary()

    fun setFftSize(size: Int) {
        _fftSize.value = size
        prefs.edit().putInt(KEY_FFT, size).apply()
    }

    /** Verdicts of files analysed before, keyed by [cacheKey]. */
    val cachedVerdicts: StateFlow<Map<String, Verdict>> = cache.verdicts

    fun cacheKey(uri: Uri, sizeBytes: Long, modified: Long, fftSize: Int, window: WindowFn): String =
        cache.keyOf(uri, sizeBytes, modified, fftSize, window)

    fun clearCache() {
        AppLog.i("Cache") { "Cleared by the user" }
        cache.clear()
    }

    /**
     * Analyses [uri], or opens the result it already has. While another track is being analysed the new one joins the
     * queue instead of replacing it, and a track that is running, queued or just finished is never started again.
     */
    fun analyze(uri: Uri) {
        val state = _analysis.value
        if (state is AnalysisState.Running) {
            if (uri != lastUri && uri !in waiting) {
                waiting.addLast(uri)
                _queued.value = waiting.size
                AppLog.d("Analyze") { "Queued $uri, ${waiting.size} waiting" }
            }
            return
        }
        // The result is already on screen's dock: show it rather than reading the file again.
        if (uri == lastUri && (state is AnalysisState.Done || state is AnalysisState.Limited)) {
            _viewing.value = true
            return
        }
        start(uri)
    }

    /** The song title the library already shows, so a running analysis is not named after its file. */
    private fun titleOf(uri: Uri, fileName: String): String =
        _library.value.tracks.firstOrNull { it.uri == uri }?.title?.takeIf { it.isNotBlank() } ?: fileName.substringBeforeLast('.', fileName)

    private fun start(uri: Uri) {
        analysisJob?.cancel()
        lastUri = uri
        _viewing.value = false
        analysisJob = viewModelScope.launch {
            val meta = withContext(Dispatchers.IO) { MediaProbe.queryMeta(getApplication(), uri) }
            val title = titleOf(uri, meta.displayName)
            val fft = _fftSize.value
            val cacheable = meta.sizeBytes > 0
            val key = cache.keyOf(uri, meta.sizeBytes, meta.modified, fft, _windowFn.value)

            if (cacheable) {
                val hit = withContext(Dispatchers.IO) { cache.load(key, uri) }
                if (hit != null) {
                    AppLog.i("Analyze") { "Cache hit \"$title\": ${hit.authenticity.verdict}, $uri" }
                    _analysis.value = AnalysisState.Done(hit, cached = true)
                    // A saved result opens at once, unless more tracks wait: then it only counts as done.
                    if (waiting.isEmpty()) _viewing.value = true
                    advance()
                    return@launch
                }
            }

            _analysis.value = AnalysisState.Running(uri, title, AnalysisStage.READING, 0f)
            val began = System.currentTimeMillis()
            AppLog.i("Analyze") { "Start \"$title\" (${meta.sizeBytes} bytes, FFT $fft, window ${_windowFn.value}) $uri" }
            try {
                val result = analyzer.analyze(uri, fft, _windowFn.value) { stage, progress ->
                    _analysis.value = AnalysisState.Running(uri, title, stage, progress)
                }
                _analysis.value = AnalysisState.Done(result)
                AppLog.i("Analyze") { "Done \"$title\" in ${System.currentTimeMillis() - began} ms: ${result.authenticity.verdict}" }
                if (cacheable) withContext(Dispatchers.IO) { cache.save(key, result) }
            } catch (e: CancellationException) {
                AppLog.d("Analyze") { "Cancelled \"$title\" after ${System.currentTimeMillis() - began} ms" }
                throw e
            } catch (e: LimitedAnalysisException) {
                AppLog.w("Analyze", e) { "Limited \"$title\": ${e.report.verdict}, ${e.info.codec} ${e.info.container}" }
                _analysis.value = AnalysisState.Limited(title, e.info, e.report)
            } catch (e: Throwable) {
                AppLog.e("Analyze", e) { "Failed \"$title\" after ${System.currentTimeMillis() - began} ms, reason ${(e as? AnalysisFailure)?.failure}, $uri" }
                _analysis.value = AnalysisState.Failed(title, (e as? AnalysisFailure)?.failure, e.message)
            }
            advance()
        }
    }

    fun closeAnalysis() {
        AppLog.d("Analyze") { "Closed, dropping ${waiting.size} waiting" }
        waiting.clear()
        _queued.value = 0
        analysisJob?.cancel()
        _viewing.value = false
        _analysis.value = AnalysisState.Idle
    }

    /** Adds a folder picked with the system picker and keeps access to it across restarts. */
    fun addFolder(uri: Uri) {
        runCatching {
            getApplication<Application>().contentResolver
                .takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }.onFailure { AppLog.w("Folders", it) { "takePersistableUriPermission failed for $uri" } }
        AppLog.i("Folders") { "Add $uri" }
        folderStore.add(uri)
        _library.value = _library.value.copy(folders = folderStore.list())
        loadLibrary(force = true)
    }

    fun removeFolder(uri: Uri) {
        runCatching {
            getApplication<Application>().contentResolver
                .releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }.onFailure { AppLog.w("Folders", it) { "releasePersistableUriPermission failed for $uri" } }
        AppLog.i("Folders") { "Remove $uri" }
        folderStore.remove(uri)
        _library.value = _library.value.copy(folders = folderStore.list())
        loadLibrary(force = true)
    }

    /** Leaves a folder (and everything below it) out of the library. */
    fun excludeFolder(uri: Uri) {
        AppLog.i("Folders") { "excludeFolder $uri" }
        folderStore.exclude(uri)
        loadLibrary(force = true)
    }

    fun includeFolder(uri: Uri) {
        AppLog.i("Folders") { "includeFolder $uri" }
        folderStore.include(uri)
        loadLibrary(force = true)
    }

    fun loadLibrary(force: Boolean = false) {
        val current = _library.value
        if (!force && (current.loading || current.loaded)) return
        libraryJob?.cancel()
        val folders = folderStore.list()
        val excluded = folderStore.excluded()
        if (folders.isEmpty()) {
            _library.value = LibraryState(loaded = true, folders = folders, excluded = excluded)
            return
        }
        _library.value = current.copy(loading = true, error = null, folders = folders, excluded = excluded)
        libraryJob = viewModelScope.launch {
            try {
                val scanBegan = System.currentTimeMillis()
                val tracks = LibraryRepository.scan(getApplication(), folders.map { it.uri }, folderStore.excludedIds()) { partial ->
                    _library.value = _library.value.copy(tracks = partial)
                }
                AppLog.i("Library") { "Scanned ${tracks.size} tracks in ${folders.size} folders, ${System.currentTimeMillis() - scanBegan} ms" }
                _library.value = LibraryState(loaded = true, loading = false, tracks = tracks, folders = folders, excluded = excluded)
                if (_autoScan.value) scanLibrary()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                AppLog.e("Library", e) { "Library scan failed" }
                _library.value = LibraryState(
                    loaded = true, loading = false, error = e.message.orEmpty(), folders = folders, excluded = excluded,
                )
            }
        }
    }

    private companion object {
        const val KEY_FFT = "fft_size"
        const val KEY_WINDOW = "window_fn"
        const val KEY_THEME = "theme_mode"
        const val KEY_DYNAMIC = "dynamic_color"
        const val KEY_BLACK = "pure_black"
        const val KEY_SEED = "seed_palette"
        const val KEY_REDUCE = "reduce_motion"
        const val KEY_FLUID = "fluid"
        const val KEY_DENSITY = "row_density"
        const val KEY_COVER_SHAPE = "cover_shape"
        const val KEY_SHOW_RESULT = "row_show_result"
        const val KEY_SHOW_FORMAT = "row_show_format"
        const val KEY_SHOW_FOLDER = "row_show_folder"
        const val KEY_NAV_LABELS = "nav_labels"
        const val KEY_KEEP_AWAKE = "keep_awake"
        const val KEY_HAPTICS = "haptics"
        const val KEY_CHARGING_ONLY = "scan_charging_only"
        const val KEY_AUTO_SCAN = "auto_scan"
        const val KEY_MIN_SECONDS = "min_scan_seconds"
    }
}
