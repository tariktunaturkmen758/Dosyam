package com.dosyam.app.core.model

import java.io.File

enum class FileKind { FOLDER, IMAGE, VIDEO, AUDIO, PDF, DOCUMENT, ARCHIVE, APK, OTHER }

enum class Category(val label: String, val kind: FileKind) {
    IMAGES("Görseller", FileKind.IMAGE),
    VIDEOS("Videolar", FileKind.VIDEO),
    AUDIO("Sesler", FileKind.AUDIO),
    DOCUMENTS("Belgeler", FileKind.DOCUMENT),
    PDF("PDF'ler", FileKind.PDF),
    APK("APK'lar", FileKind.APK),
    ARCHIVES("Arşivler", FileKind.ARCHIVE),
}

data class FileItem(
    val file: File,
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val lastModified: Long,
    val childCount: Int? = null,
) {
    val extension: String get() = extensionOf(name)
    val kind: FileKind get() = fileKindOf(name, isDirectory)
    val isHidden: Boolean get() = name.startsWith(".")
}

/** Küçük harfli, noktasız uzantı; yoksa boş. Nokta ile başlayan adların (".bashrc") uzantısı yoktur. */
fun extensionOf(name: String): String {
    val i = name.lastIndexOf('.')
    return if (i <= 0 || i == name.length - 1) "" else name.substring(i + 1).lowercase()
}

private val IMAGE = setOf("jpg", "jpeg", "png", "gif", "webp", "heic", "heif", "bmp", "avif", "dng", "svg")
private val VIDEO = setOf("mp4", "mkv", "webm", "avi", "mov", "m4v", "3gp", "ts", "flv", "wmv", "mpg", "mpeg")
private val AUDIO = setOf("mp3", "m4a", "aac", "flac", "wav", "ogg", "opus", "amr", "wma", "mid", "midi")
private val DOCUMENT = setOf(
    "doc", "docx", "xls", "xlsx", "ppt", "pptx", "odt", "ods", "odp", "rtf",
    "txt", "csv", "md", "log", "json", "xml", "html", "htm", "epub",
)
private val ARCHIVE = setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz")

fun fileKindOf(name: String, isDirectory: Boolean): FileKind {
    if (isDirectory) return FileKind.FOLDER
    return when (val ext = extensionOf(name)) {
        in IMAGE -> FileKind.IMAGE
        in VIDEO -> FileKind.VIDEO
        in AUDIO -> FileKind.AUDIO
        "pdf" -> FileKind.PDF
        in DOCUMENT -> FileKind.DOCUMENT
        in ARCHIVE -> FileKind.ARCHIVE
        "apk" -> FileKind.APK
        else -> FileKind.OTHER
    }
}
