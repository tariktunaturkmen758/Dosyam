package com.dosyam.app.player

import com.dosyam.app.core.i18n.str
import com.dosyam.app.R
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import android.app.Activity
import androidx.compose.ui.platform.LocalContext
import kotlin.math.abs
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.PlayerView
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import androidx.media3.ui.SubtitleView
import kotlinx.coroutines.delay

/** Oynatıcı ekranı: video yüzeyi + Fylo tarzı kontroller. Hareketler ve menüler Görev 5–6'da eklenir. */
@Composable
fun PlayerScreen(
    vm: PlayerViewModel,
    inPip: Boolean,
    subtitleScale: Float,
    onSubtitleScale: (Float) -> Unit,
    onRotate: () -> Unit,
    onPip: () -> Unit,
    onEdit: () -> Unit,
    onBack: () -> Unit,
) {
    val ui by vm.ui.collectAsState()
    var controlsVisible by remember { mutableStateOf(true) }
    var seekingTo by remember { mutableStateOf<Float?>(null) }
    var locked by remember { mutableStateOf(false) }
    var zoom by remember { mutableStateOf(VideoZoom()) }
    // Başka videoya geçince yakınlaştırma sıfırlanır.
    LaunchedEffect(ui.index) { zoom = VideoZoom() }
    var indicator by remember { mutableStateOf<String?>(null) }
    var speedBeforeBoost by remember { mutableStateOf<Float?>(null) }
    var sheet by remember { mutableStateOf<PlayerSheet?>(null) }
    val activity = LocalContext.current as Activity
    val levels = remember { Levels(activity) }
    LaunchedEffect(indicator) {
        if (indicator != null) {
            delay(900)
            indicator = null
        }
    }
    // Oynarken 3 sn dokunulmazsa kontroller gizlenir.
    LaunchedEffect(controlsVisible, ui.isPlaying, seekingTo) {
        if (controlsVisible && ui.isPlaying && seekingTo == null) {
            delay(3000)
            controlsVisible = false
        }
    }
    LaunchedEffect(ui.resumedFrom) {
        if (ui.resumedFrom != null) {
            delay(6000)
            vm.dismissResumeInfo()
        }
    }

    var size by remember { mutableStateOf(IntSize.Zero) }
    Box(Modifier.fillMaxSize().background(Color.Black).onSizeChanged { size = it }) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    player = vm.player
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                }
            },
            update = {
                it.scaleX = zoom.scale
                it.scaleY = zoom.scale
                it.translationX = zoom.tx
                it.translationY = zoom.ty
                it.subtitleView?.setFractionalTextSize(SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * subtitleScale)
            },
            modifier = Modifier.fillMaxSize(),
        )
        // Hareket katmanı: dokun → kontroller, çift dokun → ±10 sn, uzun bas → 2×, kaydır → sar/parlaklık/ses, iki parmak → yakınlaştır/kaydır.
        Box(
            Modifier.fillMaxSize().playerGestures(
                enabled = !locked && !inPip,
                durationMs = { ui.durationMs },
                levels = levels,
                cb = GestureCallbacks(
                    onTap = { controlsVisible = !controlsVisible },
                    onDoubleTap = { zone ->
                        when (zone) {
                            TapZone.LEFT -> { vm.seekBy(-10_000); indicator = str(R.string.seek_back_10_short) }
                            TapZone.RIGHT -> { vm.seekBy(10_000); indicator = str(R.string.seek_fwd_10_short) }
                            TapZone.CENTER -> vm.togglePlay()
                        }
                    },
                    onLongPressStart = {
                        speedBeforeBoost = ui.speed
                        vm.setSpeed(2f)
                        indicator = str(R.string.speed_2x)
                    },
                    onLongPressEnd = {
                        speedBeforeBoost?.let { vm.setSpeed(it) }
                        speedBeforeBoost = null
                    },
                    onSeekPreview = { d ->
                        indicator = d?.let { "${if (it >= 0) "+" else "−"}${formatTime(abs(it))} → ${formatTime((ui.positionMs + it).coerceIn(0, ui.durationMs))}" }
                    },
                    onSeekCommit = { vm.seekBy(it) },
                    onBrightness = { v -> v?.let { levels.setBrightness(it); indicator = str(R.string.indicator_brightness, (it * 100).toInt()) } },
                    onVolume = { v -> v?.let { levels.setVolume(it); indicator = str(R.string.indicator_volume, (it * 100).toInt()) } },
                    onTransform = { factor, pan, c ->
                        zoom = zoom.step(factor, pan.x, pan.y, c.x, c.y, size.width.toFloat(), size.height.toFloat())
                        indicator = "${(zoom.scale * 100).roundToInt()}%"
                    },
                ),
            ),
        )

        if (locked) {
            IconButton(
                onClick = { locked = false },
                modifier = Modifier.align(Alignment.BottomStart).safeDrawingPadding().padding(16.dp)
                    .background(Color.Black.copy(alpha = 0.5f), CircleShape),
            ) { Icon(Icons.Rounded.Lock, str(R.string.unlock), tint = Color.White) }
        }

        AnimatedVisibility(controlsVisible && !locked && !inPip, enter = fadeIn(), exit = fadeOut(), modifier = Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)).safeDrawingPadding()) {
                TopBar(ui, onBack, Modifier.align(Alignment.TopCenter))
                CenterButtons(ui, vm, Modifier.align(Alignment.Center))
                BottomBar(ui, seekingTo, onSeekChange = { seekingTo = it }, onSeekDone = {
                    seekingTo?.let { vm.seekTo((it * ui.durationMs).toLong()) }
                    seekingTo = null
                }, onLock = { locked = true; controlsVisible = false }, onRotate = onRotate, onSpeed = { sheet = PlayerSheet.SPEED },
                    onSubtitles = { sheet = PlayerSheet.SUBTITLES }, onPip = onPip, onEdit = onEdit, modifier = Modifier.align(Alignment.BottomCenter))
            }
        }

        // Göstergeler kontrollerin üstünde.
        indicator?.let {
            Text(
                it,
                Modifier.align(Alignment.Center).background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                color = Color.White, style = MaterialTheme.typography.titleLarge,
            )
        }

        ui.resumedFrom?.let { pos ->
            Row(
                Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(top = 72.dp)
                    .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(20.dp)).padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(str(R.string.resume_from, formatTime(pos)), color = Color.White, style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = vm::restartFromBeginning) { Text(str(R.string.start_over)) }
            }
        }

        sheet?.let { PlayerSheetContent(it, ui, vm, subtitleScale, onSubtitleScale) { sheet = null } }

        ui.error?.let { message ->
            Column(
                Modifier.align(Alignment.Center).background(Color.Black.copy(alpha = 0.85f), RoundedCornerShape(24.dp)).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(message, color = Color.White, style = MaterialTheme.typography.titleMedium)
                Row {
                    TextButton(onClick = onBack) { Text(str(R.string.close)) }
                    if (ui.hasNext) TextButton(onClick = vm::next) { Text(str(R.string.next_video)) }
                }
            }
        }
    }
}

@Composable
private fun TopBar(ui: PlayerUi, onBack: () -> Unit, modifier: Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, str(R.string.back), tint = Color.White) }
        Column(Modifier.weight(1f)) {
            Text(ui.title, color = Color.White, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (ui.count > 1) Text("${ui.index + 1} / ${ui.count}", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun CenterButtons(ui: PlayerUi, vm: PlayerViewModel, modifier: Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        RoundButton(Icons.Rounded.SkipPrevious, str(R.string.previous_video), 52, enabled = ui.hasPrevious, onClick = vm::previous)
        RoundButton(Icons.Rounded.Replay10, str(R.string.seek_back_10), 56, onClick = { vm.seekBy(-10_000) })
        RoundButton(if (ui.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (ui.isPlaying) str(R.string.pause) else str(R.string.play_v), 76, onClick = vm::togglePlay)
        RoundButton(Icons.Rounded.Forward10, str(R.string.seek_fwd_10), 56, onClick = { vm.seekBy(10_000) })
        RoundButton(Icons.Rounded.SkipNext, str(R.string.next_video), 52, enabled = ui.hasNext, onClick = vm::next)
    }
}

@Composable
private fun RoundButton(icon: ImageVector, label: String, size: Int, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.size(size.dp).background(Color.Black.copy(alpha = 0.45f), CircleShape).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, Modifier.size((size * 0.55f).dp), tint = if (enabled) Color.White else Color.White.copy(alpha = 0.3f))
    }
}

@Composable
private fun BottomBar(
    ui: PlayerUi,
    seekingTo: Float?,
    onSeekChange: (Float) -> Unit,
    onSeekDone: () -> Unit,
    onLock: () -> Unit,
    onRotate: () -> Unit,
    onSpeed: () -> Unit,
    onSubtitles: () -> Unit,
    onPip: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier,
) {
    val fraction = seekingTo ?: if (ui.durationMs > 0) ui.positionMs.toFloat() / ui.durationMs else 0f
    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(formatTime(if (seekingTo != null) (seekingTo * ui.durationMs).toLong() else ui.positionMs), color = Color.White)
            Spacer(Modifier.weight(1f))
            Text(formatTime(ui.durationMs), color = Color.White)
        }
        Slider(
            value = fraction.coerceIn(0f, 1f),
            onValueChange = onSeekChange,
            onValueChangeFinished = onSeekDone,
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = MaterialTheme.colorScheme.primary),
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton(onClick = onLock) { Icon(Icons.Rounded.LockOpen, str(R.string.lock), tint = Color.White) }
            IconButton(onClick = onRotate) { Icon(Icons.Rounded.ScreenRotation, str(R.string.rotate), tint = Color.White) }
            TextButton(onClick = onSpeed) {
                Text("${if (ui.speed % 1f == 0f) ui.speed.toInt() else ui.speed}×", color = Color.White, style = MaterialTheme.typography.titleMedium)
            }
            IconButton(onClick = onSubtitles) { Icon(Icons.Rounded.ClosedCaption, str(R.string.subs_and_audio), tint = Color.White) }
            IconButton(onClick = onPip) { Icon(Icons.Rounded.PictureInPictureAlt, str(R.string.pip), tint = Color.White) }
            IconButton(onClick = onEdit) { Icon(Icons.Rounded.Edit, str(R.string.edit), tint = Color.White) }
        }
    }
}
