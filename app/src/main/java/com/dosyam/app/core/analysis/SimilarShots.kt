package com.dosyam.app.core.analysis

/**
 * Ard arda çekilmiş, neredeyse aynı fotoğraflar (kopya değil: poz, ifade biraz farklı). Kopyalardan gevşek ölçüt,
 * ama yalnız en çok [MAX_TIME_DIFF_MS] arayla kaydedilmiş, renkli fotoğraflarda.
 *
 * Eşikler telefondaki ~4800 fotoğraftan: rastgele 20 çiftin 17'si gerçekten ard arda çekim. Defter/belge sayfaları
 * aynı ölçüte göre birbirine çok benzer ama renksizdir ([MIN_COLORFULNESS] ile ayrılır: etiketli örnekte sayfalar
 * 18 ve altı, çekimler 17 ve üstü). Bir bölgesi tamamen farklı olanlar (siyah zeminli farklı çıkartmalar) ayrı sayılır.
 */
object SimilarShots {
    const val MAX_HASH_DISTANCE = 10
    const val MAX_BLOCK_DIFF = 100.0
    const val MIN_COLORFULNESS = 16.0
    const val MAX_TIME_DIFF_MS = 2 * 60 * 1000L

    /** Küçültmedeki piksellerin ortalama renk doygunluğu (en büyük - en küçük kanal, 0-255). */
    fun colorfulness(s: SimilarImages.Signature): Double {
        val plane = SimilarImages.THUMB * SimilarImages.THUMB
        var sum = 0
        for (i in 0 until plane) {
            val r = s.thumb[i]
            val g = s.thumb[plane + i]
            val b = s.thumb[2 * plane + i]
            sum += maxOf(r, g, b) - minOf(r, g, b)
        }
        return sum.toDouble() / plane
    }

    fun eligible(s: SimilarImages.Signature): Boolean = colorfulness(s) >= MIN_COLORFULNESS

    fun closeInTime(a: FileEntry, b: FileEntry): Boolean = kotlin.math.abs(a.lastModified - b.lastModified) <= MAX_TIME_DIFF_MS

    fun same(a: SimilarImages.Signature, b: SimilarImages.Signature): Boolean = SimilarImages.same(a, b, MAX_HASH_DISTANCE, MAX_BLOCK_DIFF)
}
