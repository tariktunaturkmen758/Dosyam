package com.dosyam.app.ui.files

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dosyam.app.core.ops.OpState
import com.dosyam.app.core.ops.statusLine
import com.dosyam.app.core.ops.summary
import com.dosyam.app.core.ops.title
import kotlinx.coroutines.delay

/** Ekranların altında görünen işlem kartı: çalışırken ilerleme, bitince sonuç. */
@Composable
fun OperationProgress(state: OpState, onCancel: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    if (state == OpState.Idle) return
    Card(
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            when (state) {
                is OpState.Running -> Running(state, onCancel)
                is OpState.Finished -> Finished(state, onDismiss)
                OpState.Idle -> Unit
            }
        }
    }
}

@Composable
private fun Running(state: OpState.Running, onCancel: () -> Unit) {
    val p = state.progress
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(state.op.title(), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        TextButton(onClick = onCancel) { Text(str(R.string.cancel)) }
    }
    if (p.currentName.isNotEmpty()) {
        Text(p.currentName, style = com.dosyam.app.ui.theme.MetaText.small, maxLines = 1, overflow = TextOverflow.MiddleEllipsis,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (p.totalBytes > 0) {
        LinearProgressIndicator(progress = { (p.bytesDone.toFloat() / p.totalBytes).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
    } else {
        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
    }
    Text(state.statusLine(), style = com.dosyam.app.ui.theme.MetaText.small, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun Finished(state: OpState.Finished, onDismiss: () -> Unit) {
    val failures = state.result.failures
    var showDetails by remember(state) { mutableStateOf(false) }
    // Hatasız sonuç birkaç saniye sonra kendiliğinden kapanır.
    LaunchedEffect(state) {
        if (failures.isEmpty()) {
            delay(3500)
            onDismiss()
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(state.result.summary(state.op), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (failures.isNotEmpty()) TextButton(onClick = { showDetails = !showDetails }) { Text(str(R.string.details)) }
        TextButton(onClick = onDismiss) { Text(str(R.string.ok)) }
    }
    if (showDetails) {
        Spacer(Modifier.padding(2.dp))
        LazyColumn(Modifier.heightIn(max = 200.dp)) {
            items(failures) { f ->
                Text("${f.path.substringAfterLast('/')}: ${f.reason}", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
