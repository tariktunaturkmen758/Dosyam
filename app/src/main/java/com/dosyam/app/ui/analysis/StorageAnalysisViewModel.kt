package com.dosyam.app.ui.analysis

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dosyam.app.AppContainer
import com.dosyam.app.core.analysis.DuplicateFinder
import com.dosyam.app.core.analysis.DuplicateGroup
import com.dosyam.app.core.analysis.FileEntry
import com.dosyam.app.core.analysis.ScanResult
import com.dosyam.app.core.analysis.SimilarImages
import com.dosyam.app.core.analysis.SignatureCache
import com.dosyam.app.core.analysis.SimilarShots
import com.dosyam.app.core.analysis.SimilarVideos
import com.dosyam.app.core.analysis.StorageScanner
import com.dosyam.app.core.ops.FileOp
import com.dosyam.app.core.storage.VolumeInfo
import com.dosyam.app.core.storage.storageVolumes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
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
import java.util.concurrent.atomic.AtomicInteger

data class AnalysisState(
    val scanning: Boolean = false,
    val scannedFiles: Int = 0,
    val currentDir: String = "",
    val result: ScanResult? = null,
    /** null: henüz aranıyor. */
    val duplicates: List<DuplicateGroup>? = null,
    /** Ard arda çekilmiş benzer fotoğraflar (kopya değil); [duplicates] ile birlikte gelir. */
    val similarShots: List<DuplicateGroup> = emptyList(),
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
                fun progress(f: Float) = _state.update { it.copy(duplicateProgress = f.coerceIn(0f, 1f)) }
                // Önce bayt bayt aynı dosyalar; sonra yeniden sıkıştırılmış (ör. WhatsApp) aynı fotoğraflar ve videolar.
                val exact = DuplicateFinder().find(
                    result.sameSizeGroups,
                    onProgress = { done, total -> progress(0.4f * done / total) },
                    isCancelled = { !isActive },
                )
                // Çözme sonuçları önbellekte: yalnız yeni ya da değişmiş dosyalar yeniden çözülür.
                val cacheFile = File(c.app.filesDir, "kopya_ozetleri.bin")
                val cache = SignatureCache.load(cacheFile)
                val fresh = java.util.concurrent.ConcurrentHashMap<String, SignatureCache.Entry>()
                fun cached(e: FileEntry) = cache[e.file.path]?.takeIf { it.matches(e) }
                // Fotoğraf başına çözme pahalı (binlerce fotoğraf): tüm çekirdeklerde paralel.
                val images = result.images
                val done = AtomicInteger()
                val workers = Dispatchers.IO.limitedParallelism(Runtime.getRuntime().availableProcessors())
                val decoded = images.map { e ->
                    async(workers) {
                        val entry = cached(e) ?: runCatching {
                            SimilarImages.dimensions(e.file.path)?.let { d ->
                                SimilarImages.signatureOf(e.file.path, d)?.let { s -> SignatureCache.Entry(e.size, e.lastModified, d.first, d.second, 0, listOf(s)) }
                            }
                        }.getOrNull()
                        entry?.let { fresh[e.file.path] = it }
                        val n = done.incrementAndGet()
                        if (n % 20 == 0) progress(0.4f + 0.45f * n / images.size)
                        e.file.path to entry
                    }
                }.awaitAll().toMap()
                val similarImages = SimilarImages.cluster(
                    images,
                    dims = { decoded[it.file.path]?.let { d -> d.width to d.height } },
                    weight = { it.size },
                    same = { a, b ->
                        isActive && decoded[a.file.path]?.sigs?.single()?.let { x -> decoded[b.file.path]?.sigs?.single()?.let { y -> SimilarImages.same(x, y) } } == true
                    },
                )
                val videos = result.videos
                val metas = videos.map { e ->
                    async(workers) {
                        e to (cached(e)?.let { SimilarVideos.Meta(it.width, it.height, it.durationMs) } ?: SimilarVideos.meta(e.file.path))
                    }
                }.awaitAll().mapNotNull { (e, m) -> m?.let { e to it } }
                progress(0.9f)
                // Kare çıkarmak en pahalı adım (video başına ~1 sn, kod çözücü aynı anda tek iş yapar): yalnız süresi
                // uyan bir eşi olanlarda, önce orta kare; diğer kareler yalnız orta karesi bir eşininkini tutanlarda.
                val needed = metas.filter { (e, m) -> metas.any { (o, n) -> o !== e && SimilarVideos.compatible(m, n) } }
                val frames = HashMap<String, List<SimilarImages.Signature>>()
                fun remember(e: FileEntry, m: SimilarVideos.Meta, sigs: List<SimilarImages.Signature>) {
                    frames[e.file.path] = sigs
                    fresh[e.file.path] = SignatureCache.Entry(e.size, e.lastModified, m.width, m.height, m.durationMs, sigs)
                }
                metas.forEach { (e, m) -> remember(e, m, cached(e)?.sigs.orEmpty()) }
                fun middle(e: FileEntry) = frames[e.file.path]?.let { if (it.size == SimilarVideos.FRAME_POINTS.size) it[1] else it.firstOrNull() }
                needed.forEachIndexed { i, (e, m) ->
                    if (!isActive) return@withContext exact to emptyList()
                    if (middle(e) == null) SimilarVideos.signatures(e.file.path, m, listOf(0.5))?.let { remember(e, m, it) }
                    progress(0.9f + 0.07f * (i + 1) / needed.size)
                }
                fun sameMiddle(a: FileEntry, b: FileEntry) = middle(a)?.let { x -> middle(b)?.let { y ->
                    SimilarImages.same(x, y, SimilarVideos.MAX_HASH_DISTANCE, SimilarVideos.MAX_BLOCK_DIFF)
                } } == true
                val second = needed.filter { (e, m) -> needed.any { (o, n) -> o !== e && SimilarVideos.compatible(m, n) && sameMiddle(e, o) } }
                second.forEachIndexed { i, (e, m) ->
                    if (!isActive) return@withContext exact to emptyList()
                    val mid = middle(e)
                    if (mid != null && frames[e.file.path]?.size != SimilarVideos.FRAME_POINTS.size) {
                        SimilarVideos.signatures(e.file.path, m, listOf(0.25, 0.75))?.let { (a, b) -> remember(e, m, listOf(a, mid, b)) }
                    }
                    progress(0.97f + 0.03f * (i + 1) / second.size)
                }
                val metaOf = metas.associate { (e, m) -> e.file.path to m }
                val similarVideos = SimilarImages.cluster(
                    videos,
                    dims = { metaOf[it.file.path]?.let { m -> m.width to m.height } },
                    weight = { it.size },
                    compatible = { a, b ->
                        val x = metaOf[a.file.path]
                        val y = metaOf[b.file.path]
                        x != null && y != null && SimilarVideos.compatible(x, y)
                    },
                    same = { a, b ->
                        val x = frames[a.file.path]
                        val y = frames[b.file.path]
                        isActive && x != null && y != null && x.size == SimilarVideos.FRAME_POINTS.size && SimilarVideos.same(x, y)
                    },
                )
                runCatching { SignatureCache.save(cacheFile, fresh) }
                val duplicates = SimilarImages.merge(exact, similarImages + similarVideos)
                // Kopyalarda olanlar orada; kalan renkli fotoğraflarda ard arda çekimler.
                val inDuplicates = duplicates.flatMap { g -> g.files.map { it.file.path } }.toHashSet()
                fun shotSig(e: FileEntry) = decoded[e.file.path]?.sigs?.single()
                val shots = SimilarImages.cluster(
                    images.filter { e -> e.file.path !in inDuplicates && shotSig(e)?.let(SimilarShots::eligible) == true },
                    dims = { decoded[it.file.path]?.let { d -> d.width to d.height } },
                    weight = { it.size },
                    compatible = SimilarShots::closeInTime,
                    same = { a, b -> isActive && SimilarShots.same(shotSig(a)!!, shotSig(b)!!) },
                )
                duplicates to shots.map { DuplicateGroup(it, similar = true) }.sortedByDescending { it.wastedBytes }
            }
            _state.update { it.copy(duplicates = groups.first, similarShots = groups.second) }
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
