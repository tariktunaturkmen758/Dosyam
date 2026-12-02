package com.dosyam.app.edit

import com.dosyam.app.core.i18n.str
import com.dosyam.app.R
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.RotateLeft
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.dosyam.app.AppContainer
import com.dosyam.app.ui.files.NameDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.hypot
import kotlin.math.min

private enum class Tool(val labelRes: Int, val icon: ImageVector) {
    CROP(R.string.tool_crop, Icons.Rounded.Crop), ADJUST(R.string.tool_adjust, Icons.Rounded.Tune), FILTER(R.string.tool_filter, Icons.Rounded.AutoAwesome),
    DRAW(R.string.tool_draw, Icons.Rounded.Brush), TEXT(R.string.tool_text, Icons.Rounded.TextFields),
    ;

    val label: String get() = str(labelRes)
}

internal enum class AdjustKind(val labelRes: Int) {
    BRIGHTNESS(R.string.adj_brightness), CONTRAST(R.string.adj_contrast), SATURATION(R.string.adj_saturation), WARMTH(R.string.adj_warmth),
    ;

    val label: String get() = str(labelRes)
}

private val PALETTE = listOf(0xFFFFFFFF, 0xFF000000, 0xFFE53935, 0xFFFB8C00, 0xFFFDD835, 0xFF43A047, 0xFF1E88E5, 0xFF8E24AA)

/** Önizleme bu kadar pikselde; kaydederken [SAVE_PIXELS]'e kadar tam çözünürlük. */
private const val PREVIEW_PIXELS = 4_000_000
private const val SAVE_PIXELS = 12_000_000

@Composable
fun PhotoEditorScreen(file: File, useTrash: Boolean, container: AppContainer, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val loaded by produceState<Result<Bitmap>?>(null, file) {
        value = withContext(Dispatchers.IO) { runCatching { PhotoRenderer.decode(file, PREVIEW_PIXELS) } }
    }
    val history = remember { History(EditState()) }
    var state by remember { mutableStateOf(EditState()) }
    var tool by remember { mutableStateOf(Tool.CROP) }
    var cropRatio by remember { mutableStateOf<Float?>(null) }
    var adjustKind by remember { mutableStateOf(AdjustKind.BRIGHTNESS) }
    var brushColor by remember { mutableStateOf(PALETTE[2]) }
    var brushWidth by remember { mutableStateOf(0.012f) }
    var selectedText by remember { mutableStateOf<Int?>(null) }
    var addingText by remember { mutableStateOf(false) }
    var askSave by remember { mutableStateOf(false) }
    var askDiscard by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var upscaling by remember { mutableStateOf(false) }

    fun commit(s: EditState) { history.push(s); state = history.current }
    val dirty = state != EditState()
    BackHandler { if (dirty) askDiscard = true else onClose() }

    /** [instagram]: her zaman kopya, sRGB, 1080 genişlik, JPEG. */
    fun save(overwrite: Boolean, instagram: Boolean = false) {
        saving = true
        val edits = state
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val full = PhotoRenderer.decode(file, SAVE_PIXELS, srgb = instagram)
                    val rendered = PhotoRenderer.render(full, edits)
                    full.recycle()
                    val out = if (instagram) PhotoRenderer.instagramScaled(rendered).also { if (it !== rendered) rendered.recycle() } else rendered
                    val dir = file.parentFile ?: error(str(R.string.no_folder))
                    var target = when {
                        instagram -> File(dir, editedName(file.name, "instagram", "jpg") { File(dir, it).exists() })
                        overwrite -> File(dir, "${file.nameWithoutExtension}.${savedExtension(file.name)}")
                        else -> File(dir, editedName(file.name) { File(dir, it).exists() })
                    }
                    // Uzantı değişiyorsa (HEIC → JPG) başka bir dosyanın üzerine yazma.
                    if (overwrite && target.path != file.path && target.exists()) target = File(dir, editedName(file.name) { File(dir, it).exists() })
                    val tmp = File(dir, ".${target.name}.dosyam-part")
                    PhotoRenderer.save(out, tmp, file)
                    out.recycle()
                    if (overwrite) {
                        if (useTrash) container.trash.moveToTrash(file) else file.delete()
                    }
                    check(tmp.renameTo(target)) { str(R.string.save_failed) }
                    target
                }
            }
            saving = false
            result.onSuccess {
                container.notifyChanged(listOf(it, file))
                Toast.makeText(context, str(R.string.saved_as, it.name), Toast.LENGTH_SHORT).show()
                onClose()
            }.onFailure {
                Toast.makeText(context, str(R.string.save_failed), Toast.LENGTH_LONG).show()
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (dirty) askDiscard = true else onClose() }) { Icon(Icons.Rounded.Close, str(R.string.close), tint = Color.White) }
            Box(Modifier.weight(1f))
            IconButton(onClick = { if (history.undo()) state = history.current }, enabled = history.canUndo) {
                Icon(Icons.AutoMirrored.Rounded.Undo, str(R.string.undo), tint = if (history.canUndo) Color.White else Color.Gray)
            }
            IconButton(onClick = { if (history.redo()) state = history.current }, enabled = history.canRedo) {
                Icon(Icons.AutoMirrored.Rounded.Redo, str(R.string.redo), tint = if (history.canRedo) Color.White else Color.Gray)
            }
            // Kaliteyi artır (yapay zekâyla büyütme): düzenlemeler uygulanmış hâli kopya olarak kaydedilir.
            IconButton(onClick = { upscaling = true }, enabled = loaded?.isSuccess == true && !saving) {
                Icon(Icons.Rounded.AutoFixHigh, str(R.string.upscale_title), tint = Color.White)
            }
            TextButton(onClick = { askSave = true }, enabled = !saving) { Text(str(R.string.save)) }
        }

        val bitmap = loaded?.getOrNull()
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when {
                loaded == null || saving -> CircularProgressIndicator()
                bitmap == null -> Text(str(R.string.image_open_failed), color = Color.White)
                else -> EditorCanvas(
                    bitmap, state, tool, cropRatio, brushColor, brushWidth, selectedText,
                    onLive = { state = it }, onCommit = ::commit, onSelectText = { selectedText = it },
                )
            }
        }

        if (bitmap != null) {
            val oriented = remember(bitmap, state.rotation, state.flipH, state.flipV) { PhotoRenderer.oriented(bitmap, state) }
            Box(Modifier.fillMaxWidth().height(112.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                when (tool) {
                    Tool.CROP -> CropPanel(
                        cropRatio,
                        onRatio = { label, r ->
                            val ratio = if (label == str(R.string.original)) oriented.width.toFloat() / oriented.height else r
                            cropRatio = ratio
                            commit(state.copy(crop = cropForAspect(oriented.width, oriented.height, ratio)))
                        },
                        onRotateLeft = { commit(state.rotatedLeft()) },
                        onRotateRight = { commit(state.rotatedRight()) },
                        onFlip = { commit(state.copy(flipH = !state.flipH, crop = CropRect())) },
                    )
                    Tool.ADJUST -> AdjustPanel(adjustKind, state.adjust, onKind = { adjustKind = it },
                        onChange = { state = state.copy(adjust = it) }, onDone = { commit(state) })
                    Tool.FILTER -> FilterPanel(bitmap, state.filter) { commit(state.copy(filter = it)) }
                    Tool.DRAW -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Palette(brushColor) { brushColor = it }
                        LabeledSlider(str(R.string.thickness), brushWidth, 0.004f..0.04f, { brushWidth = it }, {})
                    }
                    Tool.TEXT -> TextPanel(
                        selected = selectedText?.let { state.texts.getOrNull(it) },
                        onAdd = { addingText = true },
                        onColor = { c -> selectedText?.let { i -> commit(state.copy(texts = state.texts.replaced(i) { it.copy(color = c) })) } },
                        onSize = { s -> selectedText?.let { i -> state = state.copy(texts = state.texts.replaced(i) { it.copy(size = s) }) } },
                        onSizeDone = { commit(state) },
                        onDelete = { selectedText?.let { i -> commit(state.copy(texts = state.texts.filterIndexed { j, _ -> j != i })); selectedText = null } },
                    )
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            Tool.entries.forEach { t ->
                val on = t == tool
                Column(
                    Modifier.clip(RoundedCornerShape(12.dp)).clickable { tool = t; if (t != Tool.TEXT) selectedText = null }.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val c = if (on) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.75f)
                    Icon(t.icon, null, tint = c)
                    Text(t.label, color = c, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }

    if (addingText) {
        NameDialog(str(R.string.add_text), "", str(R.string.add), onConfirm = { text ->
            if (text.isBlank()) str(R.string.type_something)
            else {
                commit(state.copy(texts = state.texts + TextItem(text.trim(), 0.5f, 0.5f, 0xFFFFFFFF, 0.08f)))
                selectedText = state.texts.lastIndex
                null
            }
        }) { addingText = false }
    }
    if (upscaling) UpscaleDialog(file, state, container, onSaved = onClose) { upscaling = false }
    if (askSave) {
        AlertDialog(
            onDismissRequest = { askSave = false },
            title = { Text(str(R.string.save)) },
            text = {
                Column {
                    Text(str(R.string.save_photo_how))
                    if (useTrash && dirty) Text(str(R.string.overwrite_note), style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 8.dp))
                    // Düzenleme yapılmasa da Instagram kopyası alınabilir.
                    TextButton(onClick = { askSave = false; save(overwrite = false, instagram = true) }, modifier = Modifier.padding(top = 8.dp)) {
                        Text(str(R.string.save_instagram))
                    }
                    Text(str(R.string.instagram_photo_hint), style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { askSave = false; save(overwrite = false) }, enabled = dirty) { Text(str(R.string.save_as_copy)) } },
            dismissButton = { TextButton(onClick = { askSave = false; save(overwrite = true) }, enabled = dirty) { Text(str(R.string.overwrite)) } },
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

private fun <T> List<T>.replaced(i: Int, f: (T) -> T): List<T> = mapIndexed { j, v -> if (j == i) f(v) else v }

@Composable
private fun EditorCanvas(
    bitmap: Bitmap, state: EditState, tool: Tool, cropRatio: Float?, brushColor: Long, brushWidth: Float, selectedText: Int?,
    onLive: (EditState) -> Unit, onCommit: (EditState) -> Unit, onSelectText: (Int?) -> Unit,
) {
    val cropMode = tool == Tool.CROP
    val oriented = remember(bitmap, state.rotation, state.flipH, state.flipV) { PhotoRenderer.oriented(bitmap, state) }
    val shown = remember(oriented, state.crop, cropMode) { if (cropMode) oriented else PhotoRenderer.cropped(oriented, state.crop) }
    val matrix = remember(state.adjust, state.filter) { ColorMatrix(colorMatrixOf(state.adjust, state.filter)) }
    val current by rememberUpdatedState(state)
    val color by rememberUpdatedState(brushColor)
    val width by rememberUpdatedState(brushWidth)
    val selected by rememberUpdatedState(selectedText)
    var live by remember { mutableStateOf<Stroke?>(null) }
    val density = LocalDensity.current

    BoxWithConstraints(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
        val scale = min(constraints.maxWidth / shown.width.toFloat(), constraints.maxHeight / shown.height.toFloat())
        val w = with(density) { (shown.width * scale).toDp() }
        val h = with(density) { (shown.height * scale).toDp() }
        Box(Modifier.size(w, h)) {
            Image(shown.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds, colorFilter = ColorFilter.colorMatrix(matrix))
            if (cropMode) {
                CropOverlay(state.crop, cropRatio, oriented.width.toFloat() / oriented.height, onChange = { onLive(current.copy(crop = it)) }, onDone = { onCommit(current) })
            } else {
                val gestures = when (tool) {
                    Tool.DRAW -> Modifier.pointerInput(Unit) {
                        detectDragGestures(
                            onDragStart = { o -> live = Stroke(listOf(Point(o.x / size.width, o.y / size.height)), color, width) },
                            onDrag = { change, _ ->
                                change.consume()
                                live = live?.let { it.copy(points = it.points + Point(change.position.x / size.width, change.position.y / size.height)) }
                            },
                            onDragEnd = { live?.let { onCommit(current.copy(strokes = current.strokes + it)) }; live = null },
                            onDragCancel = { live = null },
                        )
                    }
                    Tool.TEXT -> Modifier
                        .pointerInput(Unit) {
                            detectTapGestures { o -> onSelectText(nearestText(current.texts, o, size.width.toFloat(), size.height.toFloat())) }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { o ->
                                    onSelectText(nearestText(current.texts, o, size.width.toFloat(), size.height.toFloat()) ?: selected)
                                },
                                onDrag = { change, d ->
                                    change.consume()
                                    val i = selected ?: return@detectDragGestures
                                    onLive(current.copy(texts = current.texts.replaced(i) {
                                        it.copy(x = (it.x + d.x / size.width).coerceIn(0f, 1f), y = (it.y + d.y / size.height).coerceIn(0f, 1f))
                                    }))
                                },
                                onDragEnd = { onCommit(current) },
                            )
                        }
                    else -> Modifier
                }
                Canvas(Modifier.fillMaxSize().then(gestures)) {
                    drawIntoCanvas { PhotoRenderer.drawOverlays(it.nativeCanvas, size.width, size.height, state.strokes + listOfNotNull(live), state.texts) }
                    if (tool == Tool.TEXT) selectedText?.let { state.texts.getOrNull(it) }?.let { t ->
                        val r = t.size * size.width * 0.9f
                        drawCircle(Color.White.copy(alpha = 0.7f), r, Offset(t.x * size.width, t.y * size.height), style = DrawStroke(1.5.dp.toPx()))
                    }
                }
            }
        }
    }
}

/** Dokunulan noktaya en yakın yazı (makul uzaklıktaysa). */
private fun nearestText(texts: List<TextItem>, o: Offset, w: Float, h: Float): Int? =
    texts.indices.minByOrNull { hypot(texts[it].x * w - o.x, texts[it].y * h - o.y) }
        ?.takeIf { i -> hypot(texts[i].x * w - o.x, texts[i].y * h - o.y) < maxOf(texts[i].size * w * 1.5f, 80f) }

@Composable
private fun CropPanel(ratio: Float?, onRatio: (String, Float?) -> Unit, onRotateLeft: () -> Unit, onRotateRight: () -> Unit, onFlip: () -> Unit) {
    var label by remember { mutableStateOf(str(R.string.crop_free)) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(str(R.string.crop_free) to null, str(R.string.original) to null, "1:1" to 1f, "4:3" to 4f / 3, "16:9" to 16f / 9, "9:16" to 9f / 16).forEach { (l, r) ->
                FilterChip(selected = label == l, onClick = { label = l; onRatio(l, r) }, label = { Text(l) })
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            IconButton(onClick = onRotateLeft) { Icon(Icons.Rounded.RotateLeft, str(R.string.rotate_left), tint = Color.White) }
            IconButton(onClick = onRotateRight) { Icon(Icons.Rounded.RotateRight, str(R.string.rotate_right), tint = Color.White) }
            IconButton(onClick = onFlip) { Icon(Icons.Rounded.Flip, str(R.string.mirror), tint = Color.White) }
        }
    }
}

@Composable
internal fun AdjustPanel(kind: AdjustKind, adjust: Adjust, onKind: (AdjustKind) -> Unit, onChange: (Adjust) -> Unit, onDone: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AdjustKind.entries.forEach { k -> FilterChip(selected = k == kind, onClick = { onKind(k) }, label = { Text(k.label) }) }
        }
        val value = when (kind) {
            AdjustKind.BRIGHTNESS -> adjust.brightness
            AdjustKind.CONTRAST -> adjust.contrast
            AdjustKind.SATURATION -> adjust.saturation
            AdjustKind.WARMTH -> adjust.warmth
        }
        LabeledSlider("${(value * 100).toInt()}", value, -1f..1f, { v ->
            onChange(
                when (kind) {
                    AdjustKind.BRIGHTNESS -> adjust.copy(brightness = v)
                    AdjustKind.CONTRAST -> adjust.copy(contrast = v)
                    AdjustKind.SATURATION -> adjust.copy(saturation = v)
                    AdjustKind.WARMTH -> adjust.copy(warmth = v)
                },
            )
        }, onDone)
    }
}

@Composable
internal fun FilterPanel(bitmap: Bitmap, current: Filter, onPick: (Filter) -> Unit) {
    val thumb = remember(bitmap) {
        val w = 160
        Bitmap.createScaledBitmap(bitmap, w, (w * bitmap.height / bitmap.width).coerceAtLeast(1), true).asImageBitmap()
    }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(Filter.entries) { f ->
            Column(Modifier.clickable { onPick(f) }, horizontalAlignment = Alignment.CenterHorizontally) {
                Image(
                    thumb, f.label,
                    Modifier.size(64.dp).clip(RoundedCornerShape(10.dp))
                        .then(if (f == current) Modifier.border(BorderStroke(2.dp, MaterialTheme.colorScheme.primary), RoundedCornerShape(10.dp)) else Modifier),
                    contentScale = ContentScale.Crop,
                    colorFilter = ColorFilter.colorMatrix(ColorMatrix(colorMatrixOf(Adjust(), f))),
                )
                Text(f.label, color = if (f == current) MaterialTheme.colorScheme.primary else Color.White, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

@Composable
private fun TextPanel(selected: TextItem?, onAdd: () -> Unit, onColor: (Long) -> Unit, onSize: (Float) -> Unit, onSizeDone: () -> Unit, onDelete: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(shape = androidx.compose.material3.MaterialTheme.shapes.small, onClick = onAdd) { Text(str(R.string.add_text)) }
            if (selected != null) IconButton(onClick = onDelete) { Icon(Icons.Rounded.Delete, str(R.string.delete_text), tint = Color.White) }
            else Text(str(R.string.text_tap_hint), color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodySmall)
        }
        if (selected != null) {
            Palette(selected.color, onColor)
            LabeledSlider(str(R.string.prop_size), selected.size, 0.03f..0.2f, onSize, onSizeDone)
        }
    }
}

@Composable
private fun Palette(selected: Long, onPick: (Long) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PALETTE.forEach { c ->
            Box(
                Modifier.size(28.dp).clip(CircleShape).background(Color(c))
                    .border(if (c == selected) 3.dp else 1.dp, if (c == selected) MaterialTheme.colorScheme.primary else Color.Gray, CircleShape)
                    .clickable { onPick(c) },
            )
        }
    }
}

@Composable
private fun LabeledSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit, onDone: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(64.dp))
        Slider(value, onChange, Modifier.weight(1f), valueRange = range, onValueChangeFinished = onDone)
    }
}
