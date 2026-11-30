package com.dosyam.app.ui.image

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Share
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dosyam.app.core.open.FileOpener
import com.dosyam.app.core.ops.FileOp
import com.dosyam.app.core.ops.OperationQueue
import com.dosyam.app.ui.files.DeleteDialog
import com.dosyam.app.ui.files.DetailsDialog
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage
import java.io.File

/** Silinen resimden sonra gösterilecek sıra; liste boşalırsa null (görüntüleyici kapanır). */
fun indexAfterDelete(index: Int, sizeBefore: Int): Int? =
    if (sizeBefore <= 1) null else minOf(index, sizeBefore - 2)

@Composable
fun ImageViewerScreen(
    images: List<File>,
    startIndex: Int,
    useTrash: Boolean,
    opener: FileOpener,
    queue: OperationQueue,
    onEdit: (File) -> Unit,
    readOnly: Boolean = false,
    onClose: () -> Unit,
) {
    val list = remember(images) { mutableStateListOf(*images.toTypedArray()) }
    val pager = rememberPagerState(initialPage = startIndex.coerceIn(0, (images.size - 1).coerceAtLeast(0))) { list.size }
    var barsVisible by remember { mutableStateOf(true) }
    var deleting by remember { mutableStateOf(false) }
    var details by remember { mutableStateOf<File?>(null) }
    var jumpTo by remember { mutableStateOf<Int?>(null) }
    var muted by remember { mutableStateOf(false) }
    LaunchedEffect(jumpTo) { jumpTo?.let { pager.scrollToPage(it); jumpTo = null } }

    val current = list.getOrNull(pager.currentPage)
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (list.isNotEmpty()) {
            // Komşu sayfalar önceden çözülür: kaydırırken resim/küçük resim hazır olur.
            HorizontalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1, key = { list[it].path }) { page ->
                val file = list[page]
                if (isVideo(file)) {
                    // Oynatıcı sayfa yerine oturunca (settledPage) kurulur/kapanır; currentPage kaydırmanın ortasında
                    // değiştiğinden oynatıcı tam parmak hareket ederken kurulup takılmaya yol açıyordu.
                    VideoPage(file, active = page == pager.settledPage, muted = muted, onTap = { barsVisible = !barsVisible })
                } else {
                    ZoomableAsyncImage(
                        model = file,
                        contentDescription = file.name,
                        modifier = Modifier.fillMaxSize(),
                        onClick = { barsVisible = !barsVisible },
                    )
                }
            }
        }
        AnimatedVisibility(barsVisible, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.TopCenter)) {
            Row(
                Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.55f)).statusBarsPadding().padding(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, str(R.string.back), tint = Color.White) }
                Column(Modifier.weight(1f)) {
                    Text(current?.name ?: "", color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1,
                        overflow = TextOverflow.MiddleEllipsis)
                    Text("${pager.currentPage + 1} / ${list.size}", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        AnimatedVisibility(barsVisible, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.align(Alignment.BottomCenter)) {
            Column(
                Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.55f)).navigationBarsPadding().padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
            if (current != null && isVideo(current)) {
                // Samsung'daki gibi: önizleme burada oynar, tam oynatıcı (sonraki/önceki, altyazı…) bu düğmeyle.
                Button(shape = androidx.compose.material3.MaterialTheme.shapes.small, onClick = { opener.playVideo(current, list.filter(::isVideo)) }) {
                    Icon(Icons.Rounded.PlayArrow, null)
                    Spacer(Modifier.width(6.dp))
                    Text(str(R.string.play_video))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                if (current != null && isVideo(current)) {
                    IconButton(onClick = { muted = !muted }) {
                        Icon(if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp, if (muted) str(R.string.unmute) else str(R.string.mute), tint = Color.White)
                    }
                }
                IconButton(onClick = { current?.let { opener.share(listOf(it)) } }) { Icon(Icons.Rounded.Share, str(R.string.share), tint = Color.White) }
                if (current != null && !readOnly) {
                    IconButton(onClick = { if (isVideo(current)) opener.editVideo(current) else onEdit(current) }) { Icon(Icons.Rounded.Edit, str(R.string.edit), tint = Color.White) }
                }
                if (!readOnly) IconButton(onClick = { deleting = true }) { Icon(Icons.Rounded.Delete, str(R.string.delete), tint = Color.White) }
                IconButton(onClick = { details = current }) { Icon(Icons.Rounded.Info, str(R.string.details), tint = Color.White) }
            }
            }
        }
    }

    if (deleting && current != null) {
        DeleteDialog(1, useTrash, onDelete = { permanent ->
            val index = pager.currentPage
            val sizeBefore = list.size
            queue.enqueue(if (permanent) FileOp.DeletePermanently(listOf(current)) else FileOp.MoveToTrash(listOf(current)))
            list.removeAt(index)
            val next = indexAfterDelete(index, sizeBefore)
            if (next == null) onClose() else jumpTo = next
        }) { deleting = false }
    }
    details?.let { DetailsDialog(it) { details = null } }
}
