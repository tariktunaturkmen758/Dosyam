package com.dosyam.app.core.util

import java.util.Locale

/** I/İ/ı farkını yok sayar (hepsi "i"), sonra küçük harfe çevirir. */
fun normalizeForSearch(s: String): String =
    s.replace('İ', 'i').replace('I', 'i').replace('ı', 'i').lowercase(Locale.ROOT)

fun matchesQuery(name: String, query: String): Boolean =
    normalizeForSearch(name).contains(normalizeForSearch(query.trim()))
