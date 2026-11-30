package com.dosyam.app.ui.theme

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dosyam.app.core.model.FileKind

/** Grup başlığı: kutunun üstünde, gri, cümle düzeninde; sağda isteğe bağlı bir değer. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, trailing: String? = null) {
    Row(modifier.fillMaxWidth().padding(start = 28.dp, end = 28.dp, top = 14.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        if (trailing != null) Text(trailing, style = MetaText.small, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Gruplu kutu: zeminden ayrılan yuvarlak köşeli yüzey (ayarlar uygulamasındaki gibi). */
@Composable
fun Group(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 12.dp).clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainerLow),
        content = content,
    )
}

/**
 * Uzun listelerde grup görünümü: her satır aynı kutunun bir dilimi; ilk satırın üst, son satırın alt köşeleri yuvarlak.
 * [index] satırın sırası, [count] satır sayısı.
 */
@Composable
fun Modifier.groupSlice(index: Int, count: Int): Modifier {
    val r = 18.dp
    val shape = RoundedCornerShape(
        topStart = if (index == 0) r else 0.dp, topEnd = if (index == 0) r else 0.dp,
        bottomStart = if (index == count - 1) r else 0.dp, bottomEnd = if (index == count - 1) r else 0.dp,
    )
    return padding(horizontal = 12.dp).clip(shape).background(MaterialTheme.colorScheme.surfaceContainerLow)
}

/** Renkli kare zeminde beyaz ikon. */
@Composable
fun IconSquare(icon: ImageVector, color: Color, modifier: Modifier = Modifier, size: Dp = 32.dp) {
    Box(modifier.size(size).background(color, RoundedCornerShape(size * 0.3f)), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(size * 0.58f), tint = Color.White)
    }
}

/** İnce ayraç çizgisi. */
@Composable
fun Hairline(modifier: Modifier = Modifier) = HorizontalDivider(modifier, thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

data class BarSegment(val color: Color, val value: Long)

/** Depolama çubuğu: segmentler toplamın oranında, aralarında ince boşluk; kalan kısım iz renginde. */
@Composable
fun StackedBar(segments: List<BarSegment>, total: Long, modifier: Modifier = Modifier, height: Dp = 10.dp) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Canvas(modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(height / 2))) {
        drawRect(track)
        if (total <= 0) return@Canvas
        val gap = 2.dp.toPx()
        var x = 0f
        segments.filter { it.value > 0 }.forEach { s ->
            val w = size.width * s.value / total
            if (w >= 1f) drawRect(s.color, Offset(x, 0f), Size((w - gap).coerceAtLeast(1f), size.height))
            x += w
        }
    }
}

/** Renk noktası (renk açıklamaları). */
@Composable
fun Swatch(color: Color, modifier: Modifier = Modifier, size: Dp = 8.dp) =
    Box(modifier.size(size).background(color, CircleShape))

/** Klasör simgesi (klasör renginde). */
@Composable
fun FolderGlyph(modifier: Modifier = Modifier) =
    Icon(Icons.Rounded.Folder, null, modifier, tint = DosyamColors.categoryColor(FileKind.FOLDER))

/** Ekran başlığı: geri, başlık (+ alt satır), sağda eylemler. */
@Composable
fun ScreenHeader(title: String, onBack: (() -> Unit)?, modifier: Modifier = Modifier, subtitle: String? = null, actions: @Composable RowScope.() -> Unit = {}) {
    Row(modifier.fillMaxWidth().padding(start = if (onBack == null) 20.dp else 4.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, str(R.string.back)) }
            Spacer(Modifier.width(4.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = MetaText.small, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
        }
        actions()
    }
}
