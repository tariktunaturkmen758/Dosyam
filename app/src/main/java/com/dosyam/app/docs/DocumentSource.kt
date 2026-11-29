package com.dosyam.app.docs

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.InputStream

/**
 * Açılan belge: dosya yolu (uygulama içinden) ya da yolu çözülemeyen content:// adresi (dış uygulamadan).
 * [mime] ve [size] içerik sağlayıcının bildirdiği bilgiler (bilinmiyorsa null).
 */
data class DocumentSource(val name: String, val file: File?, val uri: Uri?, val mime: String? = null, val size: Long? = null) {
    fun open(context: Context): InputStream = file?.inputStream()
        ?: context.contentResolver.openInputStream(uri!!) ?: error("Belge açılamadı")

    fun openFd(context: Context): ParcelFileDescriptor = file?.let { ParcelFileDescriptor.open(it, ParcelFileDescriptor.MODE_READ_ONLY) }
        ?: context.contentResolver.openFileDescriptor(uri!!, "r") ?: error("Belge açılamadı")
}
