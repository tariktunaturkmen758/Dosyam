package com.dosyam.app.edit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

/**
 * Kırpma çerçevesi: dışı karartılır, köşeler sürüklenir (karşı köşe sabit), içi sürüklenince çerçeve taşınır.
 * [aspect] verilmişse oran korunur. [imageAspect] alttaki görüntünün genişlik/yükseklik oranı.
 * Dokunuşları tüketmez; yalnız sürüklemeyi.
 */
@Composable
fun CropOverlay(crop: CropRect, aspect: Float?, imageAspect: Float, onChange: (CropRect) -> Unit, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val current by rememberUpdatedState(crop)
    val lock by rememberUpdatedState(aspect)
    val ratio by rememberUpdatedState(imageAspect)
    val change by rememberUpdatedState(onChange)
    val done by rememberUpdatedState(onDone)
    val handle = with(LocalDensity.current) { 36.dp.toPx() }
    var corner by remember { mutableStateOf<Corner?>(null) }
    Canvas(
        modifier.fillMaxSize().pointerInput(Unit) {
            detectDragGestures(
                onDragStart = { o ->
                    val c = current
                    val points = Corner.entries.associateWith { k ->
                        Offset((if (k.isLeft) c.left else c.right) * size.width, (if (k.isTop) c.top else c.bottom) * size.height)
                    }
                    corner = points.minByOrNull { (o - it.value).getDistance() }?.takeIf { (o - it.value).getDistance() < handle * 1.5f }?.key
                },
                onDrag = { ch, d ->
                    ch.consume()
                    val dx = d.x / size.width; val dy = d.y / size.height
                    val k = corner
                    change(if (k != null) dragCorner(current, k, dx, dy, lock, ratio) else moveCrop(current, dx, dy))
                },
                onDragEnd = { done() },
                onDragCancel = { done() },
            )
        },
    ) {
        val c = crop
        val l = c.left * size.width; val t = c.top * size.height; val r = c.right * size.width; val b = c.bottom * size.height
        val dim = Color.Black.copy(alpha = 0.55f)
        drawRect(dim, Offset.Zero, Size(size.width, t))
        drawRect(dim, Offset(0f, b), Size(size.width, size.height - b))
        drawRect(dim, Offset(0f, t), Size(l, b - t))
        drawRect(dim, Offset(r, t), Size(size.width - r, b - t))
        drawRect(Color.White, Offset(l, t), Size(r - l, b - t), style = Stroke(2.dp.toPx()))
        for (i in 1..2) {
            drawLine(Color.White.copy(alpha = 0.4f), Offset(l + (r - l) * i / 3, t), Offset(l + (r - l) * i / 3, b))
            drawLine(Color.White.copy(alpha = 0.4f), Offset(l, t + (b - t) * i / 3), Offset(r, t + (b - t) * i / 3))
        }
        // Köşe tutamaçları: kısa kalın L çizgileri.
        val arm = 16.dp.toPx(); val w = 4.dp.toPx()
        listOf(Triple(l, t, 1f to 1f), Triple(r, t, -1f to 1f), Triple(l, b, 1f to -1f), Triple(r, b, -1f to -1f)).forEach { (x, y, dir) ->
            drawLine(Color.White, Offset(x, y), Offset(x + arm * dir.first, y), w)
            drawLine(Color.White, Offset(x, y), Offset(x, y + arm * dir.second), w)
        }
    }
}
