package com.rotatsulabs.specty.ui.screens

import com.rotatsulabs.specty.audio.Verdict
import com.rotatsulabs.specty.data.Track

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
