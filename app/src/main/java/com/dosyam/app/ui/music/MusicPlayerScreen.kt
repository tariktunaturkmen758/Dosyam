package com.dosyam.app.ui.music

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import androidx.compose.foundation.layout.width
import android.content.ComponentName
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.dosyam.app.player.MusicService
import com.dosyam.app.player.formatTime
import com.dosyam.app.ui.nav.bottomContentPadding
import kotlinx.coroutines.delay

private data class MusicUi(
    val title: String = "",
    val artist: String = "",
    val artwork: ByteArray? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val index: Int = 0,
    val queue: List<String> = emptyList(),
)

/**
 * Müzik çalar. [uris] boşsa yalnızca çalmakta olana bağlanır (bildirimden açılış);
 * doluysa yeni liste [index]'ten başlatılır.
 */
@Composable
fun MusicPlayerScreen(uris: List<String>, titles: List<String>, index: Int, isNewRequest: () -> Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    var controller by remember { mutableStateOf<MediaController?>(null) }
    var ui by remember { mutableStateOf(MusicUi()) }
    var seeking by remember { mutableStateOf<Float?>(null) }

    DisposableEffect(Unit) {
        val token = SessionToken(context, ComponentName(context, MusicService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener({
            // Bağlantı kurulmadan ekrandan çıkıldıysa future iptal edilmiştir.
            val c = runCatching { future.get() }.getOrNull() ?: return@addListener
            controller = c
            if (uris.isNotEmpty() && isNewRequest()) {
                c.setMediaItems(
                    uris.mapIndexed { i, u ->
                        MediaItem.Builder().setUri(Uri.parse(u)).setMediaId(u)
                            .setMediaMetadata(MediaMetadata.Builder().setTitle(titles.getOrNull(i)).build()).build()
                    },
                    index, 0,
                )
                c.prepare()
                c.play()
            }
        }, ContextCompat.getMainExecutor(context))
        onDispose { MediaController.releaseFuture(future) }
    }
    // Durum yoklaması (yarım saniyede bir).
    LaunchedEffect(controller) {
        val c = controller ?: return@LaunchedEffect
        while (true) {
            val md = c.mediaMetadata
            ui = MusicUi(
                title = md.title?.toString() ?: "",
                artist = md.artist?.toString() ?: "",
                artwork = md.artworkData,
                isPlaying = c.isPlaying,
                positionMs = c.currentPosition,
                durationMs = c.duration.coerceAtLeast(0),
                index = c.currentMediaItemIndex,
                queue = (0 until c.mediaItemCount).map { c.getMediaItemAt(it).mediaMetadata.title?.toString() ?: "" },
            )
            delay(500)
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = bottomContentPadding()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, str(R.string.back)) }
                Text(str(R.string.now_playing), style = MaterialTheme.typography.titleLarge)
            }
        }
        item {
            val art = remember(ui.artwork) { ui.artwork?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() } }
            Box(
                Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                if (art != null) Image(art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else Icon(Icons.Rounded.MusicNote, null, Modifier.size(120.dp), tint = com.dosyam.app.ui.theme.DosyamColors.categoryColor(com.dosyam.app.core.model.FileKind.AUDIO))
            }
        }
        item {
            Column {
                Text(ui.title, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (ui.artist.isNotEmpty()) Text(ui.artist, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            val c = controller
            val fraction = seeking ?: if (ui.durationMs > 0) ui.positionMs.toFloat() / ui.durationMs else 0f
            Column {
                Slider(fraction.coerceIn(0f, 1f), onValueChange = { seeking = it }, onValueChangeFinished = {
                    seeking?.let { c?.seekTo((it * ui.durationMs).toLong()) }
                    seeking = null
                })
                Row {
                    Text(formatTime(ui.positionMs), style = com.dosyam.app.ui.theme.MetaText.small, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.weight(1f))
                    Text(formatTime(ui.durationMs), style = com.dosyam.app.ui.theme.MetaText.small, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { c?.seekToPreviousMediaItem() }, modifier = Modifier.size(64.dp)) {
                        Icon(Icons.Rounded.SkipPrevious, str(R.string.previous), Modifier.size(40.dp))
                    }
                    Box(
                        Modifier.size(76.dp).background(com.dosyam.app.ui.theme.DosyamColors.accentFill, RoundedCornerShape(18.dp))
                            .clickable { c?.let { if (it.isPlaying) it.pause() else it.play() } },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(if (ui.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (ui.isPlaying) str(R.string.pause) else str(R.string.play),
                            Modifier.size(44.dp), tint = com.dosyam.app.ui.theme.DosyamColors.onAccentFill)
                    }
                    IconButton(onClick = { c?.seekToNextMediaItem() }, modifier = Modifier.size(64.dp)) {
                        Icon(Icons.Rounded.SkipNext, str(R.string.next), Modifier.size(40.dp))
                    }
                }
            }
        }
        if (ui.queue.size > 1) {
            item { Text(str(R.string.up_next, ui.queue.size), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            itemsIndexed(ui.queue) { i, title ->
                val now = i == ui.index
                Column {
                    Row(Modifier.fillMaxWidth().clickable { controller?.seekTo(i, 0) }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("%02d".format(i + 1), style = com.dosyam.app.ui.theme.MetaText.body,
                            color = if (now) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(40.dp))
                        Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            fontWeight = if (now) androidx.compose.ui.text.font.FontWeight.SemiBold else null)
                    }
                    com.dosyam.app.ui.theme.Hairline()
                }
            }
        }
    }
}
