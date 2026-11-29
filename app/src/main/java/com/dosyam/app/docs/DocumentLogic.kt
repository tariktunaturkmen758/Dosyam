package com.dosyam.app.docs

import com.dosyam.app.core.model.extensionOf
import com.dosyam.app.player.decodeSubtitleText
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

enum class DocType { PDF, WORD, EXCEL, POWERPOINT, TEXT, HTML }

/** Uygulama içinde açılabilen belge türü; eski ikili Office (.doc/.ppt) ve diğerleri için null. */
fun docTypeOf(name: String): DocType? = when (extensionOf(name)) {
    "pdf" -> DocType.PDF
    "docx" -> DocType.WORD
    "xlsx", "xls", "csv" -> DocType.EXCEL
    "pptx" -> DocType.POWERPOINT
    "html", "htm" -> DocType.HTML
    "txt", "log", "json", "xml", "md", "ini", "cfg", "yml", "yaml", "conf", "properties", "srt", "vtt",
    "kt", "kts", "java", "py", "js", "ts", "c", "h", "cpp", "cs", "sh", "bat", "ps1", "css", "sql", "gradle",
    -> DocType.TEXT
    else -> null
}

/** Önce dosya adı; ad uzantısız ya da tanınmıyorsa içerik sağlayıcının bildirdiği MIME türü. */
fun docTypeFor(name: String, mime: String?): DocType? = docTypeOf(name) ?: when (mime?.lowercase()) {
    null -> null
    "application/pdf" -> DocType.PDF
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> DocType.WORD
    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "application/vnd.ms-excel",
    "text/csv", "text/comma-separated-values" -> DocType.EXCEL
    "application/vnd.openxmlformats-officedocument.presentationml.presentation" -> DocType.POWERPOINT
    "text/html" -> DocType.HTML
    else -> if (mime.startsWith("text/")) DocType.TEXT else null
}

/** Dışarıdan verilen yol yalnız paylaşılan depolama köklerinden birinin altındaysa (uygulamanın özel verisi değil). */
fun isUnderRoots(path: String, roots: List<String>): Boolean = roots.any { root -> path.startsWith(root.trimEnd('/') + "/") }

/** Metni tembel listede göstermek için satırlara, çok uzun satırları [maxChars] karakterlik parçalara böler. */
fun splitForDisplay(text: String, maxChars: Int = 2000): List<String> =
    text.split("\r\n", "\n").flatMap { line -> if (line.length <= maxChars) listOf(line) else line.chunked(maxChars) }

/** PDF sayfasının çizileceği bitmap boyutu: genişlik [widthPx]; yükseklik [maxHeight]'ı aşarsa oran korunarak küçültülür. */
fun pageBitmapSize(widthPx: Int, pageW: Int, pageH: Int, maxHeight: Int = 8000): Pair<Int, Int> {
    val height = (widthPx.toLong() * pageH / pageW).toInt().coerceAtLeast(1)
    if (height <= maxHeight) return widthPx to height
    return (pageW.toLong() * maxHeight / pageH).toInt().coerceAtLeast(1) to maxHeight
}

/** Bundan büyük Word/Excel/PowerPoint dosyaları WebView'i çökertebilir; başka uygulama önerilir. */
const val OFFICE_SIZE_LIMIT = 50L * 1024 * 1024

const val TEXT_PREVIEW_LIMIT = 5 * 1024 * 1024

/** En çok [max] bayt okur (InputStream.readNBytes Android 13'ten önce yok). */
fun readUpTo(input: java.io.InputStream, max: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buf = ByteArray(64 * 1024)
    while (out.size() < max) {
        val n = input.read(buf, 0, minOf(buf.size, max - out.size()))
        if (n < 0) break
        out.write(buf, 0, n)
    }
    return out.toByteArray()
}

/**
 * Metnin ilk [limit] baytı (metin, kırpıldı mı). UTF-8 değilse Windows-1254. Kesim çok baytlı bir
 * karakterin ortasına denk gelirse yarım karakter atılır (yanlışlıkla 1254'e düşülmesin).
 */
fun decodeTextPreview(bytes: ByteArray, limit: Int = TEXT_PREVIEW_LIMIT): Pair<String, Boolean> {
    if (bytes.size >= 2 && ((bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) || (bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()))) {
        // BOM'lu UTF-16 (Not Defteri "Unicode"); kesim çift bayta denk gelsin.
        val truncated = bytes.size > limit
        val n = (if (truncated) limit else bytes.size) and 1.inv()
        return String(bytes, 0, n, Charsets.UTF_16).removePrefix("\uFEFF") to truncated
    }
    if (bytes.size <= limit) return decodeSubtitleText(bytes) to false
    val slice = bytes.copyOf(limit)
    for (drop in 0..3) {
        val candidate = slice.copyOf(slice.size - drop)
        if (isValidUtf8(candidate)) return decodeSubtitleText(candidate) to true
    }
    return decodeSubtitleText(slice) to true
}

private fun isValidUtf8(bytes: ByteArray): Boolean = try {
    Charsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
        .decode(ByteBuffer.wrap(bytes))
    true
} catch (e: CharacterCodingException) {
    false
}
