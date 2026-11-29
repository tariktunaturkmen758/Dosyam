package com.dosyam.app.ui.files

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.dosyam.app.core.ops.ConflictDecision
import com.dosyam.app.core.ops.ConflictResolution
import com.dosyam.app.core.ops.PendingConflict
import com.dosyam.app.core.util.formatDate
import com.dosyam.app.core.util.formatSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** "x.mp4 hedefte zaten var": Değiştir / Atla / İkisini de tut + Tümüne uygula. */
@Composable
fun ConflictDialog(pending: PendingConflict) {
    var applyToAll by remember(pending) { mutableStateOf(false) }
    fun decide(r: ConflictResolution) = pending.decide(ConflictDecision(r, applyToAll))
    AlertDialog(
        onDismissRequest = {},
        title = { Text("Aynı adda öğe var") },
        text = {
            Column {
                Text("\"${pending.existing.name}\" hedefte zaten var.")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = applyToAll, onCheckedChange = { applyToAll = it })
                    Text("Tümüne uygula")
                }
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = { decide(ConflictResolution.SKIP) }) { Text("Atla") }
                TextButton(onClick = { decide(ConflictResolution.KEEP_BOTH) }) { Text("İkisini de tut") }
                TextButton(onClick = { decide(ConflictResolution.REPLACE) }) { Text("Değiştir") }
            }
        },
    )
}

/**
 * Ad girme diyaloğu (yeniden adlandır, yeni klasör, ZIP adı). [onConfirm] hata mesajı ya da null döndürür;
 * null ise diyalog kapanır. Dosya adlarında uzantıdan önceki kısım seçili gelir.
 */
@Composable
fun NameDialog(title: String, initial: String, confirmLabel: String, onConfirm: (String) -> String?, onDismiss: () -> Unit) {
    val baseEnd = initial.lastIndexOf('.').takeIf { it > 0 } ?: initial.length
    var value by remember { mutableStateOf(TextFieldValue(initial, TextRange(0, baseEnd))) }
    var error by remember { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it; error = null },
                singleLine = true,
                isError = error != null,
                supportingText = { error?.let { Text(it) } },
                modifier = Modifier.focusRequester(focus),
            )
        },
        confirmButton = {
            TextButton(onClick = {
                error = onConfirm(value.text)
                if (error == null) onDismiss()
            }) { Text(confirmLabel) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("İptal") } },
    )
}

/** Silme onayı: çöp kutusu açıkken "Çöpe at" + "Kalıcı olarak sil", kapalıyken yalnız kalıcı silme. */
@Composable
fun DeleteDialog(count: Int, useTrash: Boolean, onDelete: (permanent: Boolean) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (useTrash) "Çöp kutusuna taşınsın mı?" else "Kalıcı olarak silinsin mi?") },
        text = {
            Text(
                if (useTrash) "$count öğe çöp kutusuna taşınacak. 30 gün içinde geri getirebilirsin."
                else "$count öğe kalıcı olarak silinecek. Bu işlem geri alınamaz.",
            )
        },
        confirmButton = {
            Row {
                if (useTrash) {
                    TextButton(onClick = { onDelete(true); onDismiss() }) { Text("Kalıcı olarak sil", color = MaterialTheme.colorScheme.error) }
                    TextButton(onClick = { onDelete(false); onDismiss() }) { Text("Çöpe at") }
                } else {
                    TextButton(onClick = { onDelete(true); onDismiss() }) { Text("Sil", color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("İptal") } },
    )
}

/** Ayrıntılar: ad, konum, boyut (klasörde arka planda hesaplanır), tarih, tür. */
@Composable
fun DetailsDialog(file: File, onDismiss: () -> Unit) {
    var size by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(file) {
        size = withContext(Dispatchers.IO) {
            if (file.isDirectory) {
                var bytes = 0L
                var files = 0
                var dirs = 0
                file.walkTopDown().drop(1).forEach { if (it.isDirectory) dirs++ else { files++; bytes += it.length() } }
                "${formatSize(bytes)}, $files dosya, $dirs klasör"
            } else {
                formatSize(file.length())
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(file.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Detail("Konum", file.parent ?: "")
                Detail("Boyut", size ?: "Hesaplanıyor…")
                Detail("Değiştirilme", formatDate(file.lastModified()))
                Detail("Tür", if (file.isDirectory) "Klasör" else file.extension.uppercase().ifEmpty { "Bilinmiyor" })
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tamam") } },
    )
}

@Composable
private fun Detail(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

/** ZIP'e dokununca: bulunduğu klasöre çıkar ya da dış uygulamayla aç. */
@Composable
fun ExtractDialog(zip: File, onExtract: () -> Unit, onOpenWith: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(zip.name) },
        text = { Text("Arşiv, \"${zip.nameWithoutExtension}\" adlı yeni bir klasöre çıkarılacak.") },
        confirmButton = { TextButton(onClick = { onExtract(); onDismiss() }) { Text("Çıkar") } },
        dismissButton = { TextButton(onClick = { onOpenWith(); onDismiss() }) { Text("Birlikte aç") } },
    )
}
