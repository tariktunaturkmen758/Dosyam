package com.dosyam.app.ui.home

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import android.os.Environment
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.SdCard
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.dosyam.app.core.model.Category
import com.dosyam.app.core.model.FileItem
import com.dosyam.app.core.storage.CategoryOrder
import com.dosyam.app.core.storage.VolumeInfo
import com.dosyam.app.core.util.formatSize
import com.dosyam.app.ui.files.DurationBadge
import com.dosyam.app.ui.files.FileThumbnail
import com.dosyam.app.ui.files.rememberVideoDuration
import com.dosyam.app.ui.files.kindIcon
import com.dosyam.app.ui.nav.Screen
import com.dosyam.app.ui.nav.bottomContentPadding
import com.dosyam.app.ui.theme.BarSegment
import com.dosyam.app.ui.theme.DosyamColors
import com.dosyam.app.ui.theme.Group
import com.dosyam.app.ui.theme.Hairline
import com.dosyam.app.ui.theme.IconSquare
import com.dosyam.app.ui.theme.MetaText
import com.dosyam.app.ui.theme.SectionLabel
import com.dosyam.app.ui.theme.StackedBar
import com.dosyam.app.ui.theme.Swatch
import java.text.NumberFormat
import java.util.Locale

private val countFormat = NumberFormat.getIntegerInstance(Locale.forLanguageTag("tr"))

@Composable
fun HomeScreen(
    vm: HomeViewModel,
    navigate: (Screen) -> Unit,
    openSearch: () -> Unit,
    openFile: (FileItem, List<FileItem>) -> Unit,
) {
    val s by vm.state.collectAsState()
    LifecycleResumeEffect(Unit) {
        vm.refresh()
        onPauseOrDispose { }
    }
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(bottom = bottomContentPadding() + 12.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Dosyam", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = { navigate(Screen.Settings) }) { Icon(Icons.Rounded.Settings, str(R.string.settings)) }
            }
        }
        item { SearchField(openSearch) }
        if (s.volumes.isNotEmpty()) {
            // Dahili depolamaya dokununca str(R.string.all_files) (en yeni üstte); SD kart / USB klasör olarak açılır.
            item { StorageGroup(s.volumes, s.bytes) { v -> navigate(if (v.isPrimary) Screen.Recent else Screen.Browse(v.root)) } }
        }
        item {
            Spacer(Modifier.height(12.dp))
            CategoryGroup(s.counts, onCategory = { navigate(Screen.CategoryList(it)) }, onAnalyze = { navigate(Screen.StorageAnalysis) })
        }
        item {
            Spacer(Modifier.height(12.dp))
            Group {
                Shortcut(Icons.Rounded.PhotoLibrary, Color(0xFF2F7BF6), str(R.string.all_files)) { navigate(Screen.Recent) }
                ShortcutDivider()
                Shortcut(Icons.Rounded.Download, Color(0xFF16A3B8), str(R.string.downloads)) {
                    navigate(Screen.Browse(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)))
                }
                s.favorites.forEach { dir ->
                    ShortcutDivider()
                    Shortcut(Icons.Rounded.Star, Color(0xFFF7A325), dir.name) { navigate(Screen.Browse(dir)) }
                }
                ShortcutDivider()
                Shortcut(Icons.Rounded.PictureAsPdf, Color(0xFFE5483B), str(R.string.pdf_tools)) { navigate(Screen.PdfTools) }
                ShortcutDivider()
                Shortcut(Icons.Rounded.Lock, Color(0xFF7C5CE0), str(R.string.secret_vault)) { navigate(Screen.Vault) }
                ShortcutDivider()
                Shortcut(Icons.Rounded.Delete, Color(0xFF8E939C), str(R.string.trash)) { navigate(Screen.TrashBin) }
            }
        }
        if (s.recent.isNotEmpty()) {
            item { SectionLabel(str(R.string.recently_added)) }
            item {
                Group {
                    LazyRow(contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(s.recent, key = { it.file.path }) { f -> RecentTile(f) { openFile(f, s.recent) } }
                    }
                }
            }
        }
    }
}

/** Ara sekmesine götüren arama kutusu. */
@Composable
private fun SearchField(onClick: () -> Unit) {
    Row(
        Modifier.padding(horizontal = 16.dp).padding(bottom = 14.dp).fillMaxWidth().height(42.dp)
            .clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(8.dp))
        Text(str(R.string.search_files), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Dahili depolama (renkli doluluk çubuğu ve renk açıklaması) ve varsa SD kart / USB aynı kutuda. */
@Composable
private fun StorageGroup(volumes: List<VolumeInfo>, bytes: Map<Category, Long>, onOpen: (VolumeInfo) -> Unit) {
    Group {
        volumes.filter { it.isPrimary }.forEach { v ->
            val used = v.totalBytes - v.freeBytes
            val known = CategoryOrder.map { BarSegment(DosyamColors.categoryColor(it.kind), bytes[it] ?: 0) }
            val rest = (used - known.sumOf { it.value }).coerceAtLeast(0)
            val restColor = MaterialTheme.colorScheme.outline
            Column(Modifier.fillMaxWidth().clickable { onOpen(v) }.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(str(R.string.internal_storage), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Text("${formatSize(used)} / ${formatSize(v.totalBytes)}", style = MetaText.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.height(12.dp))
                StackedBar(known + BarSegment(restColor, rest), v.totalBytes)
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    CategoryOrder.filter { (bytes[it] ?: 0) > 0 }.forEach { LegendItem(DosyamColors.categoryColor(it.kind), it.label) }
                    if (rest > 0) LegendItem(restColor, str(R.string.system_and_other))
                    Text(str(R.string.bos_alan, formatSize(v.freeBytes)), style = MetaText.small, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        volumes.filter { !it.isPrimary }.forEach { v ->
            Hairline(Modifier.padding(start = 16.dp))
            Row(Modifier.fillMaxWidth().clickable { onOpen(v) }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconSquare(Icons.Rounded.SdCard, Color(0xFF8E939C))
                Spacer(Modifier.width(14.dp))
                Text(v.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(str(R.string.bos_alan, formatSize(v.freeBytes)), style = MetaText.small, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Swatch(color)
        Spacer(Modifier.width(5.dp))
        Text(label, style = MetaText.small, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private class Cell(val icon: ImageVector, val color: Color, val label: String, val detail: String, val onClick: () -> Unit)

/** Kategoriler: dört sütunlu renkli kare ikonlar; sonuncusu depolama analizi. */
@Composable
private fun CategoryGroup(counts: Map<Category, Int>, onCategory: (Category) -> Unit, onAnalyze: () -> Unit) {
    val cells = CategoryOrder.map { cat ->
        Cell(kindIcon(cat.kind), DosyamColors.categoryColor(cat.kind), cat.label, countFormat.format(counts[cat] ?: 0)) { onCategory(cat) }
    } + Cell(Icons.Rounded.CleaningServices, Color(0xFF8E939C), str(R.string.analyze), "temizle", onAnalyze)
    Group {
        Column(Modifier.padding(vertical = 6.dp)) {
            cells.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { CategoryCell(it, Modifier.weight(1f)) }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun CategoryCell(cell: Cell, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = cell.onClick).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconSquare(cell.icon, cell.color, size = 50.dp)
        Spacer(Modifier.height(6.dp))
        Text(cell.label, style = MaterialTheme.typography.labelLarge, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        Text(cell.detail, style = MetaText.small, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@Composable
private fun Shortcut(icon: ImageVector, color: Color, title: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        IconSquare(icon, color)
        Spacer(Modifier.width(14.dp))
        Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.outline)
    }
}

/** Kısayollar arası çizgi: ikonun sağından başlar. */
@Composable
private fun ShortcutDivider() = Hairline(Modifier.padding(start = 62.dp))

@Composable
private fun RecentTile(item: FileItem, onClick: () -> Unit) {
    Column(Modifier.width(96.dp).clickable(onClick = onClick), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(96.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
            FileThumbnail(item, Modifier.fillMaxSize(), iconModifier = Modifier.size(40.dp))
            rememberVideoDuration(item)?.let { DurationBadge(it, Modifier.align(Alignment.BottomEnd)) }
        }
        Text(item.name, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
    }
}
