package com.rotatsulabs.specty.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rotatsulabs.specty.R
import com.rotatsulabs.specty.about.LicenseKind
import com.rotatsulabs.specty.kit.Button
import com.rotatsulabs.specty.kit.ButtonStyle
import com.rotatsulabs.specty.kit.Dialog
import com.rotatsulabs.specty.kit.Kit
import com.rotatsulabs.specty.kit.Text
import com.rotatsulabs.specty.ui.KitFromMaterial
import com.rotatsulabs.specty.ui.design.components.ShapeLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The full text of a licence, read from the app's assets. */
@Composable
internal fun LicenseDialog(kind: LicenseKind, onDismiss: () -> Unit, onOpenOnline: () -> Unit) {
    val context = LocalContext.current
    val paragraphs by produceState<List<String>?>(null, kind) {
        value = withContext(Dispatchers.IO) {
            runCatching { context.assets.open(kind.asset).bufferedReader().use { it.readText() } }
                .getOrNull()
                ?.trim()
                ?.split(Regex("\n\\s*\n"))
                ?: emptyList()
        }
    }
    KitFromMaterial {
        Dialog(
            title = kind.title,
            onDismiss = onDismiss,
            buttons = {
                Button(onOpenOnline, style = ButtonStyle.Text) { Text(stringResource(R.string.about_read_online)) }
                Button(onDismiss, style = ButtonStyle.Tonal) { Text(stringResource(R.string.action_close)) }
            },
        ) {
            Box(Modifier.fillMaxWidth().heightIn(max = 420.dp), contentAlignment = Alignment.Center) {
                val shown = paragraphs
                when {
                    shown == null -> ShapeLoader(size = 40.dp)
                    shown.isEmpty() -> Text(stringResource(R.string.about_licence_missing), style = Kit.typography.bodyMedium)
                    else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(shown) { paragraph ->
                            Text(
                                paragraph.trim('\n'),
                                style = Kit.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 15.sp),
                            )
                        }
                    }
                }
            }
        }
    }
}
