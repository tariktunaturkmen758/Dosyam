package com.dosyam.app.edit

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import com.dosyam.app.core.i18n.plural
import android.net.Uri
import android.view.TextureView
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.produceState
import android.graphics.Bitmap
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.media.MediaMetadataRetriever
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import coil3.compose.AsyncImage
import com.dosyam.app.core.model.Category
import com.dosyam.app.player.formatTime
import com.dosyam.app.ui.files.VideoThumb
import com.dosyam.app.ui.theme.Hairline
import com.dosyam.app.ui.theme.MetaText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.min

private val SPEEDS = listOf(0.5f, 1f, 1.5f, 2f)
private val RATIOS = listOf("1:1" to 1f, "4:5" to 4f / 5, "4:3" to 4f / 3, "16:9" to 16f / 9, "9:16" to 9f / 16)

/** Alt çubuktaki araçlar (fotoğraf düzenleyicideki gibi): her biri kendi panelini açar. */
private enum class VTool(val labelRes: Int, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    TRIM(R.string.tool_trim, Icons.Rounded.ContentCut), CROP(R.string.tool_crop, Icons.Rounded.Crop),
    ADJUST(R.string.tool_adjust, Icons.Rounded.Tune), FILTER(R.string.tool_filter, Icons.Rounded.AutoAwesome),
    AUDIO(R.string.tool_audio, Icons.Rounded.GraphicEq),
}

@Composable
fun VideoEditorScreen(
    file: File, meta: VideoMeta, onClose: () -> Unit,
    onExport: (VideoEdit, Map<String, VideoMeta>, Boolean, (File?) -> Unit) -> Unit, onCancelExport: () -> Unit, progress: () -> Int?,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val metas = remember { mutableStateMapOf(file.path to meta) }
    var edit by remember { mutableStateOf(VideoEdit(listOf(Clip(file.path, meta.durationMs)))) }
    var selected by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(true) }
    var exporting by remember { mutableStateOf<Int?>(null) }
    var askDiscard by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf<Category?>(null) }
    var tool by remember { mutableStateOf(VTool.TRIM) }
    var adjustKind by remember { mutableStateOf(AdjustKind.BRIGHTNESS) }
    var askSave by remember { mutableStateOf(false) }
    val clip = edit.clips[selected.coerceIn(edit.clips.indices)]

    val player = remember { ExoPlayer.Builder(context).build() }
    DisposableEffect(player) { onDispose { player.release() } }
    LaunchedEffect(clip.path) {
        player.setMediaItem(MediaItem.fromUri(Uri.fromFile(File(clip.path))))
        player.prepare()
        player.seekTo(clip.startMs)
    }
    LaunchedEffect(edit.muted, edit.speed, playing) {
        player.volume = if (edit.muted) 0f else 1f
        player.playbackParameters = PlaybackParameters(edit.speed)
        player.playWhenReady = playing
    }
    // Önizleme seçili klibin aralığında döner.
    LaunchedEffect(clip.path, clip.startMs, clip.endMs) {
        while (true) {
            val pos = player.currentPosition
            if (pos >= clip.endMs || pos < clip.startMs - 500) player.seekTo(clip.startMs)
            delay(100)
        }
    }
    // Müzik önizlemesi: ayrı oynatıcıda döngüyle.
    val music = edit.musicPath
    if (music != null) {
        val musicPlayer = remember(music) {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(Uri.fromFile(File(music)))); repeatMode = Player.REPEAT_MODE_ONE; prepare()
            }
        }
        DisposableEffect(musicPlayer) { onDispose { musicPlayer.release() } }
        LaunchedEffect(musicPlayer, playing, edit.speed) { musicPlayer.playWhenReady = playing }
    }
    LaunchedEffect(exporting != null) {
        while (exporting != null) {
            progress()?.let { exporting = it }
            delay(300)
        }
    }
    BackHandler { if (exporting == null) { if (edit.changed) askDiscard = true else onClose() } }

    // Çıktı karesi: ilk klibin boyutu, kullanıcının döndürmesi uygulanmış.
    val firstMeta = metas[edit.clips.first().path] ?: meta
    val (outW, outH) = displaySize(firstMeta.width, firstMeta.height, edit.rotation)

    Column(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (edit.changed) askDiscard = true else onClose() }) { Icon(Icons.Rounded.Close, str(R.string.close), tint = Color.White) }
            Column(Modifier.weight(1f)) {
                Text(file.name, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                Text(plural(R.plurals.clips_duration, edit.clips.size, edit.clips.size, formatTime(edit.outputDurationMs)), style = MetaText.small, color = Color.White.copy(alpha = 0.6f))
            }
            TextButton(onClick = { askSave = true }, enabled = exporting == null) { Text(str(R.string.save)) }
        }

        BoxWithConstraints(
            Modifier.weight(1f).fillMaxWidth().padding(12.dp).clickable(remember { MutableInteractionSource() }, null) { playing = !playing },
            contentAlignment = Alignment.Center,
        ) {
            val density = LocalDensity.current
            val scale = min(constraints.maxWidth / outW.toFloat(), constraints.maxHeight / outH.toFloat())
            val boxW = with(density) { (outW * scale).toDp() }
            val boxH = with(density) { (outH * scale).toDp() }
            val quarter = edit.rotation % 180 != 0
            Box(Modifier.size(boxW, boxH), contentAlignment = Alignment.Center) {
                // Kare döndürülmeden önceki yönde çizilir, sonra döndürülür; seçili klip karenin içine sığdırılır
                // (birleştirmede farklı boyutlu klipler dışa aktarımda da böyle, kenarları siyah).
                val frameW = if (quarter) boxH else boxW
                val frameH = if (quarter) boxW else boxH
                Box(Modifier.requiredSize(frameW, frameH).graphicsLayer { rotationZ = edit.rotation.toFloat() }.background(Color.Black), contentAlignment = Alignment.Center) {
                    val m = metas[clip.path] ?: meta
                    val s = min(frameW.value / m.width, frameH.value / m.height)
                    AndroidView(
                        factory = { TextureView(it).also(player::setVideoTextureView) },
                        // Renk önizlemesi fotoğraftaki matrisin aynısı; dışa aktarımda renk tablosuna çevrilir.
                        update = { tv ->
                            tv.setLayerPaint(if (edit.colored) Paint().apply { colorFilter = ColorMatrixColorFilter(colorMatrixOf(edit.adjust, edit.filter)) } else null)
                        },
                        modifier = Modifier.requiredSize((m.width * s).dp, (m.height * s).dp),
                        onRelease = { player.clearVideoTextureView(it) },
                    )
                }
                if (edit.crop != CropRect()) {
                    CropOverlay(edit.crop, edit.cropAspect, outW.toFloat() / outH, onChange = { edit = edit.copy(crop = it) }, onDone = {})
                }
                if (!playing) Icon(Icons.Rounded.PlayArrow, str(R.string.play_v), tint = Color.White, modifier = Modifier.size(64.dp))
            }
        }

        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            Box(Modifier.fillMaxWidth().heightIn(min = 150.dp), contentAlignment = Alignment.Center) {
                when (tool) {
                    VTool.TRIM -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ClipStrip(edit, selected, onSelect = { selected = it }, onAdd = { picking = Category.VIDEOS })
                        if (edit.clips.size > 1) {
                            Row(Modifier.padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(str(R.string.clip_n, selected + 1), style = MetaText.small, color = Color.White.copy(alpha = 0.7f), modifier = Modifier.weight(1f).padding(start = 4.dp))
                                IconButton(onClick = { edit = edit.moved(selected, -1); selected = (selected - 1).coerceAtLeast(0) }, enabled = selected > 0) {
                                    Icon(Icons.Rounded.ChevronLeft, str(R.string.move_left), tint = Color.White)
                                }
                                IconButton(onClick = { edit = edit.moved(selected, 1); selected = (selected + 1).coerceAtMost(edit.clips.lastIndex) }, enabled = selected < edit.clips.lastIndex) {
                                    Icon(Icons.Rounded.ChevronRight, str(R.string.move_right), tint = Color.White)
                                }
                                TextButton(onClick = { edit = edit.removed(selected); selected = selected.coerceAtMost(edit.clips.lastIndex) }) { Text(str(R.string.remove)) }
                            }
                        }
                        Column(Modifier.padding(horizontal = 16.dp)) {
                            Row(Modifier.fillMaxWidth()) {
                                Text(formatTime(clip.startMs), style = MetaText.small, color = Color.White)
                                Text(str(R.string.duration_selected, formatTime(clip.lengthMs)), style = MetaText.small, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f))
                                Text(formatTime(clip.endMs), style = MetaText.small, color = Color.White)
                            }
                            var lastStart by remember(clip.path) { mutableFloatStateOf(clip.startMs.toFloat()) }
                            RangeSlider(
                                value = clip.startMs.toFloat()..clip.endMs.toFloat(),
                                onValueChange = { r ->
                                    val start = r.start.toLong(); val end = r.endInclusive.toLong().coerceAtLeast(start + 500).coerceAtMost(clip.durationMs)
                                    player.seekTo(if (r.start != lastStart) start else end) // oynayan tutamacın karesi
                                    lastStart = r.start
                                    edit = edit.withClip(selected, clip.copy(startMs = start, endMs = end))
                                },
                                onValueChangeFinished = { player.seekTo(clip.startMs) },
                                valueRange = 0f..clip.durationMs.toFloat(),
                            )
                        }
                    }
                    VTool.CROP -> Column {
                        ChipRow(str(R.string.tool_crop)) {
                            IconButton(onClick = { edit = edit.rotated() }) { Icon(Icons.Rounded.RotateRight, str(R.string.rotate), tint = Color.White) }
                            val full = edit.crop == CropRect()
                            FilterChip(full, { edit = edit.copy(crop = CropRect(), cropAspect = null) }, label = { Text(str(R.string.filter_none)) })
                            FilterChip(!full && edit.cropAspect == null, {
                                edit = edit.copy(cropAspect = null, crop = if (full) CropRect(0.1f, 0.1f, 0.9f, 0.9f) else edit.crop)
                            }, label = { Text(str(R.string.crop_free)) })
                            RATIOS.forEach { (label, r) ->
                                FilterChip(!full && edit.cropAspect == r, { edit = edit.copy(cropAspect = r, crop = cropForAspect(outW, outH, r)) }, label = { Text(label, style = MetaText.small) })
                            }
                        }
                    }
                    VTool.ADJUST -> Box(Modifier.padding(horizontal = 12.dp)) {
                        AdjustPanel(adjustKind, edit.adjust, onKind = { adjustKind = it }, onChange = { edit = edit.copy(adjust = it) }, onDone = {})
                    }
                    VTool.FILTER -> {
                        val frame by produceState<Bitmap?>(null, clip.path) { value = withContext(Dispatchers.IO) { frameAt(clip.path, clip.startMs) } }
                        frame?.let { f -> Box(Modifier.padding(horizontal = 12.dp)) { FilterPanel(f, edit.filter) { edit = edit.copy(filter = it) } } }
                    }
                    VTool.AUDIO -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { edit = edit.copy(muted = !edit.muted) }) {
                                Icon(if (edit.muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                    if (edit.muted) str(R.string.video_unmute) else str(R.string.video_mute), tint = Color.White)
                            }
                            if (music == null) {
                                TextButton(onClick = { picking = Category.AUDIO }) {
                                    Icon(Icons.Rounded.MusicNote, null); Spacer(Modifier.width(4.dp)); Text(str(R.string.add_music))
                                }
                            } else {
                                Icon(Icons.Rounded.MusicNote, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 8.dp))
                                Text(File(music).nameWithoutExtension, color = Color.White, style = MaterialTheme.typography.bodyMedium, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false).padding(start = 4.dp))
                                IconButton(onClick = { edit = edit.copy(musicPath = null) }) { Icon(Icons.Rounded.Close, str(R.string.remove_music), tint = Color.White) }
                            }
                        }
                        ChipRow(str(R.string.speed)) {
                            SPEEDS.forEach { s -> FilterChip(edit.speed == s, { edit = edit.copy(speed = s) }, label = { Text(if (s % 1f == 0f) "${s.toInt()}×" else "$s×", style = MetaText.small) }) }
                        }
                    }
                }
            }
            Hairline()
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                VTool.entries.forEach { t ->
                    val on = t == tool
                    Column(
                        Modifier.clip(RoundedCornerShape(12.dp)).clickable { tool = t }.padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val c = if (on) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.75f)
                        Icon(t.icon, null, tint = c)
                        Text(str(t.labelRes), color = c, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }

    picking?.let { cat ->
        MediaPickerDialog(
            if (cat == Category.AUDIO) str(R.string.pick_music) else str(R.string.add_clip), cat,
            exclude = if (cat == Category.VIDEOS) edit.clips.map { it.path }.toSet() else emptySet(),
            onPick = { picked ->
                picking = null
                if (cat == Category.AUDIO) edit = edit.copy(musicPath = picked.path)
                else scope.launch {
                    val m = withContext(Dispatchers.IO) { readVideoMeta(picked) }
                    if (m == null) Toast.makeText(context, str(R.string.clip_add_failed), Toast.LENGTH_SHORT).show()
                    else {
                        metas[picked.path] = m
                        edit = edit.copy(clips = edit.clips + Clip(picked.path, m.durationMs))
                        selected = edit.clips.lastIndex
                    }
                }
            },
            onDismiss = { picking = null },
        )
    }
    exporting?.let { p ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text(str(R.string.video_saving)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinearProgressIndicator(progress = { p / 100f }, modifier = Modifier.fillMaxWidth())
                    Text("%$p", style = MetaText.body)
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { onCancelExport(); exporting = null }) { Text(str(R.string.cancel)) } },
        )
    }
    if (askSave) {
        fun export(instagram: Boolean) {
            askSave = false
            playing = false
            exporting = 0
            onExport(edit, metas.toMap(), instagram) { out ->
                exporting = null
                Toast.makeText(context, if (out != null) str(R.string.saved_as, out.name) else str(R.string.video_save_failed), Toast.LENGTH_LONG).show()
                if (out != null) onClose()
            }
        }
        AlertDialog(
            onDismissRequest = { askSave = false },
            title = { Text(str(R.string.save_video_how)) },
            text = { Text(str(R.string.instagram_video_hint), style = MaterialTheme.typography.bodySmall) },
            confirmButton = { TextButton(onClick = { export(instagram = true) }) { Text(str(R.string.save_instagram)) } },
            dismissButton = { TextButton(onClick = { export(instagram = false) }, enabled = edit.changed) { Text(str(R.string.save_normal)) } },
        )
    }
    if (askDiscard) {
        AlertDialog(
            onDismissRequest = { askDiscard = false },
            title = { Text(str(R.string.unsaved_title)) },
            text = { Text(str(R.string.unsaved_text)) },
            confirmButton = { TextButton(onClick = { askDiscard = false; onClose() }) { Text(str(R.string.leave)) } },
            dismissButton = { TextButton(onClick = { askDiscard = false }) { Text(str(R.string.cancel_vazgec)) } },
        )
    }
}

@Composable
private fun ChipRow(label: String, content: @Composable () -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MetaText.small, color = Color.White.copy(alpha = 0.6f), modifier = Modifier.width(44.dp))
        content()
    }
}

/** Klip şeridi: küçük resim, sıra ve süre; sonda "klip ekle". */
@Composable
private fun ClipStrip(edit: VideoEdit, selected: Int, onSelect: (Int) -> Unit, onAdd: () -> Unit) {
    LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        itemsIndexed(edit.clips) { i, c ->
            val on = i == selected
            Box(
                Modifier.size(76.dp, 50.dp).clip(RoundedCornerShape(6.dp))
                    .border(if (on) 2.dp else 1.dp, if (on) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                    .clickable { onSelect(i) },
            ) {
                AsyncImage(VideoThumb(File(c.path)), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                Text("${i + 1}", style = MetaText.small, color = Color.White,
                    modifier = Modifier.background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 4.dp))
                Text(formatTime(c.lengthMs), style = MetaText.small, color = Color.White,
                    modifier = Modifier.align(Alignment.BottomEnd).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 3.dp))
            }
        }
        item {
            Box(
                Modifier.size(50.dp).clip(RoundedCornerShape(6.dp)).border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(6.dp)).clickable(onClick = onAdd),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.Add, str(R.string.add_clip), tint = Color.White) }
        }
    }
}

/** Filtre önizlemeleri için klibin bir karesi (küçük). */
private fun frameAt(path: String, ms: Long): Bitmap? = runCatching {
    MediaMetadataRetriever().use { r ->
        r.setDataSource(path)
        r.getScaledFrameAtTime(ms * 1000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 320, 320)
    }
}.getOrNull()
