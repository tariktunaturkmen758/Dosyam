package com.dosyam.app.core.open

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import java.io.File

/** file:// doğrudan; content:// ise MediaStore'dan DATA sütunuyla dosya yolu bulunmaya çalışılır. Bulunamazsa null. */
fun resolveFile(context: Context, uri: Uri): File? {
    if (uri.scheme == "file") return uri.path?.let(::File)?.takeIf { it.canRead() }
    return runCatching {
        context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0)?.let(::File)?.takeIf { it.canRead() } else null
        }
    }.getOrNull()
}
