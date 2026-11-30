package com.dosyam.app.player

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import android.app.Activity
import android.content.Context
import android.media.AudioManager
import android.provider.Settings
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.media3.ui.AspectRatioFrameLayout
import kotlin.math.abs

/** Görüntü sığdırma modları: iki parmakla sırayla değişir. */
enum class FitMode(val labelRes: Int, val resizeMode: Int) {
    FIT(R.string.fit_fit, AspectRatioFrameLayout.RESIZE_MODE_FIT),
    FILL(R.string.fit_fill, AspectRatioFrameLayout.RESIZE_MODE_FILL),
    ZOOM(R.string.fit_zoom, AspectRatioFrameLayout.RESIZE_MODE_ZOOM),
    ;

    val label: String get() = str(labelRes)
}

/** Hareketlerin dışarıya bildirdikleri: göstergeler için kısa metin ve eylemler. */
class GestureCallbacks(
    val onTap: () -> Unit,
    val onDoubleTap: (TapZone) -> Unit,
    val onLongPressStart: () -> Unit,
    val onLongPressEnd: () -> Unit,
    val onSeekPreview: (deltaMs: Long?) -> Unit, // null: sürükleme bitti
    val onSeekCommit: (deltaMs: Long) -> Unit,
    val onBrightness: (Float?) -> Unit,
    val onVolume: (Float?) -> Unit,
    val onPinch: (zoomIn: Boolean) -> Unit,
)

fun Modifier.playerGestures(enabled: Boolean, durationMs: () -> Long, levels: Levels, cb: GestureCallbacks): Modifier =
    if (!enabled) this else this
        .pointerInput(Unit) {
            detectTapGestures(
                onTap = { cb.onTap() },
                onDoubleTap = { cb.onDoubleTap(tapZone(it.x, size.width.toFloat())) },
                onLongPress = { cb.onLongPressStart() },
                onPress = {
                    try {
                        tryAwaitRelease()
                    } finally {
                        cb.onLongPressEnd()
                    }
                },
            )
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val width = size.width.toFloat()
                val height = size.height.toFloat()
                val startX = down.position.x
                var axis = 0 // 0: belirsiz, 1: yatay, 2: dikey, 3: iki parmak
                var dx = 0f
                var dy = 0f
                var zoom = 1f
                val startLevel = if (startX < width / 2) levels.brightness() else levels.volume()
                while (true) {
                    val event = awaitPointerEvent()
                    val pressed = event.changes.filter { it.pressed }
                    if (pressed.isEmpty()) break
                    if (pressed.size >= 2) {
                        axis = 3
                        zoom *= event.calculateZoom()
                        event.changes.forEach { it.consume() }
                        continue
                    }
                    if (axis == 3) continue
                    val change = pressed.first()
                    dx += change.positionChange().x
                    dy += change.positionChange().y
                    if (axis == 0 && (abs(dx) > viewConfiguration.touchSlop || abs(dy) > viewConfiguration.touchSlop)) {
                        axis = if (abs(dx) > abs(dy)) 1 else 2
                    }
                    when (axis) {
                        1 -> {
                            cb.onSeekPreview(dragToSeekMs(dx, width, durationMs()))
                            change.consume()
                        }
                        2 -> {
                            val level = dragToLevel(startLevel, dy, height)
                            if (startX < width / 2) cb.onBrightness(level) else cb.onVolume(level)
                            change.consume()
                        }
                    }
                }
                when (axis) {
                    1 -> {
                        cb.onSeekCommit(dragToSeekMs(dx, width, durationMs()))
                        cb.onSeekPreview(null)
                    }
                    2 -> {
                        cb.onBrightness(null)
                        cb.onVolume(null)
                    }
                    3 -> if (zoom > 1.15f) cb.onPinch(true) else if (zoom < 0.87f) cb.onPinch(false)
                }
            }
        }

/** Parlaklık (yalnız bu pencere) ve medya sesi okuma/yazma. */
class Levels(private val activity: Activity) {
    private val audio = activity.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val maxVolume = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)

    fun brightness(): Float {
        val current = activity.window.attributes.screenBrightness
        if (current >= 0) return current
        val system = runCatching { Settings.System.getInt(activity.contentResolver, Settings.System.SCREEN_BRIGHTNESS) }.getOrDefault(128)
        return system / 255f
    }

    fun setBrightness(value: Float) {
        activity.window.attributes = activity.window.attributes.apply { screenBrightness = value.coerceIn(0.01f, 1f) }
    }

    fun volume(): Float = audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume

    fun setVolume(value: Float) = audio.setStreamVolume(AudioManager.STREAM_MUSIC, (value * maxVolume).toInt(), 0)
}
