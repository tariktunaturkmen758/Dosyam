package com.dosyam.app.ui.files

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** "Diğer" menüsündeki eylemler; null olanlar gösterilmez. */
data class MoreActions(
    val share: (() -> Unit)?,
    val rename: (() -> Unit)?,
    val compress: () -> Unit,
    val details: (() -> Unit)?,
    val openWith: (() -> Unit)?,
    val favorite: (() -> Unit)?,
    val vault: (() -> Unit)? = null,
)

/** Seçim modunda üst çubuk: sayı, hepsini seç, kopyala, taşı, sil ve "Diğer". */
@Composable
fun SelectionBar(
    count: Int,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onDelete: () -> Unit,
    more: MoreActions,
) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Seçimi kapat") }
        Text("$count seçili", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        IconButton(onClick = onSelectAll) { Icon(Icons.Rounded.SelectAll, "Hepsini seç") }
        IconButton(onClick = onCopy) { Icon(Icons.Rounded.ContentCopy, "Kopyala") }
        IconButton(onClick = onCut) { Icon(Icons.Rounded.ContentCut, "Taşı") }
        IconButton(onClick = onDelete) { Icon(Icons.Rounded.Delete, "Sil") }
        Box {
            IconButton(onClick = { open = true }) { Icon(Icons.Rounded.MoreVert, "Diğer") }
            DropdownMenu(open, onDismissRequest = { open = false }) {
                val entries = listOf(
                    "Paylaş" to more.share,
                    "Yeniden adlandır" to more.rename,
                    "ZIP olarak sıkıştır" to more.compress,
                    "Ayrıntılar" to more.details,
                    "Birlikte aç" to more.openWith,
                    "Sık kullanılanlara ekle/çıkar" to more.favorite,
                    "Kasaya taşı" to more.vault,
                )
                for ((label, action) in entries) {
                    if (action != null) DropdownMenuItem(text = { Text(label) }, onClick = { open = false; action() })
                }
            }
        }
    }
}
