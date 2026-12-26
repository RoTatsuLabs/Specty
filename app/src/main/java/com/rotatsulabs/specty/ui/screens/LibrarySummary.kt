package com.rotatsulabs.specty.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rotatsulabs.specty.R
import com.rotatsulabs.specty.audio.Verdict
import com.rotatsulabs.specty.data.Track
import com.rotatsulabs.specty.dev.AppLog
import com.rotatsulabs.specty.ui.design.components.ButtonKind
import com.rotatsulabs.specty.ui.design.components.ExpressiveButton
import com.rotatsulabs.specty.ui.design.components.verdictStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The library at a glance: how much of it is checked, what came out lossless and what needs a look. */
@Composable
internal fun LibrarySummaryCard(tracks: List<Pair<Track, Verdict?>>) {
    val scheme = MaterialTheme.colorScheme
    val counts = remember(tracks) { ResultFilter.counts(tracks.map { it.second }) }
    val total = tracks.size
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
    val checked = total - counts.getValue(ResultFilter.Unchecked)
    val lossless = counts.getValue(ResultFilter.Lossless) + counts.getValue(ResultFilter.HiRes)
    val problems = counts.getValue(ResultFilter.NeedsLook)
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = scheme.surfaceContainer) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                stringResource(R.string.library_checked_of, checked, total),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Count(
                    lossless, stringResource(R.string.filter_lossless),
                    scheme.tertiaryContainer, scheme.onTertiaryContainer, Modifier.weight(1f),
                )
                Count(
                    problems, stringResource(R.string.filter_needs_look),
                    if (problems > 0) scheme.errorContainer else scheme.surfaceContainerHighest,
                    if (problems > 0) scheme.onErrorContainer else scheme.onSurfaceVariant,
                    Modifier.weight(1f),
                )
            }
            ExpressiveButton(
                stringResource(R.string.library_export_csv), { save.launch("specty-library.csv") },
                kind = ButtonKind.Tonal,
            )
        }
    }
}

@Composable
private fun Count(count: Int, label: String, container: Color, content: Color, modifier: Modifier) {
    Surface(modifier, shape = RoundedCornerShape(20.dp), color = container, contentColor = content) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Text(
                "$count",
                style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
            )
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 2)
        }
    }
}
