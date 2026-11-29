package com.dosyam.app.ui.files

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

/** Kopyala/kes sonrası altta kalan çubuk; klasör ekranındayken "Buraya yapıştır" etkin. */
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
                Text("${clip.files.size} öğe ${if (clip.isCut) "taşınacak" else "kopyalanacak"}", style = MaterialTheme.typography.titleSmall)
                if (!canPaste) {
                    Text("Hedef klasöre gidin", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            TextButton(onClick = onCancel) { Text("İptal") }
            Button(shape = androidx.compose.material3.MaterialTheme.shapes.small, onClick = onPaste, enabled = canPaste) { Text("Buraya yapıştır") }
        }
    }
}
