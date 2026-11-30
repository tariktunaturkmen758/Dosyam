package com.dosyam.app.docs

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.dosyam.app.core.open.resolveFile
import com.dosyam.app.core.settings.ThemeMode
import com.dosyam.app.core.storage.storageVolumes
import com.dosyam.app.ui.files.NameDialog
import com.dosyam.app.ui.theme.DosyamTheme
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** PDF, Word, Excel, PowerPoint ve metin dosyalarını uygulama içinde gösterir. */
class DocumentViewerActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.dosyam.app.core.i18n.AppLanguage.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val source = readSource(intent)
        setContent {
            DosyamTheme(ThemeMode.DARK) {
                if (source == null) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
                        Text(str(R.string.doc_not_found))
                    }
                } else {
                    DocumentScreen(source, onBack = ::finish, onShare = { share(source) }, onOpenWith = { openWith(source) })
                }
            }
        }
    }

    /**
     * Etkinlik dışa kapalı; dış uygulamalar [ALIAS] üzerinden gelir. Dosya yolu (EXTRA_FILE) yalnız uygulama içinden
     * kabul edilir; dışarıdan gelen yol da yalnız paylaşılan depolamadaysa. Aksi halde Dosyam'ın tüm dosyalara erişim
     * izni başka bir uygulamanın, izni olmadığı dosyaları okumasına aracı olurdu.
     */
    private fun readSource(intent: Intent): DocumentSource? {
        val internal = intent.component?.className == DocumentViewerActivity::class.java.name
        if (internal) intent.getStringExtra(EXTRA_FILE)?.let { path -> return File(path).let { DocumentSource(it.name, it, null, size = it.length()) } }
        val uri = intent.data ?: return null
        val mime = intent.type ?: runCatching { contentResolver.getType(uri) }.getOrNull()
        val roots = storageVolumes(this).map { it.root.path }
        resolveFile(this, uri)?.canonicalFile?.takeIf { isUnderRoots(it.path, roots) }
            ?.let { return DocumentSource(it.name, it, null, mime, it.length()) }
        if (uri.scheme != "content") return null
        val (name, size) = runCatching {
            contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) to (if (c.isNull(1)) null else c.getLong(1)) else null
            }
        }.getOrNull() ?: (null to null)
        return DocumentSource(name ?: str(R.string.doc_untitled), null, uri, mime, size)
    }

    private fun uriOf(source: DocumentSource): Uri =
        source.file?.let { FileProvider.getUriForFile(this, "$packageName.files", it) } ?: source.uri!!

    private fun openWith(source: DocumentSource) = start(
        Intent.createChooser(
            Intent(Intent.ACTION_VIEW).setDataAndType(uriOf(source), source.mime ?: contentResolver.getType(uriOf(source)) ?: "*/*")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
            str(R.string.open_with),
        ).putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(ComponentName(this, ALIAS))), // kendimizi önermeyelim
    )

    private fun share(source: DocumentSource) = start(
        Intent.createChooser(
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uriOf(source)).setType(contentResolver.getType(uriOf(source)) ?: "*/*")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
            str(R.string.share),
        ),
    )

    private fun start(intent: Intent) = try {
        startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(this, str(R.string.no_app_for_doc), Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val EXTRA_FILE = "file"
        /** Manifest'teki dışa açık takma ad (dış uygulamaların str(R.string.open_with) girişi). */
        private const val ALIAS = "com.dosyam.app.docs.BelgeAc"

        fun intent(context: Context, file: File): Intent =
            Intent(context, DocumentViewerActivity::class.java).putExtra(EXTRA_FILE, file.path)
    }
}

@Composable
private fun DocumentScreen(source: DocumentSource, onBack: () -> Unit, onShare: () -> Unit, onOpenWith: () -> Unit) {
    val type = docTypeFor(source.name, source.mime)
    val office = type == DocType.WORD || type == DocType.EXCEL || type == DocType.POWERPOINT
    var error by remember {
        mutableStateOf(
            when {
                type == null -> str(R.string.doc_type_unsupported)
                office && (source.size ?: 0) > OFFICE_SIZE_LIMIT -> str(R.string.doc_too_big)
                else -> null
            },
        )
    }
    var loading by remember { mutableStateOf(type != DocType.TEXT) }
    if (office) {
        // Kütüphane hiç yanıt vermezse sonsuza dek "hazırlanıyor" kalmasın.
        LaunchedEffect(Unit) {
            delay(60_000)
            if (loading && error == null) error = str(R.string.doc_prepare_failed)
        }
    }
    var pageCount by remember { mutableIntStateOf(0) }
    var goToPage by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    // Kaydırırken her karede değil, yalnız sayfa değişince yeniden çizilsin.
    val currentPage by remember { derivedStateOf { listState.firstVisibleItemIndex + 1 } }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, str(R.string.back)) }
            Column(Modifier.weight(1f)) {
                Text(source.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                if (type == DocType.PDF && pageCount > 0) {
                    Text(
                        "$currentPage / $pageCount",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            if (type == DocType.PDF && pageCount > 1) TextButton(onClick = { goToPage = true }) { Text(str(R.string.go_to_page)) }
            IconButton(onClick = onShare) { Icon(Icons.Rounded.Share, str(R.string.share)) }
            IconButton(onClick = onOpenWith) { Icon(Icons.AutoMirrored.Rounded.OpenInNew, str(R.string.open_with)) }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            val message = error
            when {
                message != null -> ErrorBox(message, onOpenWith)
                type == DocType.PDF -> PdfViewer(source, listState, onPageCount = { pageCount = it; loading = false }, onError = { error = it })
                type == DocType.TEXT -> {
                    val context = androidx.compose.ui.platform.LocalContext.current
                    val content by produceState<Pair<List<String>, Boolean>?>(null, source) {
                        value = try {
                            withContext(Dispatchers.IO) {
                                val (text, truncated) = source.open(context).use { input -> decodeTextPreview(readUpTo(input, TEXT_PREVIEW_LIMIT + 4)) }
                                splitForDisplay(text) to truncated
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            error = if (e is SecurityException) str(R.string.doc_no_access) else str(R.string.file_unreadable)
                            null
                        }
                    }
                    content?.let { (lines, truncated) -> TextViewer(lines, truncated) } ?: CircularProgressIndicator(Modifier.align(Alignment.Center))
                }
                type != null -> OfficeViewer(
                    source, type,
                    onReady = { loading = false },
                    onError = { if (error == null) error = str(R.string.doc_open_in_app_failed) },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            if (loading && error == null && type != DocType.TEXT) {
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator()
                    Text(str(R.string.doc_preparing), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    if (goToPage) {
        NameDialog(str(R.string.go_to_page), "", str(R.string.go), onConfirm = { text ->
            val n = text.trim().toIntOrNull()
            if (n == null || n < 1 || n > pageCount) str(R.string.page_range_hint, pageCount)
            else { scope.launch { listState.scrollToItem(n - 1) }; null }
        }) { goToPage = false }
    }
}

@Composable
private fun ErrorBox(message: String, onOpenWith: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(message, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Button(shape = androidx.compose.material3.MaterialTheme.shapes.small, onClick = onOpenWith) { Text(str(R.string.open_in_other_app)) }
    }
}
