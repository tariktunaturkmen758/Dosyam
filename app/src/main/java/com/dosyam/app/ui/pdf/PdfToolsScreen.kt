package com.dosyam.app.ui.pdf

import com.dosyam.app.core.i18n.str
import com.dosyam.app.core.i18n.plural
import com.dosyam.app.R
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CallMerge
import androidx.compose.material.icons.automirrored.rounded.CallSplit
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.ViewModule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil3.compose.AsyncImage
import com.dosyam.app.core.model.Category
import com.dosyam.app.core.model.FileItem
import com.dosyam.app.core.pdf.PageEdit
import com.dosyam.app.core.util.formatDate
import com.dosyam.app.core.util.formatSize
import com.dosyam.app.ui.files.FileThumbnail
import com.dosyam.app.ui.files.NameDialog
import com.dosyam.app.ui.files.nameProblem
import com.dosyam.app.ui.nav.bottomContentPadding
import com.dosyam.app.ui.theme.DosyamColors
import com.dosyam.app.ui.theme.Group
import com.dosyam.app.ui.theme.Hairline
import com.dosyam.app.ui.theme.IconSquare
import com.dosyam.app.ui.theme.MetaText
import com.dosyam.app.ui.theme.ScreenHeader
import com.dosyam.app.ui.theme.SectionLabel
import java.io.File

private enum class Tool(val titleRes: Int, val icon: ImageVector, val color: Color) {
    IMAGES(R.string.pdf_from_images, Icons.Rounded.PictureAsPdf, Color(0xFFE5483B)),
    SCAN(R.string.pdf_scan, Icons.Rounded.DocumentScanner, Color(0xFF16A37A)),
    TO_IMAGES(R.string.pdf_to_images, Icons.Rounded.Image, Color(0xFF2F7BF6)),
    MERGE(R.string.pdf_merge, Icons.AutoMirrored.Rounded.CallMerge, Color(0xFFF08A24)),
    SPLIT(R.string.pdf_split, Icons.AutoMirrored.Rounded.CallSplit, Color(0xFF16A3B8)),
    PAGES(R.string.pdf_manage_pages, Icons.Rounded.ViewModule, Color(0xFF7C5CE0)),
    ;

    val title: String get() = str(titleRes)
}

private sealed interface Step {
    data object Menu : Step
    data class Pick(val tool: Tool) : Step
    data object Scan : Step
    data class Pages(val file: File, val mode: PagesMode) : Step
}

/** Bir dosya adı sorulup iş başlatılacak. */
private class Naming(val title: String, val initial: String, val start: (String) -> Unit)

@Composable
fun PdfToolsScreen(vm: PdfToolsViewModel, onBack: () -> Unit, openFile: (File) -> Unit, openFolder: (File) -> Unit) {
    var step by remember { mutableStateOf<Step>(Step.Menu) }
    var naming by remember { mutableStateOf<Naming?>(null) }
    val result by vm.result.collectAsState()
    BackHandler(step != Step.Menu) { step = Step.Menu }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        when (val s = step) {
            Step.Menu -> Menu(onBack) { tool -> step = if (tool == Tool.SCAN) Step.Scan else Step.Pick(tool) }
            is Step.Pick -> Picker(vm, s.tool, onBack = { step = Step.Menu }) { files ->
                when (s.tool) {
                    Tool.IMAGES -> naming = Naming(str(R.string.pdf_name), vm.defaultName(str(R.string.pdf_default_images))) { n -> vm.imagesToPdf(files, n, document = false); step = Step.Menu }
                    Tool.MERGE -> naming = Naming(str(R.string.pdf_merged_name), str(R.string.pdf_merged_file, files.first().nameWithoutExtension)) { n -> vm.merge(files, n); step = Step.Menu }
                    Tool.TO_IMAGES -> { vm.toImages(files.first()); step = Step.Menu }
                    Tool.SPLIT -> step = Step.Pages(files.first(), PagesMode.SPLIT)
                    Tool.PAGES -> step = Step.Pages(files.first(), PagesMode.MANAGE)
                    Tool.SCAN -> Unit
                }
            }
            Step.Scan -> Scan(onBack = { step = Step.Menu }) { pages, document ->
                naming = Naming(str(R.string.scan_name), vm.defaultName(str(R.string.scan_default))) { n -> vm.imagesToPdf(pages, n, document); step = Step.Menu }
            }
            is Step.Pages -> PdfPagesEditor(
                s.file, s.mode,
                onBack = { step = Step.Menu },
                onSave = { pages ->
                    val base = s.file.nameWithoutExtension
                    naming = if (s.mode == PagesMode.MANAGE) {
                        Naming(str(R.string.pdf_new_name), str(R.string.pdf_edited_file, base)) { n -> vm.rebuild(s.file, pages, n, str(R.string.pdf_saving), str(R.string.pdf_saved)); step = Step.Menu }
                    } else {
                        Naming(str(R.string.pdf_new_name), str(R.string.pdf_split_file, base, pages.size)) { n -> vm.rebuild(s.file, pages, n, str(R.string.pdf_splitting), str(R.string.pdf_split_done)); step = Step.Menu }
                    }
                },
                onSplitAll = { vm.splitAll(s.file); step = Step.Menu },
            )
        }
    }

    naming?.let { n ->
        NameDialog(n.title, n.initial, str(R.string.create), { name -> nameProblem(name) { false } ?: run { n.start(name); null } }) { naming = null }
    }
    result?.let { files -> ResultDialog(files, vm::dismissResult, openFile, openFolder) }
}

@Composable
private fun Menu(onBack: () -> Unit, open: (Tool) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = bottomContentPadding())) {
        item { ScreenHeader(str(R.string.pdf_tools), onBack, subtitle = str(R.string.pdf_tools_note)) }
        item { SectionLabel(str(R.string.pdf_create_convert)) }
        item { ToolGrid(listOf(Tool.IMAGES, Tool.SCAN, Tool.TO_IMAGES), open) }
        item { Spacer(Modifier.height(8.dp)); SectionLabel(str(R.string.pdf_edit_manage)) }
        item { ToolGrid(listOf(Tool.MERGE, Tool.SPLIT, Tool.PAGES), open) }
        item {
            Text(
                str(R.string.pdf_tools_footer),
                style = MetaText.small, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(20.dp),
            )
        }
    }
}

@Composable
private fun ToolGrid(tools: List<Tool>, open: (Tool) -> Unit) {
    Group {
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            tools.forEach { t ->
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable { open(t) }.padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    IconSquare(t.icon, t.color, size = 50.dp)
                    Spacer(Modifier.height(6.dp))
                    Text(t.title, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, maxLines = 2)
                }
            }
        }
    }
}

/** Resim ya da PDF seçici. Çoklu seçimde sıra, seçilme sırasıdır (numarası görünür). */
@Composable
private fun Picker(vm: PdfToolsViewModel, tool: Tool, onBack: () -> Unit, onDone: (List<File>) -> Unit) {
    val images = tool == Tool.IMAGES
    val multi = tool == Tool.IMAGES || tool == Tool.MERGE
    val items by produceState<List<FileItem>?>(null, tool) { value = vm.mediaList(if (images) Category.IMAGES else Category.PDF) }
    val chosen = remember(tool) { mutableStateListOf<File>() }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(tool.title, onBack, subtitle = when {
            images -> str(R.string.pick_images_in_order)
            multi -> str(R.string.pick_pdfs_in_order)
            else -> str(R.string.pick_one_pdf)
        })
        Hairline()
        val list = items
        Box(Modifier.weight(1f)) {
            when {
                list == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                list.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(if (images) str(R.string.no_images) else str(R.string.no_pdfs), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                images -> LazyVerticalGrid(GridCells.Adaptive(100.dp), contentPadding = PaddingValues(8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    itemsIndexed(list, key = { _, it -> it.file.path }) { _, item ->
                        val order = chosen.indexOf(item.file)
                        Box(Modifier.aspectRatio(1f).clip(RoundedCornerShape(6.dp)).clickable { if (order >= 0) chosen.remove(item.file) else chosen.add(item.file) }) {
                            FileThumbnail(item, Modifier.fillMaxSize(), iconModifier = Modifier.size(32.dp))
                            if (order >= 0) {
                                Box(Modifier.fillMaxSize().background(DosyamColors.accentFill.copy(alpha = 0.25f)))
                                OrderBadge(order + 1, Modifier.align(Alignment.TopEnd).padding(4.dp))
                            }
                        }
                    }
                }
                else -> LazyColumn {
                    items(list, key = { it.file.path }) { item ->
                        val order = chosen.indexOf(item.file)
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                if (!multi) onDone(listOf(item.file))
                                else if (order >= 0) chosen.remove(item.file) else chosen.add(item.file)
                            }.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(44.dp).clip(RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
                                FileThumbnail(item, Modifier.fillMaxSize(), iconModifier = Modifier.size(28.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(item.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.MiddleEllipsis)
                                Text("${formatSize(item.size)} | ${formatDate(item.lastModified)}", style = MetaText.small, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (multi) {
                                if (order >= 0) OrderBadge(order + 1) else Checkbox(false, { chosen.add(item.file) })
                            }
                        }
                    }
                }
            }
        }
        if (multi) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.navigationBarsPadding()) {
                    Hairline()
                    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(str(R.string.selected_count, chosen.size), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        if (chosen.isNotEmpty()) TextButton(onClick = { chosen.clear() }) { Text(str(R.string.clear)) }
                        Button(onClick = { onDone(chosen.toList()) }, enabled = chosen.size >= (if (images) 1 else 2)) { Text(str(R.string.continue_)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderBadge(n: Int, modifier: Modifier = Modifier) {
    Box(modifier.size(24.dp).background(DosyamColors.accentFill, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
        Text("$n", style = MetaText.small, color = DosyamColors.onAccentFill)
    }
}

/**
 * Tarama: telefonun kamera uygulamasıyla sayfa sayfa çekilir (Dosyam kamera izni istemez).
 * Çekilenler geçici klasörde durur; PDF yapılınca kullanılır.
 */
@Composable
private fun Scan(onBack: () -> Unit, onDone: (List<File>, Boolean) -> Unit) {
    val context = LocalContext.current
    val dir = remember { File(context.cacheDir, "tarama").apply { deleteRecursively(); mkdirs() } }
    val pages = remember { mutableStateListOf<File>() }
    var document by remember { mutableStateOf(true) }
    var shooting by remember { mutableStateOf<File?>(null) }
    var noCamera by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val f = shooting
        shooting = null
        if (ok && f != null && f.length() > 0) pages.add(f) else f?.delete()
    }
    fun shoot() {
        val f = File(dir, "sayfa-${System.currentTimeMillis()}.jpg")
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.files", f)
        shooting = f
        try {
            launcher.launch(uri)
        } catch (e: android.content.ActivityNotFoundException) {
            shooting = null
            noCamera = true
        }
    }
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(str(R.string.pdf_scan), onBack, subtitle = if (pages.isEmpty()) str(R.string.scan_hint) else plural(R.plurals.page_count, pages.size, pages.size))
        Hairline()
        Box(Modifier.weight(1f)) {
            if (pages.isEmpty()) {
                Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Button(onClick = ::shoot) {
                        Icon(Icons.Rounded.AddAPhoto, null)
                        Spacer(Modifier.width(8.dp))
                        Text(str(R.string.scan_first_page))
                    }
                }
            } else {
                LazyVerticalGrid(GridCells.Adaptive(110.dp), contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(pages, key = { _, f -> f.path }) { i, f ->
                        Box(Modifier.aspectRatio(0.75f).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                            AsyncImage(f, str(R.string.page_n, i + 1), Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            OrderBadge(i + 1, Modifier.align(Alignment.TopStart).padding(4.dp))
                            IconButton(onClick = { pages.removeAt(i); f.delete() }, modifier = Modifier.align(Alignment.TopEnd).size(32.dp)) {
                                Icon(Icons.Rounded.Close, str(R.string.remove_page), tint = Color.White, modifier = Modifier.background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(12.dp)))
                            }
                        }
                    }
                }
            }
        }
        Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.navigationBarsPadding()) {
                Hairline()
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(str(R.string.document_mode), style = MaterialTheme.typography.bodyLarge)
                        Text(str(R.string.document_mode_note), style = MetaText.small, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(document, { document = it })
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = ::shoot, modifier = Modifier.weight(1f)) { Text(if (pages.isEmpty()) str(R.string.take_photo) else str(R.string.add_page)) }
                    Button(onClick = { onDone(pages.toList(), document) }, enabled = pages.isNotEmpty(), modifier = Modifier.weight(1f)) { Text(str(R.string.make_pdf)) }
                }
            }
        }
    }
    if (noCamera) {
        AlertDialog(
            onDismissRequest = { noCamera = false },
            text = { Text(str(R.string.no_camera_app)) },
            confirmButton = { TextButton(onClick = { noCamera = false }) { Text(str(R.string.ok)) } },
        )
    }
}

@Composable
private fun ResultDialog(files: List<File>, onDismiss: () -> Unit, openFile: (File) -> Unit, openFolder: (File) -> Unit) {
    val folder = files.lastOrNull()?.takeIf { it.isDirectory }
    val single = files.singleOrNull()?.takeIf { it.isFile }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(str(R.string.ready)) },
        text = {
            Text(
                when {
                    single != null -> "${single.name}\n${single.parent}"
                    folder != null -> plural(R.plurals.files_saved_to_folder, files.size - 1, files.size - 1, folder.name)
                    else -> plural(R.plurals.files_created, files.size, files.size)
                },
            )
        },
        confirmButton = {
            Row {
                val dir = folder ?: single?.parentFile
                if (dir != null) TextButton(onClick = { onDismiss(); openFolder(dir) }) { Text(str(R.string.open_folder)) }
                if (single != null) TextButton(onClick = { onDismiss(); openFile(single) }) { Text(str(R.string.open)) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(str(R.string.close)) } },
    )
}
