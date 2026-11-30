package com.dosyam.app.ui.nav

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dosyam.app.AppContainer
import com.dosyam.app.core.model.FileItem
import com.dosyam.app.core.model.FileKind
import com.dosyam.app.core.ops.OpState
import android.os.Environment
import com.dosyam.app.ui.files.FileListScreen
import com.dosyam.app.ui.files.FileListViewModel
import com.dosyam.app.ui.files.ListSource
import com.dosyam.app.ui.home.HomeScreen
import com.dosyam.app.ui.music.MusicPlayerScreen
import com.dosyam.app.ui.image.ImageViewerScreen
import com.dosyam.app.ui.search.SearchScreen
import com.dosyam.app.ui.settings.SettingsScreen
import com.dosyam.app.ui.trash.TrashScreen
import com.dosyam.app.ui.trash.TrashViewModel
import com.dosyam.app.ui.search.SearchViewModel
import com.dosyam.app.ui.home.HomeViewModel
import com.dosyam.app.core.settings.AppSettings
import com.dosyam.app.core.ops.FileOp
import com.dosyam.app.ui.files.ConflictDialog
import com.dosyam.app.ui.files.ExtractDialog
import com.dosyam.app.ui.files.PasteBar
import java.io.File
import com.dosyam.app.ui.files.OperationProgress
import kotlinx.coroutines.launch

class ShellViewModel : ViewModel() {
    val navigator = AppNavigator()
}

/** Uygulamanın iskeleti: ekran yığını, yüzen alt menü, işlem kartı ve ortak diyaloglar. */
@Composable
fun AppShell(container: AppContainer, external: Pair<Screen, Long>? = null) {
    // Screen.MusicPlayer'ın requestId'si her istekte farklı olduğundan aynı şarkı ikinci kez açılınca da tetiklenir.
    val navigator = viewModel<ShellViewModel>().navigator
    // Dışarıdan (bildirim ya da "Birlikte aç") gelen ekran bir kez açılır.
    LaunchedEffect(external) { external?.first?.let(navigator::navigate) }
    val stack by navigator.stack.collectAsState()
    val opState by container.queue.state.collectAsState()
    val conflict by container.queue.conflict.collectAsState()
    val settings by container.settings.settings.collectAsState(initial = AppSettings())
    val clip by container.clipboard.content.collectAsState()
    val target by container.currentFolder.collectAsState()
    val current = stack.last()

    BackHandler(enabled = stack.size > 1 || current != Screen.Home) { navigator.back() }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // Yapıştırma çubuğu ya da işlem kartı görünürken "+" butonu onların arkasında kalmasın.
        ScreenHost(current, container, navigator, fabVisible = clip == null && opState == OpState.Idle)

        // Alt çubuk sistem gezinme çubuğunun altına kadar uzanır; çubuk yokken kartlar sistem çubuğunun üstünde kalır.
        val showNav = current !is Screen.ImageViewer && current !is Screen.MusicPlayer && current !is Screen.PhotoEditor && current !is Screen.StorageAnalysis &&
            current !is Screen.PdfTools
        Column(
            Modifier.align(Alignment.BottomCenter),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            clip?.let { c ->
                PasteBar(
                    c,
                    canPaste = target != null,
                    onPaste = {
                        val dir = target ?: return@PasteBar
                        container.queue.enqueue(if (c.isCut) FileOp.Move(c.files, dir) else FileOp.Copy(c.files, dir))
                        container.clipboard.clear()
                    },
                    onCancel = container.clipboard::clear,
                )
            }
            OperationProgress(opState, onCancel = container.queue::cancelCurrent, onDismiss = container.queue::dismissFinished)
            if (showNav) NavBar(navigator.currentTab, onSelect = navigator::selectTab)
            else androidx.compose.foundation.layout.Spacer(Modifier.navigationBarsPadding())
        }
    }

    conflict?.let { ConflictDialog(it) }
    NotificationPermissionOnFirstOperation(opState)
    BatteryHint(opState, settings, container)
}

@Composable
private fun ScreenHost(screen: Screen, container: AppContainer, navigator: AppNavigator, fabVisible: Boolean) {
    var extracting by remember { mutableStateOf<File?>(null) }
    val openFile: (FileItem, List<FileItem>) -> Unit = { item, siblings ->
        container.opener.open(
            item,
            siblings,
            openImage = {
                // Samsung galerisi gibi: resimler ve videolar aynı kaydırmada.
                val images = siblings.filter { it.kind == FileKind.IMAGE || it.kind == FileKind.VIDEO }.map { it.file }
                navigator.navigate(Screen.ImageViewer(images, images.indexOf(item.file).coerceAtLeast(0)))
            },
            openAudio = { files, i -> navigator.navigate(Screen.MusicPlayer(files.map { Uri.fromFile(it).toString() }, files.map { it.nameWithoutExtension }, i)) },
            askExtract = { extracting = it },
        )
    }
    extracting?.let { zip ->
        ExtractDialog(
            zip,
            onExtract = { container.queue.enqueue(FileOp.Extract(zip, zip.parentFile ?: zip)) },
            onOpenWith = { container.opener.openWith(zip) },
            onDismiss = { extracting = null },
        )
    }
    @Composable
    fun list(key: String, source: ListSource) = FileListScreen(
        viewModel(key = key) { FileListViewModel(source, container) },
        container.opener, container.currentFolder, { navigator.back() }, openFile, fabVisible, container.resume.progressFlow(),
    )
    when (screen) {
        Screen.Home -> HomeScreen(viewModel { HomeViewModel(container) }, navigator::navigate, { navigator.selectTab(Screen.Search) }, openFile)
        is Screen.Browse -> {
            val dir = screen.dir ?: Environment.getExternalStorageDirectory()
            list("browse:${dir.path}", ListSource.Folder(dir))
        }
        is Screen.CategoryList -> list("cat:${screen.category}", ListSource.OfCategory(screen.category))
        Screen.Recent -> list("recent", ListSource.Recent)
        is Screen.ImageViewer -> {
            val settings by container.settings.settings.collectAsState(initial = AppSettings())
            ImageViewerScreen(
                screen.images, screen.startIndex, settings.useTrash, container.opener, container.queue,
                onEdit = { navigator.navigate(Screen.PhotoEditor(it)) },
                readOnly = screen.readOnly,
            ) { navigator.back() }
        }
        is Screen.PhotoEditor -> {
            val settings by container.settings.settings.collectAsState(initial = AppSettings())
            com.dosyam.app.edit.PhotoEditorScreen(screen.file, settings.useTrash, container) { navigator.back() }
        }
        is Screen.MusicPlayer -> MusicPlayerScreen(
            screen.uris, screen.titles, screen.index,
            isNewRequest = {
                val fresh = container.lastMusicRequest != screen.requestId
                container.lastMusicRequest = screen.requestId
                fresh
            },
        ) { navigator.back() }
        Screen.Settings -> SettingsScreen(container.settings) { navigator.back() }
        Screen.StorageAnalysis -> {
            val settings by container.settings.settings.collectAsState(initial = AppSettings())
            com.dosyam.app.ui.analysis.StorageAnalysisScreen(
                viewModel(key = "analysis") { com.dosyam.app.ui.analysis.StorageAnalysisViewModel(container) },
                settings.useTrash, onBack = { navigator.back() }, openTrash = { navigator.navigate(Screen.TrashBin) },
            )
        }
        Screen.TrashBin -> TrashScreen(viewModel { TrashViewModel(container) }) { navigator.back() }
        Screen.PdfTools -> com.dosyam.app.ui.pdf.PdfToolsScreen(
            viewModel(key = "pdf") { com.dosyam.app.ui.pdf.PdfToolsViewModel(container) },
            onBack = { navigator.back() },
            openFile = { f ->
                val fi = FileItem(f, f.name, false, f.length(), f.lastModified())
                openFile(fi, listOf(fi))
            },
            openFolder = { navigator.navigate(Screen.Browse(it)) },
        )
        Screen.Vault -> com.dosyam.app.ui.vault.VaultScreen(
            viewModel(key = "vault") { com.dosyam.app.ui.vault.VaultViewModel(container) },
            onBack = { navigator.back() },
        ) { item, file ->
            if (item.kind == FileKind.IMAGE || item.kind == FileKind.VIDEO) navigator.navigate(Screen.ImageViewer(listOf(file), 0, readOnly = true))
            else {
                val fi = FileItem(file, file.name, false, file.length(), file.lastModified())
                openFile(fi, listOf(fi))
            }
        }
        Screen.Search -> SearchScreen(viewModel { SearchViewModel(container) }, container, navigator::navigate, openFile)
    }
}

@Composable
private fun NotificationPermissionOnFirstOperation(opState: OpState) {
    val context = LocalContext.current
    var asked by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(opState is OpState.Running) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (opState is OpState.Running && !asked && !granted) {
            asked = true
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

/** 30 sn'den uzun süren ilk işlemden sonra bir kez: Xiaomi pil kısıtlamasını kaldırma önerisi. */
@Composable
private fun BatteryHint(opState: OpState, settings: AppSettings, container: AppContainer) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var startedAt by remember { mutableLongStateOf(0L) }
    var show by remember { mutableStateOf(false) }
    LaunchedEffect(opState::class) {
        when (opState) {
            is OpState.Running -> if (startedAt == 0L) startedAt = System.currentTimeMillis()
            is OpState.Finished -> {
                if (startedAt != 0L && System.currentTimeMillis() - startedAt > 30_000 && !settings.batteryHintShown) show = true
                startedAt = 0L
            }
            OpState.Idle -> startedAt = 0L
        }
    }
    if (!show) return
    val close = {
        show = false
        scope.launch { container.settings.update { it.copy(batteryHintShown = true) } }
        Unit
    }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(str(R.string.battery_hint_title)) },
        text = {
            Text(str(R.string.battery_hint_text))
        },
        confirmButton = {
            TextButton(onClick = {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                close()
            }) { Text(str(R.string.open_settings)) }
        },
        dismissButton = { TextButton(onClick = close) { Text(str(R.string.later)) } },
    )
}
