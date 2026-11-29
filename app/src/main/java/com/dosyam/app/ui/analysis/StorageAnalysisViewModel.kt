package com.dosyam.app.ui.analysis

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dosyam.app.AppContainer
import com.dosyam.app.core.analysis.DuplicateFinder
import com.dosyam.app.core.analysis.DuplicateGroup
import com.dosyam.app.core.analysis.ScanResult
import com.dosyam.app.core.analysis.SimilarImages
import com.dosyam.app.core.analysis.StorageScanner
import com.dosyam.app.core.ops.FileOp
import com.dosyam.app.core.storage.VolumeInfo
import com.dosyam.app.core.storage.storageVolumes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class AnalysisState(
    val scanning: Boolean = false,
    val scannedFiles: Int = 0,
    val currentDir: String = "",
    val result: ScanResult? = null,
    /** null: henüz aranıyor. */
    val duplicates: List<DuplicateGroup>? = null,
    val duplicateProgress: Float = 0f,
    val volumes: List<VolumeInfo> = emptyList(),
    val trashBytes: Long = 0,
    /** Silinmek üzere kuyruğa alınanlar: listelerden düşer (yeniden taramaya kadar). */
    val removed: Set<String> = emptySet(),
)

class StorageAnalysisViewModel(private val c: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(AnalysisState())
    val state: StateFlow<AnalysisState> = _state.asStateFlow()
    private var job: Job? = null

    init {
        // Silme işi bitince: silinemeyenler listeye geri dönsün, Çöp kutusu boyutu güncellensin.
        viewModelScope.launch {
            c.queue.lastChange.drop(1).collect {
                val volumes = _state.value.volumes.ifEmpty { return@collect }
                val (stillThere, trashBytes) = withContext(Dispatchers.IO) {
                    _state.value.removed.filter { File(it).exists() }.toSet() to
                        runCatching { c.trash.list(volumes.map { it.root }).sumOf { it.size } }.getOrDefault(0L)
                }
                _state.update { s -> s.copy(removed = s.removed - stillThere, trashBytes = trashBytes) }
            }
        }
    }

    /** Ekran açıldığında: daha önce taranmadıysa tara. */
    fun start() {
        if (_state.value.result == null && !_state.value.scanning) rescan()
    }

    fun rescan() {
        job?.cancel()
        _state.value = AnalysisState(scanning = true)
        job = viewModelScope.launch {
            val volumes = withContext(Dispatchers.IO) { storageVolumes(c.app) }
            val trashBytes = withContext(Dispatchers.IO) { runCatching { c.trash.list(volumes.map { it.root }).sumOf { it.size } }.getOrDefault(0L) }
            _state.update { it.copy(volumes = volumes, trashBytes = trashBytes) }
            val result = withContext(Dispatchers.IO) {
                StorageScanner().scan(
                    volumes.map { it.root },
                    onProgress = { n, dir -> _state.update { it.copy(scannedFiles = n, currentDir = dir.path) } },
                    isCancelled = { !isActive },
                )
            }
            _state.update { it.copy(scanning = false, result = result, scannedFiles = result.fileCount) }
            val groups = withContext(Dispatchers.IO) {
                // İlk yarı: bayt bayt aynı dosyalar. İkinci yarı: WhatsApp'ın yeniden sıkıştırdığı aynı fotoğraflar.
                val exact = DuplicateFinder().find(
                    result.sameSizeGroups,
                    onProgress = { done, total -> _state.update { it.copy(duplicateProgress = done.toFloat() / total / 2) } },
                    isCancelled = { !isActive },
                )
                val images = result.whatsappImages
                val dims = HashMap<String, Pair<Int, Int>?>()
                images.forEachIndexed { i, e ->
                    if (!isActive) return@withContext exact
                    dims[e.file.path] = runCatching { SimilarImages.dimensions(e.file.path) }.getOrNull()
                    if (i % 50 == 0) _state.update { it.copy(duplicateProgress = 0.5f + 0.1f * i / images.size) }
                }
                var hashed = 0
                val similar = SimilarImages.cluster(
                    images,
                    dims = { dims[it.file.path] },
                    hash = { e ->
                        if (!isActive) return@cluster null
                        if (++hashed % 20 == 0) _state.update { it.copy(duplicateProgress = (0.6f + 0.4f * hashed / images.size).coerceAtMost(1f)) }
                        dims[e.file.path]?.let { d -> runCatching { SimilarImages.hashOf(e.file.path, d) }.getOrNull() }
                    },
                )
                SimilarImages.merge(exact, similar)
            }
            _state.update { it.copy(duplicates = groups) }
        }
    }

    /** Boş klasörler kalıcı silinir (kaybedilecek bir şey yok); diğerleri ayara göre Çöp'e. */
    fun delete(files: List<File>, emptyDirs: Boolean) {
        if (files.isEmpty()) return
        viewModelScope.launch {
            val useTrash = c.settings.settings.first().useTrash
            c.queue.enqueue(if (useTrash && !emptyDirs) FileOp.MoveToTrash(files) else FileOp.DeletePermanently(files))
            _state.update { s -> s.copy(removed = s.removed + files.map { it.path }) }
        }
    }
}
