package com.dosyam.app.ui.files

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import coil3.asImage
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.key.Keyer
import coil3.request.Options
import java.io.File

/** Belge türünün etiketi ve rengi: Word "W" mavi, Excel "X" yeşil, PowerPoint "P" turuncu… */
fun docBadge(extension: String): Pair<String, Long> = when (extension.lowercase()) {
    "doc", "docx", "odt", "rtf" -> "W" to 0xFF2B579A
    "xls", "xlsx", "ods", "csv" -> "X" to 0xFF217346
    "ppt", "pptx", "odp" -> "P" to 0xFFD24726
    "pdf" -> "PDF" to 0xFFC9443A
    "txt", "log", "md" -> "TXT" to 0xFF607D8B
    "html", "htm", "xml", "json" -> extension.uppercase().take(4) to 0xFF8E5CC9
    "epub" -> "EPUB" to 0xFF6D4C41
    "" -> "?" to 0xFF9E9E9E
    else -> extension.uppercase().take(4) to 0xFF9E9E9E
}

/** Kâğıt biçimli renkli etiket; yazı boyutu kutuya göre. */
@Composable
fun DocBadge(extension: String, modifier: Modifier = Modifier) {
    val (label, color) = docBadge(extension)
    BoxWithConstraints(modifier.clip(RoundedCornerShape(15)).background(androidx.compose.ui.graphics.Color(color)), contentAlignment = Alignment.Center) {
        val size = with(LocalDensity.current) { (maxWidth * if (label.length <= 1) 0.5f else 0.26f).toSp() }
        Text(label, color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.Bold, fontSize = size, maxLines = 1, overflow = TextOverflow.Clip)
    }
}

/** Coil modeli: PDF'in ilk sayfasının küçük resmi. */
data class PdfThumb(val file: File)

class PdfThumbFetcher(private val data: PdfThumb) : Fetcher {
    override suspend fun fetch(): FetchResult {
        val bitmap = ParcelFileDescriptor.open(data.file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { renderer ->
                renderer.openPage(0).use { page ->
                    val width = 240
                    val height = (width.toLong() * page.height / page.width).toInt().coerceIn(1, 480)
                    Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
                        it.eraseColor(Color.WHITE)
                        page.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    }
                }
            }
        }
        return ImageFetchResult(bitmap.asImage(), isSampled = true, dataSource = DataSource.DISK)
    }

    class Factory : Fetcher.Factory<PdfThumb> {
        override fun create(data: PdfThumb, options: Options, imageLoader: coil3.ImageLoader): Fetcher = PdfThumbFetcher(data)
    }
}

class PdfThumbKeyer : Keyer<PdfThumb> {
    override fun key(data: PdfThumb, options: Options): String = "pthumb:${data.file.path}:${data.file.lastModified()}"
}
