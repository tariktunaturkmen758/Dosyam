package com.dosyam.app.ui.pdf

import com.dosyam.app.core.i18n.plural
import com.dosyam.app.core.i18n.str
import com.dosyam.app.R
import android.graphics.Bitmap
import android.graphics.Color as AColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.dosyam.app.core.pdf.PageEdit
import com.dosyam.app.ui.theme.DosyamColors
import com.dosyam.app.ui.theme.Hairline
import com.dosyam.app.ui.theme.MetaText
import com.dosyam.app.ui.theme.ScreenHeader
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import java.util.concurrent.Executors

/** Sayfa küçük resimleri. PdfRenderer iş parçacığı güvenli değil: her şey tek iş parçacığında. */
class PdfPageRenderer(file: File) : Closeable {
    private val executor = Executors.newSingleThreadExecutor()
    private val dispatcher = executor.asCoroutineDispatcher()
    private val fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer = PdfRenderer(fd)
    val pageCount: Int = renderer.pageCount

    suspend fun render(index: Int, width: Int): ImageBitmap? = withContext(dispatcher) {
        runCatching {
            renderer.openPage(index).use { p ->
                val h = (p.height.toLong() * width / p.width).toInt().coerceAtLeast(1)
                val bmp = Bitmap.createBitmap(width, h, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(AColor.WHITE)
                p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bmp.asImageBitmap()
            }
        }.getOrNull()
    }

    override fun close() {
        executor.execute {
            runCatching { renderer.close() }
            runCatching { fd.close() }
        }
        executor.shutdown()
    }
}

enum class PagesMode { MANAGE, SPLIT }

/**
 * Sayfa ızgarası. MANAGE: sırala (sol/sağ), döndür, sil → yeni dosya olarak kaydet.
 * SPLIT: sayfaları seç → seçilenlerden yeni PDF, ya da her sayfayı ayrı PDF.
 */
@Composable
fun PdfPagesEditor(
    file: File,
    mode: PagesMode,
    onBack: () -> Unit,
    onSave: (List<PageEdit>) -> Unit,
    onSplitAll: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val renderer = remember(file) { runCatching { PdfPageRenderer(file) } }
    DisposableEffect(renderer) { onDispose { renderer.getOrNull()?.close() } }
    val r = renderer.getOrNull()
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(if (mode == PagesMode.MANAGE) str(R.string.pdf_manage_pages) else str(R.string.pdf_split), onBack, subtitle = file.name)
        Hairline()
        if (r == null) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(str(R.string.pdf_open_failed), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            return
        }
        val pages = remember(file) { mutableStateListOf<PageEdit>().apply { addAll((0 until r.pageCount).map { PageEdit(it) }) } }
        val selected = remember(file) { mutableStateListOf<Int>() }
        val changed = pages.size != r.pageCount || pages.withIndex().any { (i, p) -> p.index != i || p.rotate % 360 != 0 }

        LazyVerticalGrid(
            GridCells.Adaptive(150.dp),
            Modifier.weight(1f),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            itemsIndexed(pages, key = { _, p -> p.index }) { pos, page ->
                val isSel = page.index in selected
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(0.75f).clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .then(if (isSel) Modifier.border(3.dp, DosyamColors.accentFill, RoundedCornerShape(8.dp)) else Modifier)
                            .clickable(enabled = mode == PagesMode.SPLIT) { if (isSel) selected.remove(page.index) else selected.add(page.index) },
                        contentAlignment = Alignment.Center,
                    ) {
                        val thumb by produceState<ImageBitmap?>(null, page.index) { value = r.render(page.index, 300) }
                        val t = thumb
                        if (t == null) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                        else Image(t, str(R.string.page_n, page.index + 1), Modifier.fillMaxSize().padding(6.dp).rotate(page.rotate.toFloat()), contentScale = ContentScale.Fit)
                        if (isSel) {
                            Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp).background(DosyamColors.accentFill, RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Check, str(R.string.selected), Modifier.size(16.dp), tint = DosyamColors.onAccentFill)
                            }
                        }
                    }
                    Text("${pos + 1}" + if (page.index != pos) "  " + str(R.string.pdf_old_page, page.index + 1) else "", style = MetaText.small, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (mode == PagesMode.MANAGE) {
                        Row {
                            IconButton(onClick = { pages.add(pos - 1, pages.removeAt(pos)) }, enabled = pos > 0) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, str(R.string.move_earlier))
                            }
                            IconButton(onClick = { pages[pos] = page.copy(rotate = (page.rotate + 90) % 360) }) { Icon(Icons.Rounded.RotateRight, str(R.string.rotate)) }
                            IconButton(onClick = { pages.removeAt(pos) }, enabled = pages.size > 1) { Icon(Icons.Rounded.Delete, str(R.string.delete_page)) }
                            IconButton(onClick = { pages.add(pos + 1, pages.removeAt(pos)) }, enabled = pos < pages.size - 1) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, str(R.string.move_later))
                            }
                        }
                    }
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.navigationBarsPadding()) {
                Hairline()
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (mode == PagesMode.MANAGE) {
                        Text(if (changed) plural(R.plurals.pdf_pages_original_kept, pages.size, pages.size) else str(R.string.pdf_pages_hint), style = MetaText.small,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        Button(onClick = { onSave(pages.toList()) }, enabled = changed) { Text(str(R.string.pdf_save_new)) }
                    } else {
                        OutlinedButton(onClick = onSplitAll, enabled = r.pageCount > 1) { Text(str(R.string.pdf_each_page)) }
                        Button(
                            onClick = { onSave(pages.filter { it.index in selected }) },
                            enabled = selected.isNotEmpty(),
                            modifier = Modifier.weight(1f),
                        ) { Text(if (selected.isEmpty()) str(R.string.select_pages) else plural(R.plurals.pdf_from_n_pages, selected.size, selected.size)) }
                    }
                }
                if (mode == PagesMode.SPLIT) {
                    TextButton(onClick = { if (selected.size == pages.size) selected.clear() else { selected.clear(); selected.addAll(pages.map { it.index }) } },
                        modifier = Modifier.padding(start = 8.dp)) { Text(if (selected.size == pages.size) str(R.string.clear_selection) else str(R.string.select_all)) }
                }
            }
        }
    }
}
