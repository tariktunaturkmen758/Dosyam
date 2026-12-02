package com.dosyam.app.ui.files

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Sürükleyerek seçimin sonucu: uzun basılan öğe ([start]) ile parmağın şu an üstünde olduğu öğe ([end])
 * arasındaki her şey. Başlangıç öğesi önceden seçili değilse aralık eklenir, seçiliyse çıkarılır
 * (galerideki gibi). Parmak geri gelince aralık daralır; [base] hiç değişmez.
 */
fun <T> rangeSelection(base: Set<T>, items: List<T>, start: Int, end: Int, adding: Boolean): Set<T> {
    if (items.isEmpty()) return base
    val from = minOf(start, end).coerceIn(0, items.lastIndex)
    val to = maxOf(start, end).coerceIn(0, items.lastIndex)
    val range = items.subList(from, to + 1)
    return if (adding) base + range else base - range.toSet()
}

/**
 * Uzun bas, bırakmadan kaydır: parmağın geçtiği öğeler seçilir. Kenara yaklaşınca liste kendi kayar.
 * Uzun basma bu katmanda yakalanır; öğelerin kendi uzun basması olmamalı, yoksa ikisi birden çalışır.
 * [itemAt] dokunulan noktadaki öğenin sırasını verir; [bottomInset] altta listenin üstüne binen çubuk.
 */
fun Modifier.dragToSelect(
    key: Any,
    itemAt: (Offset) -> Int?,
    onStart: (Int) -> Unit,
    onMove: (Int) -> Unit,
    scrollBy: suspend (Float) -> Unit,
    bottomInset: Dp = 0.dp,
): Modifier = pointerInput(key) {
    coroutineScope {
        val edge = 72.dp.toPx()
        val maxStep = 24.dp.toPx()
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val start = itemAt(down.position) ?: return@awaitEachGesture
            // Parmak yerinde durursa uzun basma; kayarsa ya da kalkarsa normal kaydırma/dokunma.
            val cancelled = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                var gone = false
                while (!gone) {
                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                    val c = ev.changes.firstOrNull { it.id == down.id }
                    gone = c == null || !c.pressed || ev.changes.size > 1 || c.isConsumed ||
                        (c.position - down.position).getDistance() > viewConfiguration.touchSlop
                }
                true
            }
            if (cancelled != null) return@awaitEachGesture
            onStart(start)
            var pos = down.position
            val bottomZone = size.height - bottomInset.toPx() - edge
            val scroller = launch {
                while (true) {
                    val speed = when {
                        pos.y < edge -> -maxStep * ((edge - pos.y) / edge).coerceAtMost(1f)
                        pos.y > bottomZone -> maxStep * ((pos.y - bottomZone) / edge).coerceAtMost(1f)
                        else -> 0f
                    }
                    if (speed != 0f) {
                        scrollBy(speed)
                        itemAt(pos)?.let(onMove)
                    }
                    delay(16)
                }
            }
            try {
                while (true) {
                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                    // Tüketilen olaylar alttaki öğeye dokunma, listeye kaydırma olarak gitmez.
                    ev.changes.forEach { it.consume() }
                    val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                    if (!c.pressed) break
                    pos = c.position
                    itemAt(pos)?.let(onMove)
                }
            } finally {
                scroller.cancel()
            }
        }
    }
}
