package com.rotatsulabs.specty.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.SaveAlt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rotatsulabs.specty.dev.AppLog
import com.rotatsulabs.specty.dev.LogEntry
import com.rotatsulabs.specty.kit.Kit
import com.rotatsulabs.specty.kit.SegmentedTabs
import com.rotatsulabs.specty.kit.Surface
import com.rotatsulabs.specty.kit.Text
import com.rotatsulabs.specty.ui.KitFromMaterial
import com.rotatsulabs.specty.ui.design.components.HeaderAction
import com.rotatsulabs.specty.ui.design.components.HeaderPair
import com.rotatsulabs.specty.ui.design.components.barCorners
import com.rotatsulabs.specty.kit.Menu
import com.rotatsulabs.specty.kit.MenuItem
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.ui.graphics.graphicsLayer
import com.rotatsulabs.specty.ui.design.components.ExpressiveTopBar
import com.rotatsulabs.specty.ui.design.components.SearchField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val SHOWN_CHARS = 500_000
private const val SHOWN_ENTRIES = 2_000

/** Diagnostics, the last crash and the log, newest first, with a level filter, search and a way to get it all out. */
@Composable
fun DeveloperLogScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var diagnostics by remember { mutableStateOf("") }
    var crash by remember { mutableStateOf<String?>(null) }
    var entries by remember { mutableStateOf<List<LogEntry>>(emptyList()) }
    var reload by remember { mutableIntStateOf(0) }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var menu by remember { mutableStateOf(false) }
    var covered by remember { mutableStateOf(false) }

    LaunchedEffect(reload) {
        withContext(Dispatchers.IO) {
            diagnostics = AppLog.diagnostics(context)
            crash = AppLog.lastCrash()
            entries = LogEntry.parse(AppLog.read(SHOWN_CHARS)).takeLast(SHOWN_ENTRIES).asReversed()
        }
    }

    val shown = remember(entries, filter, query) {
        entries.filter { entry ->
            val level = when (filter) {
                1 -> entry.level == 'W' || entry.level == 'E'
                2 -> entry.level == 'E'
                else -> true
            }
            level && (query.isBlank() || entry.raw.contains(query.trim(), ignoreCase = true))
        }
    }

    fun report(maxChars: Int): String = buildString {
        appendLine(AppLog.diagnostics(context))
        AppLog.lastCrash()?.let { appendLine(); appendLine("Last crash:"); appendLine(it) }
        appendLine(); appendLine("Log:")
        append(AppLog.read(maxChars))
    }

    // Copy and share go through the system's clipboard and intents, which cannot carry the whole log; a file can.
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)!!.use { it.write(report(Int.MAX_VALUE).toByteArray()) }
                }.onFailure { AppLog.e("Dev", it) { "Cannot save the log to $uri" } }.isSuccess
            }
            Toast.makeText(context, if (saved) "Saved" else "Could not save", Toast.LENGTH_SHORT).show()
        }
    }

    fun copy(text: String) {
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Specty report", text))
        Toast.makeText(context, "Copied", Toast.LENGTH_SHORT).show()
    }

    Column(modifier.fillMaxSize()) {
        ExpressiveTopBar(
            "Developer log", onBack = onBack,
            actions = {
                HeaderPair(
                    first = { HeaderAction(Icons.Rounded.ContentCopy, "Copy report", { copy(report(100_000)) }, corners = barCorners(0, 2)) },
                    second = {
                        Box {
                            HeaderAction(
                                Icons.Rounded.MoreVert, "More", { menu = true },
                                Modifier.graphicsLayer { alpha = if (covered) 0f else 1f }, barCorners(1, 2),
                            )
                            KitFromMaterial {
                                Menu(expanded = menu, onDismiss = { menu = false }, onCover = { covered = it }) {
                                    MenuItem("Share report", null, {
                                        menu = false
                                        val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, report(100_000)) }
                                        context.startActivity(Intent.createChooser(send, "Share report"))
                                    }, icon = Icons.Rounded.IosShare)
                                    MenuItem("Save full report", null, { menu = false; save.launch("specty-log.txt") }, icon = Icons.Rounded.SaveAlt)
                                    MenuItem("Clear log", null, { menu = false; AppLog.clear(); AppLog.clearCrash(); reload++ }, icon = Icons.Rounded.DeleteSweep)
                                }
                            }
                        }
                    },
                )
            },
        )
        SearchField(query, { query = it }, Modifier.padding(horizontal = 16.dp), placeholder = "Search the log")
        KitFromMaterial {
            SegmentedTabs(
                listOf("All", "Warnings", "Errors"), filter, { filter = it },
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth().navigationBarsPadding(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                item(key = "device") { Block("Device", diagnostics, Kit.colors.surfaceContainer, ::copy) }
                crash?.let { item(key = "crash") { Block("Last crash", it, Kit.colors.errorContainer, ::copy) } }
                if (shown.isEmpty()) {
                    item(key = "empty") {
                        Text(
                            if (entries.isEmpty()) "The log is empty. Turn logging on in Settings and use the app." else "Nothing matches.",
                            Modifier.padding(vertical = 16.dp), color = Kit.colors.onSurfaceVariant, style = Kit.typography.bodyMedium,
                        )
                    }
                }
                itemsIndexed(shown) { _, entry -> Entry(entry, ::copy) }
            }
        }
    }
}

/** A titled block of plain text that opens on a tap and is copied by a long press. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Block(title: String, text: String, container: androidx.compose.ui.graphics.Color, onCopy: (String) -> Unit) {
    var open by rememberSaveable(title) { mutableStateOf(false) }
    Surface(Modifier.fillMaxWidth(), Kit.shapes.large, container) {
        Column(
            Modifier.combinedClickable(onClick = { open = !open }, onLongClick = { onCopy(text) }).animateContentSize().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(title, style = Kit.typography.titleSmall)
            Text(
                text, style = Kit.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 15.sp),
                maxLines = if (open) Int.MAX_VALUE else 3, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Entry(entry: LogEntry, onCopy: (String) -> Unit) {
    var open by remember(entry) { mutableStateOf(false) }
    val accent = when (entry.level) {
        'E' -> Kit.colors.error
        'W' -> Kit.colors.tertiary
        'I' -> Kit.colors.primary
        else -> Kit.colors.outline
    }
    Surface(Modifier.fillMaxWidth(), Kit.shapes.medium, if (entry.level == 'E') Kit.colors.errorContainer else Kit.colors.surfaceContainer) {
        Column(
            Modifier.combinedClickable(onClick = { open = !open }, onLongClick = { onCopy(entry.raw) }).animateContentSize()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(accent))
                Text("${entry.level}  ${entry.tag}", style = Kit.typography.labelMedium)
                Text(
                    entry.time + if (entry.thread.isEmpty()) "" else "  ·  ${entry.thread}",
                    Modifier.weight(1f), color = Kit.colors.onSurfaceVariant, style = Kit.typography.labelSmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                entry.message, style = Kit.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 15.sp),
                maxLines = if (open) Int.MAX_VALUE else 4, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
