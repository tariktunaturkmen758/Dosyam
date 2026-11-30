package com.dosyam.app.ui.files

import com.dosyam.app.core.i18n.plural
import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dosyam.app.core.ops.ClipContent

/** Kopyala/kes sonrası altta kalan çubuk; klasör ekranındayken str(R.string.paste_here) etkin. */
@Composable
fun PasteBar(clip: ClipContent, canPaste: Boolean, onPaste: () -> Unit, onCancel: () -> Unit) {
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
    ) {
        Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(plural(if (clip.isCut) R.plurals.paste_will_move else R.plurals.paste_will_copy, clip.files.size, clip.files.size), style = MaterialTheme.typography.titleSmall)
                if (!canPaste) {
                    Text(str(R.string.paste_go_to_target), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            TextButton(onClick = onCancel) { Text(str(R.string.cancel)) }
            Button(shape = androidx.compose.material3.MaterialTheme.shapes.small, onClick = onPaste, enabled = canPaste) { Text(str(R.string.paste_here)) }
        }
    }
}
