package com.dosyam.app.ui.analysis

import com.dosyam.app.core.i18n.plural
import com.dosyam.app.core.i18n.str
import com.dosyam.app.R
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dosyam.app.core.analysis.DuplicateGroup
import com.dosyam.app.core.analysis.FileEntry
import com.dosyam.app.core.model.FileItem
import com.dosyam.app.core.model.FileKind
import com.dosyam.app.core.model.fileKindOf
import com.dosyam.app.core.util.formatDate
import com.dosyam.app.core.util.formatSize
import com.dosyam.app.ui.files.FileThumbnail
import com.dosyam.app.ui.theme.BarSegment
import com.dosyam.app.ui.theme.DosyamColors
import com.dosyam.app.ui.theme.FolderGlyph
import com.dosyam.app.ui.theme.Hairline
import com.dosyam.app.ui.theme.MetaText
import com.dosyam.app.ui.theme.ScreenHeader
import com.dosyam.app.ui.theme.SectionLabel
import com.dosyam.app.ui.theme.StackedBar
import com.dosyam.app.ui.theme.Swatch
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage
import java.io.File

/** [grouped]: dosyalar gruplar halinde, her gruptan biri saklanmak üzere önerilir. */
private enum class Section(val titleRes: Int, val grouped: Boolean = false) {
    DUPLICATES(R.string.sec_duplicates, true), SHOTS(R.string.sec_shots, true), LARGE(R.string.sec_large), APKS(R.string.sec_apks), EMPTY(R.string.sec_empty_dirs),
    ;

    val title: String get() = str(titleRes)
}

fun kindLabel(kind: FileKind): String = when (kind) {
    FileKind.IMAGE -> str(R.string.cat_images)
    FileKind.VIDEO -> str(R.string.cat_videos)
    FileKind.AUDIO -> str(R.string.cat_audio)
    FileKind.DOCUMENT -> str(R.string.cat_documents)
    FileKind.PDF -> str(R.string.cat_pdfs)
    FileKind.APK -> str(R.string.cat_apks)
    FileKind.ARCHIVE -> str(R.string.cat_archives)
    FileKind.FOLDER -> str(R.string.cat_folders)
    FileKind.OTHER -> str(R.string.cat_other)
}

private fun percent(part: Long, whole: Long): String = if (whole <= 0) "" else "%" + (part * 100 / whole)

@Composable
fun StorageAnalysisScreen(vm: StorageAnalysisViewModel, useTrash: Boolean, onBack: () -> Unit, openTrash: () -> Unit) {
    val s by vm.state.collectAsState()
    LaunchedEffect(Unit) { vm.start() }
    var section by rememberSaveable { mutableStateOf<Section?>(null) }
    BackHandler(section != null) { section = null }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        val open = section
        if (open != null && s.result != null) Detail(open, s, useTrash, vm::delete) { section = null }
        else Overview(s, onBack, vm::rescan, openTrash) { section = it }
    }
}

@Composable
private fun Overview(s: AnalysisState, onBack: () -> Unit, rescan: () -> Unit, openTrash: () -> Unit, open: (Section) -> Unit) {
    val r = s.result
    val total = s.volumes.sumOf { it.totalBytes }
    val used = s.volumes.sumOf { it.totalBytes - it.freeBytes }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 32.dp)) {
        item {
            ScreenHeader(
                str(R.string.storage), onBack,
                subtitle = if (s.scanning) str(R.string.scanning_files, s.scannedFiles) else r?.let { plural(R.plurals.files_scanned, it.fileCount, it.fileCount) },
            ) { IconButton(onClick = rescan, enabled = !s.scanning) { Icon(Icons.Rounded.Refresh, str(R.string.rescan)) } }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(formatSize(used), style = MetaText.large)
                    Text("  " + str(R.string.of_total_used, formatSize(total)), style = MetaText.body, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp))
                }
                val kinds = r?.bytesByKind?.entries?.filter { it.key != FileKind.FOLDER && it.value > 0 }?.sortedByDescending { it.value }.orEmpty()
                val system = (used - (r?.totalBytes ?: 0)).coerceAtLeast(0)
                StackedBar(
                    kinds.map { BarSegment(DosyamColors.categoryColor(it.key), it.value) } +
                        if (r != null) listOf(BarSegment(MaterialTheme.colorScheme.outline, system)) else emptyList(),
                    total,
                    height = 14.dp,
                )
                if (s.scanning) {
                    LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp))
                    Text(s.currentDir, style = MetaText.small, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                }
                kinds.forEach { (kind, bytes) -> LegendRow(DosyamColors.categoryColor(kind), kindLabel(kind), bytes, used) }
                if (r != null) LegendRow(MaterialTheme.colorScheme.outline, str(R.string.system_and_apps), system, used)
            }
        }
        if (r != null) {
            item { Spacer(Modifier.height(8.dp)); SectionLabel(str(R.string.cleanup)) }
            item { Hairline() }
            item {
                val d = s.duplicates?.filter { g -> g.files.count { it.file.path !in s.removed } >= 2 }
                CleanRow(
                    Icons.Rounded.ContentCopy, str(R.string.sec_duplicates),
                    when {
                        d == null -> str(R.string.comparing_contents, (s.duplicateProgress * 100).toInt())
                        d.isEmpty() -> str(R.string.no_duplicates)
                        else -> plural(R.plurals.groups_reclaimable, d.size, d.size, formatSize(d.sumOf { it.wastedBytes }))
                    },
                    enabled = !d.isNullOrEmpty(),
                ) { open(Section.DUPLICATES) }
            }
            item {
                val shots = s.similarShots.filter { g -> g.files.count { it.file.path !in s.removed } >= 2 }
                CleanRow(
                    Icons.Rounded.PhotoLibrary, str(R.string.sec_shots),
                    when {
                        s.duplicates == null -> str(R.string.shots_searching)
                        shots.isEmpty() -> str(R.string.no_shots)
                        else -> plural(R.plurals.groups_reclaimable, shots.size, shots.size, formatSize(shots.sumOf { it.wastedBytes }))
                    },
                    enabled = s.duplicates != null && shots.isNotEmpty(),
                ) { open(Section.SHOTS) }
            }
            item {
                val l = r.largeFiles.filter { it.file.path !in s.removed }
                CleanRow(Icons.Rounded.Straighten, str(R.string.sec_large), if (l.isEmpty()) str(R.string.no_large_files) else plural(R.plurals.files_with_size, l.size, l.size, formatSize(l.sumOf { it.size })), enabled = l.isNotEmpty()) { open(Section.LARGE) }
            }
            item {
                val a = r.apks.filter { it.file.path !in s.removed }
                CleanRow(Icons.Rounded.Android, str(R.string.sec_apks), if (a.isEmpty()) str(R.string.none) else plural(R.plurals.files_with_size, a.size, a.size, formatSize(a.sumOf { it.size })), enabled = a.isNotEmpty()) { open(Section.APKS) }
            }
            item {
                val e = r.emptyDirs.filter { it.path !in s.removed }
                CleanRow(Icons.Rounded.FolderOff, str(R.string.sec_empty_dirs), if (e.isEmpty()) str(R.string.none) else plural(R.plurals.folder_count, e.size, e.size), enabled = e.isNotEmpty()) { open(Section.EMPTY) }
            }
            item { CleanRow(Icons.Rounded.Delete, str(R.string.trash), if (s.trashBytes == 0L) str(R.string.trash_empty_short) else str(R.string.trash_size_detail, formatSize(s.trashBytes)), enabled = true, onClick = openTrash) }
        }
    }
}

@Composable
private fun LegendRow(color: androidx.compose.ui.graphics.Color, label: String, bytes: Long, used: Long) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Swatch(color)
        Spacer(Modifier.width(10.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(formatSize(bytes), style = MetaText.body)
        Text(percent(bytes, used), style = MetaText.small, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(48.dp).padding(start = 8.dp))
    }
}

@Composable
private fun CleanRow(icon: ImageVector, title: String, detail: String, enabled: Boolean, onClick: () -> Unit) {
    Column {
        Row(
            Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, tint = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(detail, style = MetaText.small, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (enabled) Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Hairline()
    }
}

/** Seçilebilir liste satırı verisi; [group] kopya grubunun sırası. */
private data class PickRow(val file: File, val size: Long, val modified: Long, val isDir: Boolean, val group: Int? = null)

@Composable
private fun Detail(section: Section, s: AnalysisState, useTrash: Boolean, delete: (List<File>, Boolean) -> Unit, onClose: () -> Unit) {
    val r = s.result!!
    val groups: List<DuplicateGroup> = remember(section, s.duplicates, s.similarShots, s.removed) {
        (if (section == Section.SHOTS) s.similarShots else s.duplicates.orEmpty()).map { g -> g.copy(files = g.files.filter { it.file.path !in s.removed }) }.filter { it.files.size >= 2 }
    }
    val rows: List<PickRow> = remember(section, groups, s.removed) {
        fun FileEntry.row(group: Int? = null) = PickRow(file, size, lastModified, false, group)
        when (section) {
            Section.DUPLICATES, Section.SHOTS -> groups.flatMapIndexed { i, g -> g.files.sortedBy { it.lastModified }.map { it.row(i) } }
            Section.LARGE -> r.largeFiles.filter { it.file.path !in s.removed }.map { it.row() }
            Section.APKS -> r.apks.filter { it.file.path !in s.removed }.map { it.row() }
            Section.EMPTY -> r.emptyDirs.filter { it.path !in s.removed }.map { PickRow(it, 0, it.lastModified(), true) }
        }
    }
    // Gruplu bölümlerde öneri: her gruptan saklanacak olan hariç hepsi seçili.
    val selected = remember(section, groups) {
        mutableStateListOf<String>().apply {
            if (section.grouped) groups.forEach { g -> addAll(g.files.filter { it != g.suggestedKeep }.map { it.file.path }) }
        }
    }
    var confirm by remember { mutableStateOf(false) }
    // Kopya grubundaki fotoğraflar tam ekran: (grup, başlangıç sırası).
    var preview by remember { mutableStateOf<Pair<List<File>, Int>?>(null) }
    val chosen = rows.filter { it.file.path in selected }
    val chosenBytes = chosen.sumOf { it.size }
    // Bütün kopyaları seçili gruplar: silinebilir, ama dosyanın hiçbir kopyası kalmayacağı açıkça söylenir.
    val wipedGroups = if (section.grouped) groups.count { g -> g.files.all { it.file.path in selected } } else 0

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(section.title, onClose, subtitle = plural(R.plurals.item_count, rows.size, rows.size)) {
            TextButton(onClick = {
                if (selected.isNotEmpty()) selected.clear()
                else if (section.grouped) groups.forEach { g -> selected.addAll(g.files.filter { it != g.suggestedKeep }.map { it.file.path }) }
                else selected.addAll(rows.map { it.file.path })
            }) { Text(if (selected.isNotEmpty()) str(R.string.select_none) else if (section.grouped) str(R.string.select_suggested) else str(R.string.select_all_short)) }
        }
        Hairline()
        LazyColumn(Modifier.weight(1f)) {
            var lastGroup: Int? = null
            rows.forEach { row ->
                if (row.group != null && row.group != lastGroup) {
                    lastGroup = row.group
                    val g = groups[row.group]
                    item(key = "g${row.group}") {
                        SectionLabel(
                            if (section == Section.SHOTS) plural(R.plurals.group_shots, g.files.size, g.files.size)
                            else if (g.similar) plural(if (fileKindOf(g.files[0].file.name, false) == FileKind.VIDEO) R.plurals.group_similar_videos else R.plurals.group_similar_photos, g.files.size, g.files.size) else plural(R.plurals.group_copies, g.files.size, g.files.size, formatSize(g.size)),
                            Modifier.padding(top = 10.dp),
                            trailing = if (g.files.all { it.file.path in selected }) str(R.string.all_selected_caps) else null)
                    }
                }
                item(key = row.file.path) {
                    val on = row.file.path in selected
                    val groupFiles = row.group?.let { gi -> rows.filter { it.group == gi }.map { it.file } }
                    val onPreview = groupFiles?.takeIf { fileKindOf(row.file.name, false) == FileKind.IMAGE }
                        ?.let { files -> { preview = files to files.indexOf(row.file) } }
                    FileCheckRow(row, on, keepHint = row.group != null && !on, onPreview = onPreview) { if (on) selected.remove(row.file.path) else selected.add(row.file.path) }
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.navigationBarsPadding()) {
                Hairline()
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(str(R.string.selected_count, chosen.size), style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (wipedGroups > 0) plural(R.plurals.wiped_groups_short, wipedGroups, formatSize(chosenBytes), wipedGroups) else formatSize(chosenBytes),
                            style = MetaText.small,
                            color = if (wipedGroups > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(shape = androidx.compose.material3.MaterialTheme.shapes.small, onClick = { confirm = true }, enabled = chosen.isNotEmpty()) {
                        Text(if (useTrash && section != Section.EMPTY) str(R.string.move_to_trash) else str(R.string.delete))
                    }
                }
            }
        }
    }

    preview?.let { (files, start) ->
        PhotoPreview(files, start, isSelected = { it.path in selected }, onToggle = { f ->
            if (f.path in selected) selected.remove(f.path) else selected.add(f.path)
        }) { preview = null }
    }

    if (confirm) {
        val permanent = !useTrash || section == Section.EMPTY
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(plural(R.plurals.delete_n_items, chosen.size, chosen.size)) },
            text = {
                Text(
                    when {
                        section == Section.EMPTY -> str(R.string.empty_dirs_delete_note)
                        permanent -> str(R.string.size_delete_permanent, formatSize(chosenBytes))
                        else -> str(R.string.size_to_trash, formatSize(chosenBytes))
                    } + if (wipedGroups > 0) "\n\n" + plural(R.plurals.wiped_groups_warning, wipedGroups, wipedGroups) else "",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    delete(chosen.map { it.file }, section == Section.EMPTY)
                    selected.clear()
                }) { Text(if (permanent) str(R.string.delete) else str(R.string.move_to_trash)) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(str(R.string.cancel)) } },
        )
    }
}

@Composable
private fun FileCheckRow(row: PickRow, checked: Boolean, keepHint: Boolean, onPreview: (() -> Unit)? = null, onToggle: () -> Unit) {
    val pathLabel = com.dosyam.app.ui.files.rememberPathLabel()
    Row(Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(start = 8.dp, end = 20.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked, { onToggle() })
        val thumb = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp))
        Box(if (onPreview != null) thumb.clickable(onClick = onPreview) else thumb, contentAlignment = Alignment.Center) {
            if (row.isDir) FolderGlyph(Modifier.size(36.dp))
            else FileThumbnail(FileItem(row.file, row.file.name, false, row.size, row.modified), Modifier.size(44.dp), iconModifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(row.file.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
            Text(pathLabel(row.file.parent ?: ""), style = MetaText.small, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
            Row {
                if (!row.isDir) Text("${formatSize(row.size)} | ${formatDate(row.modified)}", style = MetaText.small, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (keepHint) Text("  " + str(R.string.will_keep_suffix), style = MetaText.small, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

/** Kopya fotoğrafları tam ekran karşılaştırma: kaydırarak gruptakiler arasında geçilir, iki parmakla büyütülür. */
@Composable
private fun PhotoPreview(files: List<File>, start: Int, isSelected: (File) -> Boolean, onToggle: (File) -> Unit, onClose: () -> Unit) {
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val pager = rememberPagerState(initialPage = start.coerceIn(0, files.lastIndex)) { files.size }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(pager, Modifier.fillMaxSize(), key = { files[it].path }) { page ->
                ZoomableAsyncImage(model = files[page], contentDescription = files[page].name, modifier = Modifier.fillMaxSize())
            }
            val file = files[pager.currentPage]
            val on = isSelected(file)
            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                Row(Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.5f)).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, str(R.string.close), tint = Color.White) }
                    Column(Modifier.weight(1f)) {
                        Text(file.name, color = Color.White, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                        Text("${pager.currentPage + 1} / ${files.size} | ${formatSize(file.length())} | ${formatDate(file.lastModified())}", style = MetaText.small, color = Color.White.copy(alpha = 0.7f))
                    }
                }
                Spacer(Modifier.weight(1f))
                Row(
                    Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.5f)).clickable { onToggle(file) }.padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(on, { onToggle(file) })
                    Text(if (on) str(R.string.will_delete) else str(R.string.will_keep), color = if (on) MaterialTheme.colorScheme.error else Color.White)
                }
            }
        }
    }
}
