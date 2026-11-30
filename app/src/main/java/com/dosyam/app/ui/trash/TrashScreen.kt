package com.dosyam.app.ui.trash

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import com.dosyam.app.core.i18n.plural
import androidx.compose.foundation.lazy.itemsIndexed
import com.dosyam.app.ui.theme.groupSlice
import androidx.compose.material.icons.rounded.Check
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.dosyam.app.core.model.FileItem
import com.dosyam.app.core.ops.TrashEntry
import com.dosyam.app.core.util.formatSize
import com.dosyam.app.ui.nav.bottomContentPadding
import com.dosyam.app.ui.theme.DosyamColors
import java.io.File

@Composable
fun TrashScreen(vm: TrashViewModel, onBack: () -> Unit) {
    val s by vm.state.collectAsState()
    var confirmEmpty by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    LifecycleResumeEffect(Unit) {
        vm.reload()
        onPauseOrDispose { }
    }
    BackHandler(enabled = s.selection.isNotEmpty()) { vm.clearSelection() }
    val pathLabel = com.dosyam.app.ui.files.rememberPathLabel()

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (s.selection.isEmpty()) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, str(R.string.back)) }
                Text(str(R.string.trash), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                Box {
                    IconButton(onClick = { menu = true }, enabled = s.entries.isNotEmpty()) { Icon(Icons.Rounded.MoreVert, str(R.string.more)) }
                    DropdownMenu(menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text(str(R.string.empty_trash)) }, onClick = { menu = false; confirmEmpty = true })
                    }
                }
            } else {
                IconButton(onClick = vm::clearSelection) { Icon(Icons.Rounded.Close, str(R.string.close_selection)) }
                Text(str(R.string.selected_count, s.selection.size), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = vm::restoreSelected) { Icon(Icons.Rounded.Restore, str(R.string.restore)) }
                IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.DeleteForever, str(R.string.delete_permanently)) }
            }
        }
        if (!s.loading && s.entries.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(str(R.string.trash_empty), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = bottomContentPadding())) {
                itemsIndexed(s.entries, key = { _, it -> it.trashedFile.path }) { i, e ->
                    Box(Modifier.groupSlice(i, s.entries.size)) {
                        TrashRow(e, e in s.selection, pathLabel, onClick = { vm.toggle(e) })
                    }
                }
            }
        }
    }

    if (confirmEmpty) {
        Confirm(str(R.string.empty_trash_title), plural(R.plurals.confirm_delete_text, s.entries.size, s.entries.size), str(R.string.empty_action),
            onConfirm = vm::emptyTrash) { confirmEmpty = false }
    }
    if (confirmDelete) {
        Confirm(str(R.string.confirm_delete_title), plural(R.plurals.confirm_delete_text, s.selection.size, s.selection.size), str(R.string.delete),
            onConfirm = vm::deleteSelected) { confirmDelete = false }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TrashRow(e: TrashEntry, selected: Boolean, pathLabel: (String) -> String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            if (e.isDirectory) com.dosyam.app.ui.theme.FolderGlyph(Modifier.size(40.dp))
            // Çöpteki dosyanın uzantısı yok: tür, asıl adından belirlenir; içerik çöpteki dosyadan okunur.
            else com.dosyam.app.ui.files.FileThumbnail(
                FileItem(e.trashedFile, e.name, false, e.size, e.deletedAt),
                Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
                iconModifier = Modifier.size(36.dp),
            )
            if (selected) {
                Box(Modifier.align(Alignment.BottomEnd).size(20.dp).background(com.dosyam.app.ui.theme.DosyamColors.accentFill, RoundedCornerShape(4.dp)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Check, str(R.string.selected), Modifier.size(15.dp), tint = com.dosyam.app.ui.theme.DosyamColors.onAccentFill)
                }
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(e.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
            Text(pathLabel(File(e.originalPath).parent ?: ""), style = com.dosyam.app.ui.theme.MetaText.small,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
            Text("${formatSize(e.size)} | ${trashAgeText(e.deletedAt, System.currentTimeMillis())}", style = com.dosyam.app.ui.theme.MetaText.small,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun Confirm(title: String, text: String, action: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = { onConfirm(); onDismiss() }) { Text(action, color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(str(R.string.cancel)) } },
    )
}
