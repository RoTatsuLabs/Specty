package com.rotatsulabs.specty.ui.screens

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rotatsulabs.specty.R
import com.rotatsulabs.specty.audio.Verdict

/** The library at a glance: how much of it is checked, what came out lossless and what needs a look. */
@Composable
internal fun LibrarySummaryCard(verdicts: List<Verdict?>) {
    val scheme = MaterialTheme.colorScheme
    val counts = remember(verdicts) { ResultFilter.counts(verdicts) }
    val total = verdicts.size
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
