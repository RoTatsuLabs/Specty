package com.rotatsulabs.specty.ui.screens

import android.content.Context
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rotatsulabs.specty.R
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Bytes this app keeps on the device, and what the device still has free. */
private data class StorageSizes(val results: Long, val cache: Long, val other: Long, val free: Long)

private fun folderSize(dir: File): Long = dir.walkBottomUp().filter { it.isFile }.sumOf { it.length() }

private fun measureStorage(context: Context): StorageSizes {
    val results = folderSize(File(context.filesDir, "results"))
    return StorageSizes(results, folderSize(context.cacheDir), (folderSize(context.filesDir) - results).coerceAtLeast(0L), context.filesDir.usableSpace)
}

/** One bar split between what the app stores, with a legend and the free space under it. Measured again when [savedCount] changes. */
@Composable
internal fun StorageUsage(savedCount: Int) {
    val context = LocalContext.current
    val sizes by produceState<StorageSizes?>(null, savedCount) {
        value = withContext(Dispatchers.IO) { measureStorage(context) }
    }
    val scheme = MaterialTheme.colorScheme
    val parts = listOf(
        Triple(R.string.settings_saved_results, sizes?.results, scheme.primary),
        Triple(R.string.settings_cache, sizes?.cache, scheme.tertiary),
        Triple(R.string.settings_storage_other, sizes?.other, scheme.outline),
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth().height(14.dp).clip(CircleShape).background(scheme.surfaceContainerHighest),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            parts.forEach { (_, bytes, color) ->
                if (bytes != null && bytes > 0L) Box(Modifier.weight(bytes.toFloat()).height(14.dp).background(color))
            }
        }
        parts.forEach { (label, bytes, color) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                Text(stringResource(label), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text(
                    bytes?.let { Formatter.formatShortFileSize(context, it) } ?: "…",
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                )
            }
        }
        sizes?.let {
            Text(
                stringResource(R.string.settings_storage_free, Formatter.formatShortFileSize(context, it.free)),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}
