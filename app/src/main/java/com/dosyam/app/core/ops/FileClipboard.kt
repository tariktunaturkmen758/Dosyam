package com.dosyam.app.core.ops

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

data class ClipContent(val files: List<File>, val isCut: Boolean)

/** Kopyala/kes ile seçilen dosyalar; ekranlar arasında gezinirken korunur. */
class FileClipboard {
    private val _content = MutableStateFlow<ClipContent?>(null)
    val content: StateFlow<ClipContent?> = _content.asStateFlow()

    fun set(files: List<File>, isCut: Boolean) {
        _content.value = ClipContent(files, isCut)
    }

    fun clear() {
        _content.value = null
    }
}
