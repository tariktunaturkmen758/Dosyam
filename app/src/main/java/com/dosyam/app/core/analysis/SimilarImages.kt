package com.dosyam.app.core.analysis

import android.graphics.Bitmap
import android.graphics.BitmapFactory

/**
 * Görüntüsü aynı ama baytları farklı resimler (WhatsApp her gönderimde yeniden sıkıştırır, adlar da farklı olur).
 * Her resmin 9x8 gri küçültmesinden 64 bitlik "fark özeti" (dHash) çıkarılır; aynı en-boydaki resimlerden özetleri
 * en çok [maxDistance] bit farklı olanlar aynı fotoğraf sayılır. Eşik dar tutulur: art arda çekilmiş benzer
 * kareler değil, yalnız aynı fotoğrafın kopyaları yakalansın.
 */
object SimilarImages {
    const val HASH_W = 9
    const val HASH_H = 8

    /** [gray]: HASH_W x HASH_H gri değer, satır satır. Her satırda soldaki sağdakinden parlaksa bit 1. */
    fun dHash(gray: IntArray): Long {
        require(gray.size == HASH_W * HASH_H)
        var h = 0L
        var bit = 0
        for (y in 0 until HASH_H) for (x in 0 until HASH_W - 1) {
            if (gray[y * HASH_W + x] > gray[y * HASH_W + x + 1]) h = h or (1L shl bit)
            bit++
        }
        return h
    }

    fun distance(a: Long, b: Long): Int = java.lang.Long.bitCount(a xor b)

    /** Aynı en-boy ([dims]) içinde özetleri yakın olanları kümeler; 2'den az elemanlı kümeler dönmez. */
    fun <T> cluster(items: List<T>, dims: (T) -> Pair<Int, Int>?, hash: (T) -> Long?, maxDistance: Int = 3): List<List<T>> {
        val out = mutableListOf<List<T>>()
        for ((_, bucket) in items.groupBy(dims)) {
            if (bucket.size < 2) continue
            val hashed = bucket.mapNotNull { item -> hash(item)?.let { item to it } }
            val parent = IntArray(hashed.size) { it }
            fun find(i: Int): Int {
                var r = i
                while (parent[r] != r) r = parent[r]
                return r
            }
            for (i in hashed.indices) for (j in i + 1 until hashed.size) {
                if (distance(hashed[i].second, hashed[j].second) <= maxDistance) parent[find(i)] = find(j)
            }
            hashed.indices.groupBy(::find).values.filter { it.size >= 2 }.forEach { idx -> out += idx.map { hashed[it].first } }
        }
        return out
    }

    /**
     * Aynı dosya grupları ile benzer resim kümelerini birleştirir: bir dosya en fazla bir grupta olur.
     * Bir benzer küme, aynı dosya grubundan biriyle örtüşürse ikisi tek grup olur ve "benzer" sayılır.
     */
    fun merge(exact: List<DuplicateGroup>, similar: List<List<FileEntry>>): List<DuplicateGroup> {
        val ids = HashMap<String, Int>()
        val entries = ArrayList<FileEntry>()
        fun id(e: FileEntry) = ids.getOrPut(e.file.path) { entries += e; entries.size - 1 }
        exact.forEach { g -> g.files.forEach(::id) }
        similar.forEach { g -> g.forEach(::id) }
        val parent = IntArray(entries.size) { it }
        fun find(i: Int): Int {
            var r = i
            while (parent[r] != r) r = parent[r]
            return r
        }
        fun union(files: List<FileEntry>) {
            val first = find(id(files.first()))
            files.drop(1).forEach { parent[find(id(it))] = first }
        }
        exact.forEach { union(it.files) }
        similar.forEach { union(it) }
        val exactRootSizes = exact.associate { g -> find(id(g.files.first())) to g.files.size }
        return entries.indices.groupBy(::find).filter { it.value.size >= 2 }.map { (root, idx) ->
            DuplicateGroup(idx.map { entries[it] }, similar = exactRootSizes[root] != idx.size)
        }.sortedByDescending { it.wastedBytes }
    }

    /** Resmin en-boyu (yalnız başlık okunur); okunamazsa null. */
    fun dimensions(path: String): Pair<Int, Int>? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, o)
        return if (o.outWidth > 0 && o.outHeight > 0) o.outWidth to o.outHeight else null
    }

    /** Resmi küçük çözüp dHash'ini çıkarır; çözülemezse null. */
    fun hashOf(path: String, dims: Pair<Int, Int>): Long? {
        var sample = 1
        while (minOf(dims.first, dims.second) / (sample * 2) >= 64) sample *= 2
        val bmp = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val small = Bitmap.createScaledBitmap(bmp, HASH_W, HASH_H, true)
        val px = IntArray(HASH_W * HASH_H)
        small.getPixels(px, 0, HASH_W, 0, 0, HASH_W, HASH_H)
        if (small !== bmp) small.recycle()
        bmp.recycle()
        val gray = IntArray(px.size) { i ->
            val c = px[i]
            (((c shr 16) and 0xFF) * 299 + ((c shr 8) and 0xFF) * 587 + (c and 0xFF) * 114) / 1000
        }
        return dHash(gray)
    }
}
