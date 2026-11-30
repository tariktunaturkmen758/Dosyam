package com.dosyam.app.edit

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dosyam.app.DosyamApp
import com.dosyam.app.core.model.Category
import com.dosyam.app.core.model.FileItem
import com.dosyam.app.core.util.formatDate
import com.dosyam.app.core.util.formatSize
import com.dosyam.app.ui.files.FileThumbnail
import com.dosyam.app.ui.theme.Hairline
import com.dosyam.app.ui.theme.MetaText
import java.io.File

/** Telefondaki videolardan ya da seslerden birini seçtirir (en yeniden eskiye). */
@Composable
fun MediaPickerDialog(title: String, category: Category, exclude: Set<String> = emptySet(), onPick: (File) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val items by produceState<List<FileItem>?>(null, category) {
        value = (context.applicationContext as DosyamApp).container.mediaIndex.list(category)
            .filter { it.file.path !in exclude && it.file.canRead() }
            .sortedByDescending { it.lastModified }
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.85f), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
            Column {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text(str(R.string.close)) }
                }
                Hairline()
                val list = items
                when {
                    list == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                    list.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(str(R.string.not_found), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    else -> LazyColumn {
                        items(list, key = { it.file.path }) { item ->
                            Row(
                                Modifier.fillMaxWidth().clickable { onPick(item.file) }.padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(Modifier.size(56.dp, 42.dp).clip(RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
                                    FileThumbnail(item, Modifier.fillMaxSize(), iconModifier = Modifier.size(26.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(item.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                                    Text("${formatSize(item.size)} | ${formatDate(item.lastModified)}", style = MetaText.small, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
