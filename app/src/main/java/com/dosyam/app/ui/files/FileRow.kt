package com.dosyam.app.ui.files

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import com.dosyam.app.core.i18n.plural
import androidx.compose.ui.draw.drawBehind
import androidx.compose.material.icons.rounded.Check
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dosyam.app.core.model.FileItem
import com.dosyam.app.core.model.FileKind
import com.dosyam.app.core.settings.ViewMode
import com.dosyam.app.core.util.formatDate
import com.dosyam.app.core.util.formatSize
import com.dosyam.app.ui.theme.DosyamColors

fun FileItem.subtitle(): String =
    if (isDirectory) plural(R.plurals.item_count, childCount ?: 0, childCount ?: 0) else "${formatSize(size)} | ${formatDate(lastModified)}"

@Composable
fun FileCell(
    item: FileItem,
    mode: ViewMode,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    subtitle: String = item.subtitle(),
    progress: Float? = null,
) {
    when (mode) {
        ViewMode.LIST -> ListCell(item, selected, onClick, onLongClick, subtitle, progress)
        ViewMode.GRID -> GridCell(item, selected, onClick, onLongClick, progress)
        ViewMode.GALLERY -> GalleryCell(item, selected, onClick, onLongClick, progress)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ListCell(item: FileItem, selected: Boolean, onClick: () -> Unit, onLongClick: (() -> Unit)?, subtitle: String, progress: Float?) {
    val accent = com.dosyam.app.ui.theme.DosyamColors.accentFill
    val duration = rememberVideoDuration(item)
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else Color.Transparent)
            // Seçili satırda solda mavi şerit.
            .drawBehind { if (selected) drawRect(accent, size = androidx.compose.ui.geometry.Size(3.dp.toPx(), size.height)) }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            ItemVisual(item, Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)), iconSize = 38, progress = progress)
            if (selected) SelectedBadge(Modifier.align(Alignment.BottomEnd))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(item.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
            Text(if (duration != null) "${com.dosyam.app.player.formatTime(duration)} | $subtitle" else subtitle, style = com.dosyam.app.ui.theme.MetaText.small, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                overflow = TextOverflow.MiddleEllipsis)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GridCell(item: FileItem, selected: Boolean, onClick: () -> Unit, onLongClick: (() -> Unit)?, progress: Float?) {
    Column(
        Modifier
            .padding(4.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
            ItemVisual(item, Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)), iconSize = 58, progress = progress, showDuration = true)
            if (selected) SelectedBadge(Modifier.align(Alignment.BottomEnd))
        }
        Text(item.name, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        Text(item.subtitle().substringBefore(" | "), style = com.dosyam.app.ui.theme.MetaText.small,
            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GalleryCell(item: FileItem, selected: Boolean, onClick: () -> Unit, onLongClick: (() -> Unit)?, progress: Float?) {
    Box(
        Modifier
            .padding(1.dp)
            .aspectRatio(1f)
            .clip(RoundedCornerShape(3.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
    ) {
        ItemVisual(item, Modifier.fillMaxSize(), iconSize = 56, progress = progress, showDuration = true)
        if (item.kind != FileKind.IMAGE && item.kind != FileKind.VIDEO) {
            Text(
                item.name,
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = 0.6f)).padding(6.dp),
                color = Color.White, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (selected) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)))
            SelectedBadge(Modifier.align(Alignment.TopEnd).padding(6.dp))
        }
    }
}

/** Klasörde sarı klasör ikonu, diğerlerinde küçük resim ya da tür ikonu; [showDuration] ise videoda köşede süre. */
@Composable
private fun ItemVisual(item: FileItem, modifier: Modifier, iconSize: Int, progress: Float? = null, showDuration: Boolean = false) {
    if (item.isDirectory) {
        Box(modifier, contentAlignment = Alignment.Center) {
            com.dosyam.app.ui.theme.FolderGlyph(Modifier.size(iconSize.dp))
        }
    } else {
        Box(modifier) {
            FileThumbnail(item, Modifier.fillMaxSize(), iconModifier = Modifier.size((iconSize * 0.8f).dp))
            if (showDuration) rememberVideoDuration(item)?.let { DurationBadge(it, Modifier.align(Alignment.BottomEnd)) }
            // İzlenen videolarda altta ince ilerleme çubuğu.
            if (progress != null && progress > 0f) {
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(4.dp).background(Color.Black.copy(alpha = 0.5f)))
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth(progress).height(4.dp).background(MaterialTheme.colorScheme.primary))
            }
        }
    }
}

@Composable
private fun SelectedBadge(modifier: Modifier) {
    Box(modifier.size(20.dp).background(com.dosyam.app.ui.theme.DosyamColors.accentFill, RoundedCornerShape(4.dp)), contentAlignment = Alignment.Center) {
        Icon(Icons.Rounded.Check, str(R.string.selected), Modifier.size(15.dp), tint = com.dosyam.app.ui.theme.DosyamColors.onAccentFill)
    }
}
