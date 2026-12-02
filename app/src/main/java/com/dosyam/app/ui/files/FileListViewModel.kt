package com.dosyam.app.ui.files

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dosyam.app.AppContainer
import com.dosyam.app.core.model.Category
import com.dosyam.app.core.model.FileItem
import com.dosyam.app.core.ops.FileOp
import com.dosyam.app.core.util.NameError
import com.dosyam.app.core.util.uniqueName
import com.dosyam.app.core.util.validateName
import com.dosyam.app.core.settings.AppSettings
import com.dosyam.app.core.settings.ViewMode
import com.dosyam.app.core.storage.listDirectory
import com.dosyam.app.core.storage.storageVolumes
import com.dosyam.app.core.storage.volumeRootOf
import com.dosyam.app.core.util.SortOrder
import com.dosyam.app.core.util.sortedFor
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import com.dosyam.app.core.storage.walkAllFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface ListSource {
    data class Folder(val dir: File) : ListSource
    data class OfCategory(val category: Category) : ListSource
    /** str(R.string.all_files): depolamadaki her dosya, en yeni üstte. */
    data object Recent : ListSource
}

/** Klasöre/listeye özel sıralama ve görünüm kaydının anahtarı. */
fun locationKey(source: ListSource): String = when (source) {
    is ListSource.Folder -> source.dir.path
    is ListSource.OfCategory -> "cat:${source.category.name}"
    ListSource.Recent -> "all"
}

/**
 * MediaStore listesi ile dosya sistemi taramasının birleşimi (yol başına bir kez), en yeni üstte.
 * Yalnız taramada olanlar (az sayıda) [stillExists] ile denetlenir: tarama eskiyse silinenler görünmesin.
 */
fun mergeNewestFirst(indexed: List<FileItem>, walked: List<FileItem>, stillExists: (File) -> Boolean = File::exists): List<FileItem> {
    val files = indexed.filter { !it.isDirectory }
    val known = files.mapTo(HashSet(files.size)) { it.file.path }
    val extra = walked.filter { it.file.path !in known && stillExists(it.file) }
    return (files + extra).sortedByDescending { it.lastModified }
}

data class FileListUiState(
    val source: ListSource,
    val title: String = "",
    val chips: List<Pair<String, File>> = emptyList(),
    val items: List<FileItem> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null,
    val selection: Set<File> = emptySet(),
    val viewMode: ViewMode = ViewMode.LIST,
    val sort: SortOrder = SortOrder(),
    val showHidden: Boolean = false,
    val canGoUp: Boolean = false,
    val isFavorite: Boolean = false,
    val useTrash: Boolean = true,
)

/** Kök birimden [dir]'e kadar dokunulabilir yol parçaları. [dir] kökün altında değilse yalnızca kendisi. */
fun pathChips(dir: File, root: File, rootLabel: String): List<Pair<String, File>> {
    val rel = dir.relativeToOrNull(root)
    if (rel == null || rel.path.startsWith("..")) return listOf(dir.name to dir)
    val out = mutableListOf(rootLabel to root)
    var cur = root
    for (part in rel.invariantSeparatorsPath.split('/').filter { it.isNotEmpty() }) {
        cur = File(cur, part)
        out += part to cur
    }
    return out
}

/** Yeniden adlandırma/yeni klasör için Türkçe hata mesajı; sorun yoksa null. Ad önce kırpılır. */
fun nameProblem(name: String, taken: (String) -> Boolean): String? {
    val n = name.trim()
    return when (validateName(n)) {
        NameError.EMPTY -> str(R.string.name_empty)
        NameError.INVALID_CHAR -> str(R.string.name_slash)
        NameError.RESERVED -> str(R.string.name_reserved)
        NameError.TOO_LONG -> str(R.string.name_too_long)
        null -> if (taken(n)) str(R.string.name_taken) else null
    }
}

class FileListViewModel(initial: ListSource, private val c: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(FileListUiState(initial))
    val state: StateFlow<FileListUiState> = _state.asStateFlow()
    private var settings = AppSettings()
    private var loadJob: Job? = null

    /**
     * Kaydırma konumu ViewModel'de durur: bir fotoğraf açılıp geri dönülünce liste ekranı yeniden kurulur,
     * ekranda tutulan konum sıfırlanıp liste başa atıyordu.
     */
    val listState = LazyListState()
    val gridState = LazyGridState()
    /** Klasör başına son kaydırma konumu: alt klasörden geri çıkınca kalınan yere dönülür. */
    private val positions = HashMap<String, Pair<Int, Int>>()
    private var pendingScroll: Pair<Int, Int>? = null

    /** Tüm dosyalar için dosya sistemi taramasının son sonucu (MediaStore'da olmayanlar için). */
    private var walked: List<FileItem> = emptyList()
    private var walkJob: Job? = null

    init {
        viewModelScope.launch {
            combine(c.settings.settings, c.queue.lastChange) { s, _ -> s }.collect { s ->
                settings = s
                reload()
            }
        }
    }

    fun openFolder(dir: File) {
        val old = _state.value.source
        positions[locationKey(old)] = currentPosition()
        pendingScroll = positions[dir.path] ?: (0 to 0)
        _state.value = _state.value.copy(source = ListSource.Folder(dir), selection = emptySet(), items = emptyList(), loading = true)
        reload()
    }

    /** Bir üst klasöre çıkar; birim kökündeyse ya da klasör değilse false. */
    fun goUp(): Boolean {
        if (!_state.value.canGoUp) return false
        val dir = (_state.value.source as ListSource.Folder).dir
        openFolder(dir.parentFile ?: return false)
        return true
    }

    fun refresh() {
        c.mediaIndex.invalidate()
        reload()
    }

    private fun currentPosition(): Pair<Int, Int> =
        if (_state.value.viewMode == ViewMode.LIST) listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        else gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset

    /** Sıralama ve görünüm yalnız açık olan klasöre/listeye kaydedilir; diğer klasörler etkilenmez. */
    fun setSort(o: SortOrder) {
        val key = locationKey(_state.value.source)
        updateSettings { it.copy(locationSorts = it.locationSorts + (key to o)) }
    }

    fun setViewMode(m: ViewMode) {
        val key = locationKey(_state.value.source)
        updateSettings { it.copy(locationViews = it.locationViews + (key to m)) }
    }
    fun toggleHidden() = updateSettings { it.copy(showHidden = !it.showHidden) }

    fun toggleSelect(f: File) {
        val sel = _state.value.selection
        _state.value = _state.value.copy(selection = if (f in sel) sel - f else sel + f)
    }

    // Sürükleyerek seçim: başladığı andaki seçim, başlangıç sırası ve ekleme/çıkarma yönü.
    private var dragBase: Set<File> = emptySet()
    private var dragStart = -1
    private var dragAdding = true

    fun dragSelectStart(index: Int) {
        val st = _state.value
        val f = st.items.getOrNull(index)?.file ?: return
        dragBase = st.selection
        dragStart = index
        dragAdding = f !in dragBase
        dragSelectTo(index)
    }

    fun dragSelectTo(index: Int) {
        if (dragStart < 0) return
        val st = _state.value
        _state.value = st.copy(selection = rangeSelection(dragBase, st.items.map { it.file }, dragStart, index, dragAdding))
    }

    fun selectAll() {
        _state.value = _state.value.copy(selection = _state.value.items.map { it.file }.toSet())
    }

    fun clearSelection() {
        _state.value = _state.value.copy(selection = emptySet())
    }

    private val selected: List<File> get() = _state.value.selection.toList()

    fun copySelection() = toClipboard(isCut = false)
    fun cutSelection() = toClipboard(isCut = true)

    private fun toClipboard(isCut: Boolean) {
        c.clipboard.set(selected, isCut)
        clearSelection()
    }

    fun deleteSelection(permanent: Boolean) {
        c.queue.enqueue(if (permanent) FileOp.DeletePermanently(selected) else FileOp.MoveToTrash(selected))
        clearSelection()
    }

    fun vaultIsSetUp(): Boolean = c.vault.vault.isSetUp()
    fun vaultIsLocked(): Boolean = c.vault.key.value == null

    /** Kasayı PIN'le açar; [onDone] hata mesajı ya da null alır. */
    fun unlockVault(pin: String, onDone: (String?) -> Unit) {
        viewModelScope.launch {
            val key = withContext(Dispatchers.IO) { c.vault.vault.unlock(pin) }
            if (key != null) c.vault.opened(key)
            onDone(if (key == null) str(R.string.pin_wrong) else null)
        }
    }

    fun moveSelectionToVault() {
        val key = c.vault.key.value ?: return
        c.queue.enqueue(FileOp.MoveToVault(selected, key))
        clearSelection()
    }

    /** Anında yeniden adlandırır; hata mesajı ya da null döner. */
    fun rename(file: File, newName: String): String? {
        val dir = file.parentFile ?: return str(R.string.invalid_location)
        val name = newName.trim()
        if (name == file.name) return null
        nameProblem(name) { File(dir, it).exists() }?.let { return it }
        val target = File(dir, name)
        if (!file.renameTo(target)) return str(R.string.rename_failed)
        clearSelection()
        c.notifyChanged(listOf(file, target))
        reload()
        return null
    }

    fun createFolder(name: String): String? {
        val dir = (_state.value.source as? ListSource.Folder)?.dir ?: return str(R.string.mkdir_not_here)
        nameProblem(name) { File(dir, it).exists() }?.let { return it }
        if (!File(dir, name.trim()).mkdir()) return str(R.string.mkdir_failed)
        reload()
        return null
    }

    fun compressSelection(zipName: String) {
        val first = selected.firstOrNull() ?: return
        val dir = first.parentFile ?: return
        val wanted = zipName.trim().let { if (it.endsWith(".zip", ignoreCase = true)) it else "$it.zip" }
        val target = File(dir, uniqueName(wanted, false) { File(dir, it).exists() })
        c.queue.enqueue(FileOp.Compress(selected, target))
        clearSelection()
    }

    fun extract(zip: File) {
        c.queue.enqueue(FileOp.Extract(zip, zip.parentFile ?: return))
    }

    fun toggleFavorite(dir: File) = updateSettings { s ->
        s.copy(favorites = if (dir.path in s.favorites) s.favorites - dir.path else s.favorites + dir.path)
    }

    private fun updateSettings(t: (AppSettings) -> AppSettings) {
        viewModelScope.launch { c.settings.update(t) }
    }

    private fun reload() {
        val source = _state.value.source
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            val s = settings
            val key = locationKey(source)
            val sort = s.locationSorts[key] ?: s.sort
            val defaultView = if (source == ListSource.Recent) ViewMode.GALLERY else s.viewMode
            val viewMode = s.locationViews[key] ?: defaultView
            val base = _state.value.copy(viewMode = viewMode, sort = sort, showHidden = s.showHidden, useTrash = s.useTrash)
            _state.value = when (source) {
                is ListSource.Folder -> {
                    val (items, root, label) = withContext(Dispatchers.IO) {
                        val root = volumeRootOf(c.app, source.dir)
                        val label = storageVolumes(c.app).firstOrNull { it.root == root }?.label ?: root.name
                        Triple(listDirectory(source.dir, s.showHidden)?.sortedFor(sort), root, label)
                    }
                    base.copy(
                        title = if (source.dir == root) label else source.dir.name,
                        chips = pathChips(source.dir, root, label),
                        items = items.orEmpty(),
                        error = if (items == null) str(R.string.folder_unreadable) else null,
                        canGoUp = source.dir != root && source.dir.parentFile != null,
                        isFavorite = source.dir.path in s.favorites,
                    )
                }
                is ListSource.OfCategory -> base.copy(title = source.category.label, items = c.mediaIndex.list(source.category), error = null)
                ListSource.Recent -> {
                    startWalk()
                    val items = withContext(Dispatchers.Default) { mergeNewestFirst(c.mediaIndex.snapshot(), walked) }
                    base.copy(title = str(R.string.all_files), items = items, error = null)
                }
            }.let { st ->
                // Silinen/taşınan öğeler seçimden düşsün.
                val existing = st.items.map { it.file }.toSet()
                st.copy(loading = false, selection = st.selection.filter { it in existing }.toSet())
            }
            pendingScroll?.let { (index, offset) ->
                pendingScroll = null
                listState.requestScrollToItem(index, offset)
                gridState.requestScrollToItem(index, offset)
            }
        }
    }

    /** Depolamayı arka planda tarar; bitince liste MediaStore'da olmayan dosyalarla tamamlanır. */
    private fun startWalk() {
        if (walkJob?.isActive == true) return
        walkJob = viewModelScope.launch {
            val found = withContext(Dispatchers.IO) { walkAllFiles(storageVolumes(c.app).map { it.root }) }
            walked = found
            if (_state.value.source == ListSource.Recent) {
                val items = withContext(Dispatchers.Default) { mergeNewestFirst(c.mediaIndex.snapshot(), found) }
                _state.value = _state.value.copy(items = items)
            }
        }
    }
}
