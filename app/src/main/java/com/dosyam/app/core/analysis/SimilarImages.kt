package com.dosyam.app.core.analysis

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface

/**
 * Görüntüsü aynı ama baytları farklı resimler (WhatsApp her gönderimde yeniden sıkıştırır, adlar da farklı olur).
 * İki ölçüt birlikte aranır: 9x8 gri küçültmenin 64 bitlik "fark özeti" (dHash) en çok [MAX_HASH_DISTANCE] bit farklı
 * olmalı ve 32x32 renkli küçültmenin hiçbir bölgesi belirgin farklı olmamalı ([MAX_BLOCK_DIFF]). Yalnız dHash'e
 * bakınca düz renkli iki farklı resim (yazı tahtası ile gökyüzü) ya da bir bölgesi değişmiş fotoğraf (fosforlu kalemle
 * işaretlenmiş sayfa) aynı sanılıyordu. Eşikler dar tutulur: art arda çekilmiş benzer kareler değil, yalnız aynı
 * fotoğrafın kopyaları yakalansın. Videolar da kareleriyle aynı ölçütü kullanır ([SimilarVideos]).
 */
object SimilarImages {
    const val HASH_W = 9
    const val HASH_H = 8
    const val THUMB = 32
    const val MAX_HASH_DISTANCE = 3
    const val MAX_BLOCK_DIFF = 6.0

    /**
     * Resim en kısa kenarı en az bu kadar kalacak şekilde küçük çözülür. Telefonda ölçüldü (384 WhatsApp kopya adayı):
     * 128'de 32x32 renkli küçültme gürültülü kalıyor ve gerçek kopyaların yarısı kaçıyordu; 256'da neredeyse hepsi
     * yakalanıyor, süre hemen hemen aynı (çözme zamanının çoğu dosyayı okumak).
     */
    const val DECODE_MIN_SIDE = 256

    /** Karşılaştırma özeti: dHash ve [THUMB]x[THUMB] renkli küçültme (R, G, B sırayla, satır satır). */
    class Signature(val hash: Long, val thumb: IntArray)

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

    /**
     * [gray] (w x h) resmini her çıktı pikseli kendi bölgesinin ortalaması olacak şekilde küçültür. Bitmap.createScaledBitmap
     * büyük oranda her bölgeden yalnız birkaç piksele bakar; WhatsApp'ın her gönderimde farklı sıkıştırması o pikselleri
     * değiştirdiğinden aynı fotoğrafın kopyalarının özetleri uzaklaşıyordu.
     */
    fun boxDownscale(gray: IntArray, w: Int, h: Int, outW: Int = HASH_W, outH: Int = HASH_H): IntArray {
        require(gray.size == w * h && w >= outW && h >= outH)
        return IntArray(outW * outH) { i ->
            val ox = i % outW
            val oy = i / outW
            val x0 = ox * w / outW
            val x1 = (ox + 1) * w / outW
            val y0 = oy * h / outH
            val y1 = (oy + 1) * h / outH
            var sum = 0L
            for (y in y0 until y1) for (x in x0 until x1) sum += gray[y * w + x]
            (sum / ((x1 - x0) * (y1 - y0))).toInt()
        }
    }

    fun distance(a: Long, b: Long): Int = java.lang.Long.bitCount(a xor b)

    /** İki [THUMB]x[THUMB] renkli küçültmenin 4x4 piksellik bloklarındaki en büyük ortalama mutlak fark (0-255). */
    fun worstBlockDiff(a: IntArray, b: IntArray): Double {
        require(a.size == b.size && a.size == THUMB * THUMB * 3)
        val plane = THUMB * THUMB
        var worst = 0.0
        for (by in 0 until THUMB / 4) for (bx in 0 until THUMB / 4) {
            var sum = 0
            for (y in by * 4 until by * 4 + 4) for (x in bx * 4 until bx * 4 + 4) {
                val i = y * THUMB + x
                for (c in 0 until 3) sum += kotlin.math.abs(a[c * plane + i] - b[c * plane + i])
            }
            worst = maxOf(worst, sum / 48.0)
        }
        return worst
    }

    fun same(a: Signature, b: Signature, maxDistance: Int = MAX_HASH_DISTANCE, maxBlockDiff: Double = MAX_BLOCK_DIFF): Boolean =
        distance(a.hash, b.hash) <= maxDistance && worstBlockDiff(a.thumb, b.thumb) < maxBlockDiff

    /** [argb] (w x h, satır satır) piksellerden özet; [THUMB]'dan küçükse null. */
    fun signatureOf(argb: IntArray, w: Int, h: Int): Signature? {
        if (w < THUMB || h < THUMB) return null
        val r = IntArray(argb.size) { (argb[it] shr 16) and 0xFF }
        val g = IntArray(argb.size) { (argb[it] shr 8) and 0xFF }
        val b = IntArray(argb.size) { argb[it] and 0xFF }
        val gray = IntArray(argb.size) { (r[it] * 299 + g[it] * 587 + b[it] * 114) / 1000 }
        val thumb = boxDownscale(r, w, h, THUMB, THUMB) + boxDownscale(g, w, h, THUMB, THUMB) + boxDownscale(b, w, h, THUMB, THUMB)
        return Signature(dHash(boxDownscale(gray, w, h)), thumb)
    }

    fun signatureOf(bmp: Bitmap): Signature? {
        val px = IntArray(bmp.width * bmp.height)
        bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
        return signatureOf(px, bmp.width, bmp.height)
    }

    /**
     * Aynı görüntüdeki dosyaları gruplar; 2'den az elemanlı gruplar dönmez. Büyükten küçüğe ([weight]) gidilir: her dosya,
     * en-boy oranı en çok [ratioTolerance] farklı (çözünürlük farklı olabilir), [compatible] ve [same] olan ilk grubun
     * ilkine (en büyüğüne, saklanacak olana) katılır. Her üye saklanacak olanla doğrudan karşılaştırıldığından
     * benzerlik zinciri farklı fotoğrafları birleştiremez. [same] pahalıdır: yalnız oranı yakın, uyumlu çiftlerde çağrılır.
     */
    fun <T> cluster(
        items: List<T>,
        dims: (T) -> Pair<Int, Int>?,
        weight: (T) -> Long,
        same: (T, T) -> Boolean,
        compatible: (T, T) -> Boolean = { _, _ -> true },
        ratioTolerance: Double = 0.01,
    ): List<List<T>> {
        fun near(a: Double, b: Double) = kotlin.math.abs(a - b) <= minOf(a, b) * ratioTolerance
        val groups = mutableListOf<Pair<Double, MutableList<T>>>()
        items.mapNotNull { item -> dims(item)?.let { (w, h) -> item to w.toDouble() / h } }
            .sortedByDescending { weight(it.first) }
            .forEach { (item, r) ->
                val home = groups.firstOrNull { (gr, members) ->
                    near(gr, r) && compatible(members[0], item) && same(members[0], item)
                }
                if (home != null) home.second += item else groups += r to mutableListOf(item)
            }
        return groups.map { it.second }.filter { it.size >= 2 }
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

    /** EXIF'teki döndürme açısı: kamera fotoğrafı yan kaydedip EXIF'le döndürür, WhatsApp kopyası ise düz kaydedilir. */
    private fun rotationOf(path: String): Int = runCatching {
        when (ExifInterface(path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90
            ExifInterface.ORIENTATION_ROTATE_180 -> 180
            ExifInterface.ORIENTATION_ROTATE_270 -> 270
            else -> 0
        }
    }.getOrDefault(0)

    /** Resmin göründüğü yöndeki en-boyu (yalnız başlık okunur); okunamazsa null. */
    fun dimensions(path: String): Pair<Int, Int>? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, o)
        if (o.outWidth <= 0 || o.outHeight <= 0) return null
        return if (rotationOf(path) % 180 == 90) o.outHeight to o.outWidth else o.outWidth to o.outHeight
    }

    /** Resmi küçük çözüp göründüğü yöne çevirir ve özetini çıkarır; çözülemezse null. */
    fun signatureOf(path: String, dims: Pair<Int, Int>, minSide: Int = DECODE_MIN_SIDE): Signature? {
        var sample = 1
        while (minOf(dims.first, dims.second) / (sample * 2) >= minSide) sample *= 2
        val decoded = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val rotation = rotationOf(path)
        val bmp = if (rotation == 0) decoded else {
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, Matrix().apply { postRotate(rotation.toFloat()) }, true)
                .also { if (it !== decoded) decoded.recycle() }
        }
        return signatureOf(bmp).also { bmp.recycle() }
    }
}
