package com.dosyam.app.ui.files

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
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

/** str(R.string.more) menüsündeki eylemler; null olanlar gösterilmez. */
data class MoreActions(
    val share: (() -> Unit)?,
    val rename: (() -> Unit)?,
    val compress: () -> Unit,
    val details: (() -> Unit)?,
    val openWith: (() -> Unit)?,
    val favorite: (() -> Unit)?,
    val vault: (() -> Unit)? = null,
)

/** Seçim modunda üst çubuk: sayı, hepsini seç, kopyala, taşı, sil ve str(R.string.more). */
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
        IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, str(R.string.close_selection)) }
        Text(str(R.string.selected_count, count), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        IconButton(onClick = onSelectAll) { Icon(Icons.Rounded.SelectAll, str(R.string.select_all)) }
        IconButton(onClick = onCopy) { Icon(Icons.Rounded.ContentCopy, str(R.string.copy)) }
        IconButton(onClick = onCut) { Icon(Icons.Rounded.ContentCut, str(R.string.move)) }
        IconButton(onClick = onDelete) { Icon(Icons.Rounded.Delete, str(R.string.delete)) }
        Box {
            IconButton(onClick = { open = true }) { Icon(Icons.Rounded.MoreVert, str(R.string.more)) }
            DropdownMenu(open, onDismissRequest = { open = false }) {
                val entries = listOf(
                    str(R.string.share) to more.share,
                    str(R.string.rename) to more.rename,
                    str(R.string.compress_zip) to more.compress,
                    str(R.string.details) to more.details,
                    str(R.string.open_with) to more.openWith,
                    str(R.string.fav_toggle) to more.favorite,
                    str(R.string.move_to_vault) to more.vault,
                )
                for ((label, action) in entries) {
                    if (action != null) DropdownMenuItem(text = { Text(label) }, onClick = { open = false; action() })
                }
            }
        }
    }
}
