package com.dosyam.app.core.util

import com.dosyam.app.core.model.FileItem
import java.text.CollationKey
import java.text.Collator
import java.util.Locale

enum class SortField { NAME, DATE, SIZE, TYPE }

data class SortOrder(val field: SortField = SortField.NAME, val ascending: Boolean = true)

/** Uygulama dilinin alfabesi (tr: c < ç, ı < i). Dil değişebilir: iş parçacığı başına, dile göre önbellek. */
private val collator = object {
    private val cache = ThreadLocal<Pair<Locale, Collator>>()
    fun get(): Collator {
        val locale = Locale.getDefault()
        cache.get()?.let { (l, c) -> if (l == locale) return c }
        return Collator.getInstance(locale).apply { strength = Collator.SECONDARY }.also { cache.set(locale to it) }
    }
}

/**
 * Bir adın önceden hesaplanmış doğal sıralama anahtarı. Android'in Collator'ı karşılaştırma başına pahalı olduğu
 * için her parçanın CollationKey'i bir kez üretilir; karşılaştırma yalnızca bayt karşılaştırmasıdır.
 */
class NaturalKey internal constructor(private val parts: List<Part>) : Comparable<NaturalKey> {
    internal class Part(val digits: String?, val key: CollationKey)

    override fun compareTo(other: NaturalKey): Int {
        for (i in 0 until minOf(parts.size, other.parts.size)) {
            val x = parts[i]
            val y = other.parts[i]
            val r = if (x.digits != null && y.digits != null) compareNumeric(x.digits, y.digits) else x.key.compareTo(y.key)
            if (r != 0) return r
        }
        return parts.size.compareTo(other.parts.size)
    }
}

fun naturalKey(s: String): NaturalKey {
    val c = collator.get()
    return NaturalKey(chunks(s).map { NaturalKey.Part(if (it[0].isDigit()) it else null, c.getCollationKey(it)) })
}

/** Doğal sıralama: rakam dizileri sayı olarak, diğer parçalar Türkçe alfabeye göre (büyük/küçük harf duyarsız). */
fun naturalCompare(a: String, b: String): Int = naturalKey(a).compareTo(naturalKey(b))

private fun chunks(s: String): List<String> {
    if (s.isEmpty()) return emptyList()
    val out = ArrayList<String>()
    var start = 0
    for (i in 1..s.length) {
        if (i == s.length || s[i].isDigit() != s[i - 1].isDigit()) {
            out.add(s.substring(start, i))
            start = i
        }
    }
    return out
}

private fun compareNumeric(x: String, y: String): Int {
    val a = x.trimStart('0')
    val b = y.trimStart('0')
    return if (a.length != b.length) a.length.compareTo(b.length) else a.compareTo(b)
}

fun List<FileItem>.sortedFor(order: SortOrder): List<FileItem> {
    // Anahtarlar öğe başına bir kez hesaplanır (bkz. NaturalKey).
    val keyed = map { it to naturalKey(it.name) }
    val byName = Comparator<Pair<FileItem, NaturalKey>> { a, b -> a.second.compareTo(b.second) }
    val field: Comparator<Pair<FileItem, NaturalKey>> = when (order.field) {
        SortField.NAME -> byName
        SortField.DATE -> compareBy<Pair<FileItem, NaturalKey>> { it.first.lastModified }.then(byName)
        SortField.SIZE -> compareBy<Pair<FileItem, NaturalKey>> { it.first.size }.then(byName)
        SortField.TYPE -> compareBy<Pair<FileItem, NaturalKey>> { it.first.extension }.then(byName)
    }
    val directed = if (order.ascending) field else field.reversed()
    return keyed.sortedWith(compareBy<Pair<FileItem, NaturalKey>> { !it.first.isDirectory }.then(directed)).map { it.first }
}
