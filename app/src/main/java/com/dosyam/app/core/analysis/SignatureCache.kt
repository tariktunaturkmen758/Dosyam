package com.dosyam.app.core.analysis

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File

/**
 * Kopya aramasının pahalı sonuçları (resim/video boyutu, süre, kare özetleri) dosya başına saklanır: sonraki
 * taramalarda yalnız yeni ya da değişmiş (boyutu veya tarihi farklı) dosyalar yeniden çözülür.
 * Videolarda [Entry.sigs] boş (henüz kare çıkarılmadı), tek (orta kare) ya da [SimilarVideos.FRAME_POINTS] kadardır.
 */
object SignatureCache {
    private const val VERSION = 1

    class Entry(
        val size: Long,
        val modified: Long,
        val width: Int,
        val height: Int,
        val durationMs: Long,
        val sigs: List<SimilarImages.Signature>,
    ) {
        fun matches(e: FileEntry) = size == e.size && modified == e.lastModified
    }

    /** Okunamaz ya da sürümü farklıysa boş. */
    fun load(file: File): Map<String, Entry> = runCatching {
        DataInputStream(file.inputStream().buffered()).use { inp ->
            if (inp.readInt() != VERSION) return emptyMap()
            val n = inp.readInt()
            HashMap<String, Entry>(n * 2).apply {
                repeat(n) {
                    val path = inp.readUTF()
                    val size = inp.readLong()
                    val modified = inp.readLong()
                    val w = inp.readInt()
                    val h = inp.readInt()
                    val d = inp.readLong()
                    val sigs = List(inp.readInt()) {
                        val hash = inp.readLong()
                        val bytes = ByteArray(SimilarImages.THUMB * SimilarImages.THUMB * 3).also { b -> inp.readFully(b) }
                        SimilarImages.Signature(hash, IntArray(bytes.size) { i -> bytes[i].toInt() and 0xFF })
                    }
                    put(path, Entry(size, modified, w, h, d, sigs))
                }
            }
        }
    }.getOrDefault(emptyMap())

    /** Önce geçici dosyaya yazılır: yarıda kalan yazma eski önbelleği bozmaz. */
    fun save(file: File, entries: Map<String, Entry>) {
        val tmp = File(file.path + ".tmp")
        DataOutputStream(tmp.outputStream().buffered()).use { out ->
            out.writeInt(VERSION)
            out.writeInt(entries.size)
            for ((path, e) in entries) {
                out.writeUTF(path)
                out.writeLong(e.size)
                out.writeLong(e.modified)
                out.writeInt(e.width)
                out.writeInt(e.height)
                out.writeLong(e.durationMs)
                out.writeInt(e.sigs.size)
                for (s in e.sigs) {
                    out.writeLong(s.hash)
                    out.write(ByteArray(s.thumb.size) { s.thumb[it].toByte() })
                }
            }
        }
        if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
    }
}
