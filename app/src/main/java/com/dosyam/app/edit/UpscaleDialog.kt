package com.dosyam.app.edit

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.dosyam.app.AppContainer
import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import com.dosyam.app.ui.theme.MetaText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Kaliteyi artır penceresi (yapay zekâyla büyütme): düzenlemeler uygulanmış fotoğrafı hazırlar, uygun oranları (2×/4×) gösterir,
 * ilerlemeyle büyütür ve aynı klasöre "ad_hd.jpg" kopyası olarak kaydeder.
 */
@Composable
fun UpscaleDialog(file: File, edits: EditState, container: AppContainer, onSaved: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prepared by produceState<Result<Bitmap>?>(null) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val full = PhotoRenderer.decode(file, 12_000_000, srgb = true)
                PhotoRenderer.render(full, edits).also { full.recycle() }
            }
        }
    }
    var progress by remember { mutableStateOf<Float?>(null) }
    var cancelled by remember { mutableStateOf(false) }
    val running = progress != null
    DisposableEffect(Unit) { onDispose { cancelled = true } }

    fun start(factor: Int, src: Bitmap) {
        progress = 0f
        cancelled = false
        scope.launch {
            val result = withContext(Dispatchers.Default) {
                runCatching {
                    Upscaler(context).use { up ->
                        val out = up.upscale(src, factor, { cancelled }) { p -> progress = p } ?: return@runCatching null
                        val dir = file.parentFile ?: error(str(R.string.no_folder))
                        val target = File(dir, editedName(file.name, "hd", "jpg") { File(dir, it).exists() })
                        val tmp = File(dir, ".${target.name}.dosyam-part")
                        withContext(Dispatchers.IO) {
                            PhotoRenderer.save(out, tmp, file)
                            out.recycle()
                            check(tmp.renameTo(target)) { str(R.string.save_failed) }
                        }
                        target
                    }
                }
            }
            progress = null
            result.onSuccess { target ->
                if (target != null) {
                    container.notifyChanged(listOf(target))
                    Toast.makeText(context, str(R.string.saved_as, target.name), Toast.LENGTH_SHORT).show()
                    onSaved()
                }
            }.onFailure {
                android.util.Log.e("Dosyam", "Büyütülemedi", it)
                Toast.makeText(context, str(R.string.save_failed), Toast.LENGTH_LONG).show()
            }
        }
    }

    val src = prepared?.getOrNull()
    val factors = src?.let { upscaleFactors(it.width, it.height) }.orEmpty()
    AlertDialog(
        onDismissRequest = { if (!running) onDismiss() },
        title = { Text(str(R.string.upscale_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val p = progress
                when {
                    p != null -> {
                        Text(str(R.string.upscale_running))
                        // İlk karo bitene kadar (ilk kullanımda GPU hazırlığı ~15 sn) belirsiz çubuk: takılmış görünmesin.
                        if (p == 0f) LinearProgressIndicator(Modifier.fillMaxWidth())
                        else {
                            LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
                            Text("%${(p * 100).toInt()}", style = MetaText.body)
                        }
                    }
                    prepared == null -> CircularProgressIndicator()
                    src == null -> Text(str(R.string.image_open_failed))
                    else -> {
                        Text(str(R.string.upscale_hint), style = MaterialTheme.typography.bodySmall)
                        Text("${src.width} × ${src.height}", style = MetaText.body)
                        if (factors.isEmpty()) Text(str(R.string.upscale_too_big), style = MaterialTheme.typography.bodySmall)
                        factors.forEach { f -> Text("$f× → ${src.width * f} × ${src.height * f}", style = MetaText.body) }
                    }
                }
            }
        },
        confirmButton = {
            if (!running && src != null) factors.reversed().forEach { f ->
                TextButton(onClick = { start(f, src) }) { Text("$f×") }
            }
        },
        dismissButton = {
            TextButton(onClick = { if (running) cancelled = true else onDismiss() }) { Text(str(R.string.cancel)) }
        },
    )
}
