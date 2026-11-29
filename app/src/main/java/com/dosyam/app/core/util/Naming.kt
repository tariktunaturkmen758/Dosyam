package com.dosyam.app.core.util

/** Çakışmayan ad üretir: "ad (1).uzantı". Klasörlerde ve "." ile başlayan adlarda uzantı ayrılmaz. */
fun uniqueName(desired: String, isDirectory: Boolean, exists: (String) -> Boolean): String {
    if (!exists(desired)) return desired
    val dot = if (isDirectory) -1 else desired.lastIndexOf('.')
    val (base, ext) = if (dot > 0) desired.substring(0, dot) to desired.substring(dot) else desired to ""
    var n = 1
    while (true) {
        val candidate = "$base ($n)$ext"
        if (!exists(candidate)) return candidate
        n++
    }
}

enum class NameError { EMPTY, INVALID_CHAR, RESERVED, TOO_LONG }

fun validateName(name: String): NameError? = when {
    name.isBlank() -> NameError.EMPTY
    name.contains('/') || name.contains('\u0000') -> NameError.INVALID_CHAR
    name == "." || name == ".." -> NameError.RESERVED
    name.toByteArray(Charsets.UTF_8).size > 255 -> NameError.TOO_LONG
    else -> null
}
