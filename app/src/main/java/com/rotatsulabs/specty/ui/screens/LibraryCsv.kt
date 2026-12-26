package com.rotatsulabs.specty.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.rotatsulabs.specty.R
import com.rotatsulabs.specty.audio.Verdict
import com.rotatsulabs.specty.data.Track
import com.rotatsulabs.specty.dev.AppLog
import com.rotatsulabs.specty.ui.design.components.verdictStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Returns the action that asks where to put the CSV and writes [tracks] there. */
@Composable
internal fun rememberCsvExport(tracks: List<Pair<Track, Verdict?>>): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val words = Verdict.entries.associateWith { verdictStyle(it)?.label.orEmpty() }
    val unchecked = stringResource(R.string.filter_unchecked)
    val done = stringResource(R.string.library_export_done)
    val failed = stringResource(R.string.library_export_failed)
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    val csv = libraryCsv(tracks) { verdict -> if (verdict == null) unchecked else words[verdict].orEmpty() }
                    checkNotNull(context.contentResolver.openOutputStream(uri, "wt")).use { it.write(csv.toByteArray()) }
                }.onFailure { AppLog.e("Export", it) { "Cannot write the CSV to $uri" } }.isSuccess
            }
            Toast.makeText(context, if (saved) done else failed, Toast.LENGTH_SHORT).show()
        }
    }
    return { save.launch("specty-library.csv") }
}

/**
 * The library as CSV for a spreadsheet, the tracks that need a look first, then in the order the Result sort uses.
 * [result] words a verdict, null standing for a track not checked yet.
 */
internal fun libraryCsv(tracks: List<Pair<Track, Verdict?>>, result: (Verdict?) -> String): String = buildString {
    // The byte order mark makes spreadsheet apps read the file as UTF-8.
    append('\uFEFF')
    append("result,title,artist,album,file,format,seconds,bytes\r\n")
    tracks
        .sortedWith(compareBy({ ResultFilter.ORDER.indexOf(ResultFilter.of(it.second)) }, { it.first.title.lowercase() }))
        .forEach { (track, verdict) ->
            val cells = listOf(
                result(verdict), track.title, track.artist.orEmpty(), track.album.orEmpty(), track.fileName, track.extension,
                (track.durationMs / 1000).toString(), track.sizeBytes.toString(),
            )
            append(cells.joinToString(",", transform = ::csvCell)).append("\r\n")
        }
}

/** Quotes a value, and keeps one taken from a file's tags from being run as a formula. */
private fun csvCell(value: String): String {
    val safe = if (value.firstOrNull() in setOf('=', '+', '-', '@', '\t', '\r')) "'$value" else value
    return "\"" + safe.replace("\"", "\"\"") + "\""
}
