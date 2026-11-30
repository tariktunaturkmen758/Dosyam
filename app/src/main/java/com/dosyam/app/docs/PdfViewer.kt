package com.dosyam.app.docs

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import me.saket.telephoto.zoomable.rememberZoomableState
import me.saket.telephoto.zoomable.zoomable

/** Belgeye erişim izni yok (ör. dış uygulamanın verdiği geçici izin düşmüş). */
class DocumentAccessDenied : Exception()

/**
 * PdfRenderer iş parçacığı güvenli değil ve açık bir sayfa varken kapatılırsa çöker: tüm erişim (kapatma dahil)
 * tek kilitle. Çizilen sayfalar sınırlı bir önbellekte.
 */
class PdfDocument(source: DocumentSource, context: android.content.Context) : AutoCloseable {
    private val fd = try {
        source.openFd(context)
    } catch (e: SecurityException) {
        throw DocumentAccessDenied()
    }
    private val renderer = try {
        PdfRenderer(fd)
    } catch (e: Exception) {
        fd.close()
        throw e
    }
    private val lock = Mutex()
    @Volatile private var closed = false
    private val cache = object : LruCache<String, Bitmap>(64 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    val pageCount: Int = renderer.pageCount

    private suspend fun <T> locked(block: () -> T): T = lock.withLock {
        withContext(Dispatchers.IO) {
            if (closed) throw CancellationException(str(R.string.pdf_closed))
            block()
        }
    }

    /** Sayfaların en/boy oranları (yer tutucular doğru yükseklikte olsun diye). */
    suspend fun aspects(): List<Float> = locked {
        (0 until pageCount).map { i -> renderer.openPage(i).use { it.width.toFloat() / it.height } }
    }

    suspend fun render(index: Int, widthPx: Int): Bitmap = cache.get("$index@$widthPx") ?: locked {
        renderer.openPage(index).use { page ->
            val (w, h) = pageBitmapSize(widthPx, page.width, page.height)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(Color.WHITE)
            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            cache.put("$index@$widthPx", bmp)
            bmp
        }
    }

    /** Ana iş parçacığından çağrılır; çizim sürüyorsa bitmesini arka planda bekleyip öyle kapatır. */
    override fun close() {
        closed = true
        cache.evictAll()
        CoroutineScope(Dispatchers.IO).launch {
            lock.withLock {
                renderer.close()
                fd.close()
            }
        }
    }
}

/** İptal dışındaki her hatayı (bellek yetmezliği dahil) sonuç olarak döndürür. */
private suspend fun <T> attempt(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (t: Throwable) {
    Result.failure(t)
}

/**
 * PDF: sayfalar dikey listede, yalnız görünürken çizilir; her sayfa iki parmakla yakınlaştırılır.
 * Açılamazsa (şifreli/bozuk/izin yok) [onError] çağrılır; tek bir sayfa çizilemezse yalnız o sayfada uyarı.
 */
@Composable
fun PdfViewer(source: DocumentSource, state: LazyListState, onPageCount: (Int) -> Unit, onError: (String) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var doc by remember { mutableStateOf<PdfDocument?>(null) }
    var aspects by remember { mutableStateOf<List<Float>>(emptyList()) }
    DisposableEffect(source) {
        val opened = runCatching { PdfDocument(source, context) }
        opened.onSuccess { doc = it; onPageCount(it.pageCount) }
            .onFailure { e ->
                onError(
                    when (e) {
                        is DocumentAccessDenied -> str(R.string.doc_no_access_reopen)
                        is SecurityException -> str(R.string.pdf_encrypted)
                        else -> str(R.string.pdf_damaged)
                    },
                )
            }
        onDispose { opened.getOrNull()?.close() }
    }
    LaunchedEffect(doc) { doc?.let { d -> attempt { d.aspects() }.onSuccess { aspects = it } } }
    val d = doc ?: return
    BoxWithConstraints(modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0xFF111111))) {
        val widthPx = with(LocalDensity.current) { (maxWidth - 16.dp).roundToPx() }.coerceIn(320, 1600)
        LazyColumn(
            state = state,
            contentPadding = PaddingValues(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(d.pageCount) { index ->
                val aspect = aspects.getOrNull(index) ?: (1f / 1.414f)
                val page by produceState<Result<Bitmap>?>(null, d, index, widthPx) { value = attempt { d.render(index, widthPx) } }
                Box(
                    Modifier.fillMaxWidth().aspectRatio(aspect).background(androidx.compose.ui.graphics.Color.White, RoundedCornerShape(2.dp))
                        .zoomable(rememberZoomableState()),
                    contentAlignment = Alignment.Center,
                ) {
                    val result = page
                    val bitmap = result?.getOrNull()
                    when {
                        bitmap != null -> Image(bitmap.asImageBitmap(), str(R.string.page_n, index + 1), Modifier.fillMaxSize())
                        result != null -> Text(str(R.string.page_render_failed, index + 1), color = androidx.compose.ui.graphics.Color.DarkGray)
                        else -> CircularProgressIndicator(Modifier.padding(24.dp))
                    }
                }
            }
        }
    }
}
