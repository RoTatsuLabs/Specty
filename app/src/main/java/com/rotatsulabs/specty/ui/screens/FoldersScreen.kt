package com.rotatsulabs.specty.ui.screens

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.rotatsulabs.specty.R
import com.rotatsulabs.specty.data.LibraryFolder
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextOverflow
import com.rotatsulabs.specty.kit.Button
import com.rotatsulabs.specty.kit.ButtonSize
import com.rotatsulabs.specty.kit.ButtonStyle
import com.rotatsulabs.specty.kit.IconButton
import com.rotatsulabs.specty.kit.ItemColumn
import com.rotatsulabs.specty.kit.Kit
import com.rotatsulabs.specty.kit.Surface
import com.rotatsulabs.specty.kit.Text
import com.rotatsulabs.specty.ui.KitFromMaterial
import com.rotatsulabs.specty.ui.components.Reveal
import com.rotatsulabs.specty.ui.design.components.ExpressiveTopBar

/**
 * Which folders the library is built from: the ones it includes, and folders inside them to leave out. Excluding a
 * folder hides everything below it as well.
 */
@Composable
fun FoldersScreen(
    included: List<LibraryFolder>,
    excluded: List<LibraryFolder>,
    onAddIncluded: () -> Unit,
    onRemoveIncluded: (Uri) -> Unit,
    onAddExcluded: () -> Unit,
    onRemoveExcluded: (Uri) -> Unit,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        ExpressiveTopBar(stringResource(R.string.library_menu_folders), onBack = onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            KitFromMaterial {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Reveal(0) {
                        FolderSection(
                            title = stringResource(R.string.folders_included),
                            hint = stringResource(R.string.folders_included_hint),
                            empty = stringResource(R.string.library_no_folders),
                            folders = included,
                            icon = Icons.Rounded.FolderOpen,
                            removeLabel = R.string.library_remove_folder,
                            addLabel = stringResource(R.string.library_add_folder),
                            addIcon = Icons.Rounded.CreateNewFolder,
                            addStyle = ButtonStyle.Filled,
                            onAdd = onAddIncluded,
                            onRemove = onRemoveIncluded,
                        )
                    }
                    Reveal(1) {
                        FolderSection(
                            title = stringResource(R.string.folders_excluded),
                            hint = stringResource(R.string.folders_excluded_hint),
                            empty = stringResource(R.string.folders_excluded_none),
                            folders = excluded,
                            icon = Icons.Rounded.FolderOff,
                            removeLabel = R.string.folders_include_again,
                            addLabel = stringResource(R.string.folders_exclude_add),
                            addIcon = Icons.Rounded.Add,
                            addStyle = ButtonStyle.Tonal,
                            onAdd = onAddExcluded,
                            onRemove = onRemoveExcluded,
                            // Excluding only means something inside an included folder.
                            addEnabled = included.isNotEmpty(),
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.navigationBarsPadding())
    }
}

@Composable
private fun FolderSection(
    title: String,
    hint: String,
    empty: String,
    folders: List<LibraryFolder>,
    icon: ImageVector,
    removeLabel: Int,
    addLabel: String,
    addIcon: ImageVector,
    addStyle: ButtonStyle,
    onAdd: () -> Unit,
    onRemove: (Uri) -> Unit,
    addEnabled: Boolean = true,
) {
    Card {
        CardHeader(icon, title, folders.size.takeIf { it > 0 }?.toString())
        Caption(hint)
        if (folders.isEmpty()) {
            Surface(Modifier.fillMaxWidth(), Kit.shapes.large, Kit.colors.surfaceContainerHigh) {
                Text(empty, Modifier.padding(16.dp), color = Kit.colors.onSurfaceVariant, style = Kit.typography.bodyMedium)
            }
        } else {
            ItemColumn(outer = 16.dp) {
                folders.forEach { folder ->
                    item { shape ->
                        Surface(Modifier.fillMaxWidth(), shape, Kit.colors.surfaceContainerHigh) {
                            Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(folder.name, style = Kit.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(folder.path, color = Kit.colors.onSurfaceVariant, style = Kit.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton({ onRemove(folder.uri) }, Icons.Rounded.Close, stringResource(removeLabel, folder.name), style = ButtonStyle.Text)
                            }
                        }
                    }
                }
            }
        }
        Button(onAdd, Modifier.fillMaxWidth(), style = addStyle, size = ButtonSize.Compact, enabled = addEnabled, icon = addIcon) {
            Text(addLabel, maxLines = 1)
        }
    }
}
