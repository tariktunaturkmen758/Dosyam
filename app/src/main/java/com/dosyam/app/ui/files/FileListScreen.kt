package com.dosyam.app.ui.files

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import com.dosyam.app.core.i18n.plural
import com.dosyam.app.ui.theme.groupSlice
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.text.font.FontWeight
import com.dosyam.app.ui.theme.MetaText
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material3.FloatingActionButton
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.dosyam.app.core.model.FileItem
import com.dosyam.app.core.open.FileOpener
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File
import com.dosyam.app.core.settings.ViewMode
import com.dosyam.app.core.storage.storageVolumes
import com.dosyam.app.core.util.SortField
import com.dosyam.app.ui.nav.bottomContentPadding

private fun SortField.label() = when (this) {
    SortField.NAME -> str(R.string.sort_name)
    SortField.DATE -> str(R.string.sort_date)
    SortField.SIZE -> str(R.string.prop_size)
    SortField.TYPE -> str(R.string.prop_type)
}

private sealed interface ListDialog {
    data class Rename(val file: File) : ListDialog
    data object NewFolder : ListDialog
    data object Delete : ListDialog
    data class Details(val file: File) : ListDialog
    data object Compress : ListDialog
    data object Vault : ListDialog
}

/** Gözat, kategori ve son dosyalar için ortak liste ekranı. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileListScreen(
    vm: FileListViewModel,
    opener: FileOpener,
    currentFolder: MutableStateFlow<File?>,
    onBack: () -> Unit,
    openFile: (FileItem, List<FileItem>) -> Unit,
    fabVisible: Boolean,
    watched: Flow<Map<String, Float>>,
) {
    val s by vm.state.collectAsState()
    val progress by watched.collectAsState(initial = emptyMap())
    var dialog by remember { mutableStateOf<ListDialog?>(null) }
    LifecycleResumeEffect(Unit) {
        vm.refresh()
        onPauseOrDispose { }
    }
    // Yapıştırma çubuğunun hedefi: ekranda açık olan klasör.
    val folder = (s.source as? ListSource.Folder)?.dir
    DisposableEffect(folder) {
        currentFolder.value = folder
        onDispose { if (currentFolder.value == folder) currentFolder.value = null }
    }
    BackHandler(enabled = s.selection.isNotEmpty() || s.canGoUp) {
        if (s.selection.isNotEmpty()) vm.clearSelection() else vm.goUp()
    }
    val haptic = LocalHapticFeedback.current
    // Uzun basınca öğe seçilir; bırakmadan kaydırınca aradakiler de seçilir.
    val dragStart: (Int) -> Unit = { i -> haptic.performHapticFeedback(HapticFeedbackType.LongPress); vm.dragSelectStart(i) }
    val onItemClick: (FileItem) -> Unit = { item ->
        when {
            s.selection.isNotEmpty() -> vm.toggleSelect(item.file)
            item.isDirectory -> vm.openFolder(item.file)
            else -> openFile(item, s.items)
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            if (s.selection.isNotEmpty()) {
                val sel = s.selection.toList()
                val single = sel.singleOrNull()
                SelectionBar(
                    count = sel.size,
                    onClose = vm::clearSelection,
                    onSelectAll = vm::selectAll,
                    onCopy = vm::copySelection,
                    onCut = vm::cutSelection,
                    onDelete = { dialog = ListDialog.Delete },
                    more = MoreActions(
                        share = if (sel.none { it.isDirectory }) ({ opener.share(sel); vm.clearSelection() }) else null,
                        rename = single?.let { f -> { dialog = ListDialog.Rename(f) } },
                        compress = { dialog = ListDialog.Compress },
                        details = single?.let { f -> { dialog = ListDialog.Details(f) } },
                        openWith = single?.takeIf { !it.isDirectory }?.let { f -> { opener.openWith(f); vm.clearSelection() } },
                        favorite = single?.takeIf { it.isDirectory }?.let { f -> { vm.toggleFavorite(f); vm.clearSelection() } },
                        vault = { dialog = ListDialog.Vault },
                    ),
                )
            } else {
                TopBar(s, vm, onBack = { if (!vm.goUp()) onBack() })
            }
            if (s.source is ListSource.Folder) PathChips(s, vm)
            Controls(s, vm)
            PullToRefreshBox(isRefreshing = false, onRefresh = vm::refresh, modifier = Modifier.weight(1f)) {
                when {
                    s.error != null -> Message(s.error!!)
                    !s.loading && s.items.isEmpty() -> Message(if (s.source is ListSource.Folder) str(R.string.folder_empty) else str(R.string.no_files_here))
                    s.viewMode == ViewMode.LIST -> LazyColumn(
                        Modifier.fillMaxSize().dragToSelect(
                            key = vm,
                            itemAt = { p -> vm.listState.layoutInfo.visibleItemsInfo.firstOrNull { p.y.toInt() in it.offset until it.offset + it.size }?.index },
                            onStart = dragStart,
                            onMove = vm::dragSelectTo,
                            scrollBy = { vm.listState.scrollBy(it) },
                            bottomInset = bottomContentPadding(),
                        ),
                        state = vm.listState,
                        contentPadding = PaddingValues(bottom = bottomContentPadding()),
                    ) {
                        itemsIndexed(s.items, key = { _, it -> it.file.path }) { i, item ->
                            Box(Modifier.groupSlice(i, s.items.size)) {
                                FileCell(item, s.viewMode, item.file in s.selection, { onItemClick(item) }, null, progress = progress[item.file.path])
                            }
                        }
                    }
                    else -> LazyVerticalGrid(
                        columns = GridCells.Fixed(if (s.viewMode == ViewMode.GRID) 4 else 3),
                        modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp).dragToSelect(
                            key = vm,
                            itemAt = { p ->
                                vm.gridState.layoutInfo.visibleItemsInfo.firstOrNull {
                                    p.x.toInt() in it.offset.x until it.offset.x + it.size.width &&
                                        p.y.toInt() in it.offset.y until it.offset.y + it.size.height
                                }?.index
                            },
                            onStart = dragStart,
                            onMove = vm::dragSelectTo,
                            scrollBy = { vm.gridState.scrollBy(it) },
                            bottomInset = bottomContentPadding(),
                        ),
                        state = vm.gridState,
                        contentPadding = PaddingValues(bottom = bottomContentPadding()),
                    ) {
                        items(s.items, key = { it.file.path }) { item ->
                            FileCell(item, s.viewMode, item.file in s.selection, { onItemClick(item) }, null, progress = progress[item.file.path])
                        }
                    }
                }
            }
        }
        if (fabVisible && folder != null && s.selection.isEmpty()) {
            FloatingActionButton(
                onClick = { dialog = ListDialog.NewFolder },
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = bottomContentPadding()),
                containerColor = com.dosyam.app.ui.theme.DosyamColors.accentFill,
                contentColor = com.dosyam.app.ui.theme.DosyamColors.onAccentFill,
                shape = RoundedCornerShape(12.dp),
            ) { Icon(Icons.Rounded.CreateNewFolder, str(R.string.new_folder)) }
        }
    }

    when (val d = dialog) {
        is ListDialog.Rename -> NameDialog(str(R.string.rename), d.file.name, str(R.string.save), { vm.rename(d.file, it) }) { dialog = null }
        ListDialog.NewFolder -> NameDialog(str(R.string.new_folder), str(R.string.new_folder), str(R.string.create), vm::createFolder) { dialog = null }
        ListDialog.Compress -> NameDialog(
            str(R.string.compress_zip),
            (s.selection.singleOrNull()?.nameWithoutExtension ?: str(R.string.archive_default_name)) + ".zip",
            str(R.string.compress),
            { name -> nameProblem(name) { false } ?: run { vm.compressSelection(name); null } },
        ) { dialog = null }
        ListDialog.Delete -> DeleteDialog(s.selection.size, s.useTrash, vm::deleteSelection) { dialog = null }
        is ListDialog.Details -> DetailsDialog(d.file) { dialog = null }
        ListDialog.Vault -> com.dosyam.app.ui.vault.MoveToVaultDialog(
            s.selection.size, vm.vaultIsSetUp(), vm.vaultIsLocked(), vm::unlockVault, vm::moveSelectionToVault,
        ) { dialog = null }
        null -> Unit
    }
}

@Composable
private fun Message(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun TopBar(s: FileListUiState, vm: FileListViewModel, onBack: () -> Unit) {
    val context = LocalContext.current
    var volumesOpen by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, str(R.string.back)) }
        Text(s.title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (s.source is ListSource.Folder) {
            Box {
                IconButton(onClick = { volumesOpen = true }) { Icon(Icons.Rounded.SdStorage, str(R.string.storage_volume)) }
                DropdownMenu(volumesOpen, onDismissRequest = { volumesOpen = false }) {
                    storageVolumes(context).forEach { v ->
                        DropdownMenuItem(
                            text = { Text(v.label) },
                            leadingIcon = { Icon(if (v.isPrimary) Icons.Rounded.PhoneAndroid else Icons.Rounded.SdStorage, null) },
                            onClick = { volumesOpen = false; vm.openFolder(v.root) },
                        )
                    }
                }
            }
        }
        Box {
            IconButton(onClick = { menuOpen = true }) { Icon(Icons.Rounded.MoreVert, str(R.string.more)) }
            DropdownMenu(menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(if (s.showHidden) str(R.string.hide_hidden) else str(R.string.show_hidden)) },
                    onClick = { menuOpen = false; vm.toggleHidden() },
                )
                DropdownMenuItem(text = { Text(str(R.string.refresh)) }, onClick = { menuOpen = false; vm.refresh() })
                (s.source as? ListSource.Folder)?.let { src ->
                    DropdownMenuItem(
                        text = { Text(if (s.isFavorite) str(R.string.fav_remove) else str(R.string.fav_add)) },
                        onClick = { menuOpen = false; vm.toggleFavorite(src.dir) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PathChips(s: FileListUiState, vm: FileListViewModel) {
    // Yol: "Dahili depolama / Documents / Deneme". Son parça hep görünür.
    val listState = rememberLazyListState()
    LaunchedEffect(s.chips.size) { if (s.chips.isNotEmpty()) listState.scrollToItem(s.chips.lastIndex) }
    LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        itemsIndexed(s.chips, key = { _, c -> c.second.path }) { i, (label, dir) ->
            val last = i == s.chips.lastIndex
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (i > 0) Text("/", style = MetaText.body, color = MaterialTheme.colorScheme.outline, modifier = Modifier.padding(horizontal = 2.dp))
                Text(
                    label,
                    style = MetaText.body,
                    fontWeight = if (last) FontWeight.Medium else FontWeight.Normal,
                    color = if (last) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clip(MaterialTheme.shapes.extraSmall).clickable(enabled = !last) { vm.openFolder(dir) }
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun Controls(s: FileListUiState, vm: FileListViewModel) {
    var sortOpen by remember { mutableStateOf(false) }
    val frame = MaterialTheme.colorScheme.outlineVariant
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.clip(MaterialTheme.shapes.small).border(1.dp, frame, MaterialTheme.shapes.small)) {
            ModeButton(Icons.AutoMirrored.Rounded.ViewList, str(R.string.view_list), s.viewMode == ViewMode.LIST) { vm.setViewMode(ViewMode.LIST) }
            ModeButton(Icons.Rounded.GridView, str(R.string.view_grid), s.viewMode == ViewMode.GRID) { vm.setViewMode(ViewMode.GRID) }
            ModeButton(Icons.Rounded.PhotoLibrary, str(R.string.view_gallery), s.viewMode == ViewMode.GALLERY) { vm.setViewMode(ViewMode.GALLERY) }
        }
        Spacer(Modifier.weight(1f))
        Text(plural(R.plurals.item_count, s.items.size, s.items.size), style = MetaText.small, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 12.dp))
        if (s.source is ListSource.Folder) {
            Row(Modifier.clip(MaterialTheme.shapes.small).border(1.dp, frame, MaterialTheme.shapes.small), verticalAlignment = Alignment.CenterVertically) {
                Box {
                    Text(
                        s.sort.field.label(),
                        Modifier.clickable { sortOpen = true }.padding(start = 12.dp, end = 10.dp, top = 9.dp, bottom = 9.dp),
                        style = MetaText.body,
                    )
                    DropdownMenu(sortOpen, onDismissRequest = { sortOpen = false }) {
                        SortField.entries.forEach { f ->
                            DropdownMenuItem(text = { Text(f.label()) }, onClick = { sortOpen = false; vm.setSort(s.sort.copy(field = f)) })
                        }
                    }
                }
                Box(Modifier.width(1.dp).height(22.dp).background(frame))
                IconButton(onClick = { vm.setSort(s.sort.copy(ascending = !s.sort.ascending)) }, modifier = Modifier.size(40.dp)) {
                    Icon(
                        if (s.sort.ascending) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                        if (s.sort.ascending) str(R.string.sort_asc) else str(R.string.sort_desc),
                        Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ModeButton(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .background(if (selected) MaterialTheme.colorScheme.surfaceContainerHighest else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Icon(icon, label, Modifier.size(20.dp), tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
