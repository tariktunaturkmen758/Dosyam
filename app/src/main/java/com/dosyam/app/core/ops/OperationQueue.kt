package com.dosyam.app.core.ops

import com.dosyam.app.core.util.formatEta
import com.dosyam.app.core.util.formatSpeed
import com.dosyam.app.core.util.uniqueName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.dosyam.app.core.vault.Vault
import com.dosyam.app.core.vault.VaultItem
import com.dosyam.app.core.vault.VaultKey
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

sealed interface FileOp {
    data class Copy(val sources: List<File>, val destDir: File) : FileOp
    data class Move(val sources: List<File>, val destDir: File) : FileOp
    data class MoveToTrash(val files: List<File>) : FileOp
    data class DeletePermanently(val files: List<File>) : FileOp
    data class Restore(val entries: List<TrashEntry>) : FileOp
    data class PurgeTrash(val entries: List<TrashEntry>) : FileOp
    data class Compress(val sources: List<File>, val target: File) : FileOp
    data class Extract(val zip: File, val destDir: File) : FileOp
    /** [key]: kasanın açık oturumu; iş kuyrukta beklerken kasa kilitlense de işlem tamamlanır. */
    data class MoveToVault(val files: List<File>, val key: VaultKey) : FileOp
    /** Eski yeri artık yazılamıyorsa [fallbackDir]'e çıkarılır. */
    data class RestoreFromVault(val items: List<VaultItem>, val key: VaultKey, val fallbackDir: File) : FileOp
    /**
     * Tek parça bir iş (PDF araçları gibi): [work] oluşturduğu dosyaları döndürür, ilerlemeyi adım adım bildirir.
     * [label] kartta "…ılıyor" başlığı, [done] bitince gösterilen cümle.
     */
    class Task(
        val label: String,
        val done: String,
        val work: (cancelled: () -> Boolean, progress: (done: Int, total: Int) -> Unit) -> List<File>,
    ) : FileOp
}

fun FileOp.title(): String = when (this) {
    is FileOp.Copy -> "Kopyalanıyor"
    is FileOp.Move -> "Taşınıyor"
    is FileOp.MoveToTrash -> "Çöpe atılıyor"
    is FileOp.DeletePermanently -> "Siliniyor"
    is FileOp.Restore -> "Geri yükleniyor"
    is FileOp.PurgeTrash -> "Çöp boşaltılıyor"
    is FileOp.Compress -> "Sıkıştırılıyor"
    is FileOp.Extract -> "Çıkarılıyor"
    is FileOp.MoveToVault -> "Kasaya taşınıyor"
    is FileOp.RestoreFromVault -> "Kasadan çıkarılıyor"
    is FileOp.Task -> label
}

private fun FileOp.doneVerb(): String = when (this) {
    is FileOp.Copy -> "kopyalandı"
    is FileOp.Move -> "taşındı"
    is FileOp.MoveToTrash -> "çöp kutusuna taşındı"
    is FileOp.DeletePermanently -> "silindi"
    is FileOp.Restore -> "geri yüklendi"
    is FileOp.PurgeTrash -> "kalıcı olarak silindi"
    is FileOp.Compress -> "sıkıştırıldı"
    is FileOp.Extract -> "çıkarıldı"
    is FileOp.MoveToVault -> "kasaya taşındı"
    is FileOp.RestoreFromVault -> "kasadan çıkarıldı"
    is FileOp.Task -> done
}

/** "12 öğe kopyalandı", "1 öğe taşındı, 2 hata", "İşlem iptal edildi". */
fun OpResult.summary(op: FileOp): String {
    if (cancelled) return "İşlem iptal edildi"
    if (op is FileOp.Task) return if (failures.isEmpty()) op.done else failures.first().reason
    val base = "$done öğe ${op.doneVerb()}"
    return if (failures.isEmpty()) base else "$base, ${failures.size} hata"
}

sealed interface OpState {
    data object Idle : OpState
    data class Running(
        val op: FileOp,
        val progress: OpProgress,
        val bytesPerSecond: Double,
        val etaSeconds: Long?,
        val queued: Int,
    ) : OpState
    data class Finished(val op: FileOp, val result: OpResult) : OpState
}

/** Bayt tabanlı işlemlerde "%45 | 245,1 MB/s | 12 sn kaldı", öğe tabanlılarda "3 / 10". */
fun OpState.Running.statusLine(): String {
    val p = progress
    if (p.totalBytes <= 0) return "Hazırlanıyor…"
    val byteOp = op is FileOp.Copy || op is FileOp.Move || op is FileOp.Compress || op is FileOp.Extract ||
        op is FileOp.MoveToVault || op is FileOp.RestoreFromVault
    if (!byteOp) return "${p.bytesDone} / ${p.totalBytes}"
    val percent = (p.bytesDone * 100 / p.totalBytes).toInt()
    val parts = mutableListOf("%$percent", formatSpeed(bytesPerSecond))
    etaSeconds?.let { parts += "${formatEta(it)} kaldı" }
    return parts.joinToString(" | ")
}

class PendingConflict(val existing: File, val decide: (ConflictDecision) -> Unit)

/** Değiştiren tüm dosya işlemleri bu kuyrukta, sırayla çalışır. */
class OperationQueue(
    private val engine: CopyEngine,
    private val trash: Trash,
    private val scope: CoroutineScope,
    private val onTouched: (List<File>) -> Unit,
    private val clock: () -> Long = System::currentTimeMillis,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val vault: Vault? = null,
) {
    private val _state = MutableStateFlow<OpState>(OpState.Idle)
    val state: StateFlow<OpState> = _state.asStateFlow()

    private val _conflict = MutableStateFlow<PendingConflict?>(null)
    val conflict: StateFlow<PendingConflict?> = _conflict.asStateFlow()

    /** Her işlem bitişinde güncellenir; listeler bunu izleyip yenilenir. */
    private val _lastChange = MutableStateFlow(0L)
    val lastChange: StateFlow<Long> = _lastChange.asStateFlow()

    @Volatile private var pendingAnswer: CompletableDeferred<ConflictDecision>? = null

    private val channel = Channel<FileOp>(Channel.UNLIMITED)
    private val pending = AtomicInteger(0)
    private val cancelFlag = AtomicBoolean(false)

    init {
        scope.launch {
            for (op in channel) {
                pending.decrementAndGet()
                cancelFlag.set(false)
                // Beklenmeyen bir istisna kuyruğu öldürmesin ya da uygulamayı çökertmesin.
                val result = try {
                    execute(op)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    OpResult(0, 0, listOf(OpFailure("", "Beklenmeyen hata: ${e.message ?: e.javaClass.simpleName}")), false, emptyList())
                }
                onTouched(result.touched)
                _lastChange.value = clock()
                _state.value = OpState.Finished(op, result.copy(cancelled = result.cancelled || cancelFlag.get()))
            }
        }
    }

    fun enqueue(op: FileOp) {
        pending.incrementAndGet()
        channel.trySend(op)
    }

    fun cancelCurrent() {
        cancelFlag.set(true)
        pendingAnswer?.complete(ConflictDecision(ConflictResolution.SKIP, applyToAll = true))
    }

    fun dismissFinished() {
        if (_state.value is OpState.Finished) _state.value = OpState.Idle
    }

    private suspend fun execute(op: FileOp): OpResult {
        val meter = SpeedMeter()
        var lastEmit = Long.MIN_VALUE
        fun publish(p: OpProgress, force: Boolean = false) {
            val now = clock()
            meter.record(p.bytesDone, now)
            if (!force && now - lastEmit < 250) return
            lastEmit = now
            _state.value = OpState.Running(op, p, meter.bytesPerSecond(), meter.etaSeconds(p.totalBytes - p.bytesDone), pending.get())
        }
        publish(OpProgress(0, 0, 0, 0, ""), force = true)
        val cancelled = { cancelFlag.get() }
        return withContext(ioDispatcher) {
            when (op) {
                is FileOp.Copy -> engine.copy(op.sources, op.destDir, cancelled, ::askConflict, ::publish)
                is FileOp.Move -> engine.move(op.sources, op.destDir, cancelled, ::askConflict, ::publish)
                is FileOp.MoveToTrash -> perItem(op.files.map { it to it.name }, cancelled, ::publish) { f ->
                    val gone = f.walkTopDown().toList()
                    trash.moveToTrash(f)
                    gone
                }
                is FileOp.DeletePermanently -> perItem(op.files.map { it to it.name }, cancelled, ::publish) { f ->
                    val gone = f.walkTopDown().toList()
                    if (!f.deleteRecursively()) throw IOException("Silinemedi: ${f.name}")
                    gone
                }
                is FileOp.Restore -> perItem(op.entries.map { it to it.name }, cancelled, ::publish) { e ->
                    trash.restore(e).walkTopDown().toList()
                }
                is FileOp.PurgeTrash -> perItem(op.entries.map { it to it.name }, cancelled, ::publish) { e ->
                    trash.deletePermanently(e)
                    emptyList()
                }
                is FileOp.Compress -> single(cancelled) {
                    // Ad, kuyrukta beklerken alınmış olabilir: çalışma anında yeniden benzersizleştir.
                    val dir = op.target.parentFile ?: throw IOException("Geçersiz hedef")
                    val target = File(dir, uniqueName(op.target.name, false) { File(dir, it).exists() })
                    val total = op.sources.sumOf { s -> s.walkTopDown().filter { it.isFile }.sumOf { it.length() } }
                    ZipOps.zip(op.sources, target, { b -> publish(OpProgress(b, total, 0, 1, target.name)) }, cancelled)
                    listOf(target)
                }
                is FileOp.Extract -> single(cancelled) {
                    val total = ZipOps.uncompressedSize(op.zip)
                    ZipOps.unzip(op.zip, op.destDir, { b -> publish(OpProgress(b, total, 0, 1, op.zip.name)) }, cancelled)
                        .walkTopDown().toList()
                }
                is FileOp.MoveToVault -> moveToVault(op, cancelled, ::publish)
                is FileOp.RestoreFromVault -> restoreFromVault(op, cancelled, ::publish)
                is FileOp.Task -> single(cancelled) {
                    op.work(cancelled) { d, t -> publish(OpProgress(d.toLong(), t.toLong(), d, t, ""), false) }
                }
            }
        }
    }

    /** Klasörler dosyalarına açılır; her dosya şifrelenip doğrulandıktan sonra silinir, boşalan klasörler de. */
    private fun moveToVault(op: FileOp.MoveToVault, cancelled: () -> Boolean, publish: (OpProgress, Boolean) -> Unit): OpResult {
        val v = vault ?: throw IOException("Kasa kullanılamıyor")
        val files = op.files.flatMap { if (it.isDirectory) it.walkTopDown().filter(File::isFile).toList() else listOf(it) }
        val sizes = files.map { it.length() }
        val result = byteSteps(files, sizes.sum(), sizes, { it.name }, cancelled, publish) { f, onBytes ->
            v.add(op.key, f, clock(), onBytes, cancelled)
            listOf(f)
        }
        op.files.filter { it.isDirectory }.forEach { d ->
            d.walkBottomUp().filter { it.isDirectory && it.list()?.isEmpty() == true }.forEach { it.delete() }
        }
        return result.copy(touched = result.touched + op.files.filter { !it.exists() })
    }

    private fun restoreFromVault(op: FileOp.RestoreFromVault, cancelled: () -> Boolean, publish: (OpProgress, Boolean) -> Unit): OpResult {
        val v = vault ?: throw IOException("Kasa kullanılamıyor")
        val sizes = op.items.map { it.size }
        return byteSteps(op.items, sizes.sum(), sizes, { it.name }, cancelled, publish) { item, onBytes ->
            listOf(v.restore(op.key, item, op.fallbackDir, onBytes, cancelled))
        }
    }

    /** Bayt ilerlemeli, öğe öğe işlem: bir öğenin hatası diğerlerini durdurmaz, iptal durdurur. */
    private inline fun <T> byteSteps(
        items: List<T>,
        total: Long,
        sizes: List<Long>,
        name: (T) -> String,
        cancelled: () -> Boolean,
        crossinline publish: (OpProgress, Boolean) -> Unit,
        action: (T, (Long) -> Unit) -> List<File>,
    ): OpResult {
        val failures = ArrayList<OpFailure>()
        val touched = ArrayList<File>()
        var done = 0
        var base = 0L
        for ((i, item) in items.withIndex()) {
            if (cancelled()) return OpResult(done, 0, failures, true, touched)
            val n = name(item)
            val start = base
            try {
                touched += action(item) { b -> publish(OpProgress(start + b, total, i, items.size, n), false) }
                done++
            } catch (e: OperationCancelledException) {
                return OpResult(done, 0, failures, true, touched)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failures += OpFailure(n, e.message ?: "Bilinmeyen hata")
            }
            base += sizes[i]
        }
        publish(OpProgress(total, total, items.size, items.size, ""), true)
        return OpResult(done, 0, failures, false, touched)
    }

    /**
     * Kullanıcıya sorar. Yalnızca BU sorunun cevabı onu kapatır: eski bir diyalogdan gelen gecikmiş dokunuş
     * yeni soruyu silemez (aksi halde kuyruk sonsuza kadar bekler). İptal bekleyen soruyu her zaman çözer.
     */
    private suspend fun askConflict(existing: File): ConflictDecision {
        if (cancelFlag.get()) return ConflictDecision(ConflictResolution.SKIP, applyToAll = true)
        val answer = CompletableDeferred<ConflictDecision>()
        lateinit var pending: PendingConflict
        pending = PendingConflict(existing) { d -> if (answer.complete(d)) _conflict.compareAndSet(pending, null) }
        pendingAnswer = answer
        _conflict.value = pending
        if (cancelFlag.get()) answer.complete(ConflictDecision(ConflictResolution.SKIP, applyToAll = true))
        try {
            return answer.await()
        } finally {
            _conflict.compareAndSet(pending, null)
            pendingAnswer = null
        }
    }

    /** Öğe öğe ilerleyen işlemler (çöp, silme, geri yükleme). [action] etkilenen yolları döndürür. */
    private inline fun <T> perItem(
        items: List<Pair<T, String>>,
        cancelled: () -> Boolean,
        publish: (OpProgress, Boolean) -> Unit,
        action: (T) -> List<File>,
    ): OpResult {
        val failures = ArrayList<OpFailure>()
        val touched = ArrayList<File>()
        var done = 0
        for ((i, pair) in items.withIndex()) {
            val (item, name) = pair
            if (cancelled()) return OpResult(done, 0, failures, true, touched)
            publish(OpProgress(i.toLong(), items.size.toLong(), i, items.size, name), false)
            try {
                touched += action(item)
                done++
            } catch (e: IOException) {
                failures += OpFailure(name, e.message ?: "Bilinmeyen hata")
            }
        }
        publish(OpProgress(items.size.toLong(), items.size.toLong(), items.size, items.size, ""), true)
        return OpResult(done, 0, failures, false, touched)
    }

    private inline fun single(cancelled: () -> Boolean, action: () -> List<File>): OpResult = try {
        OpResult(1, 0, emptyList(), false, action())
    } catch (e: OperationCancelledException) {
        OpResult(0, 0, emptyList(), true, emptyList())
    } catch (e: IOException) {
        OpResult(0, 0, listOf(OpFailure("", e.message ?: "Bilinmeyen hata")), cancelled(), emptyList())
    }
}
