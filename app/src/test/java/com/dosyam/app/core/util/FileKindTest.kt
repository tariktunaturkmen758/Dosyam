package com.dosyam.app.core.util

import com.dosyam.app.core.model.FileKind
import com.dosyam.app.core.model.fileKindOf
import org.junit.Assert.assertEquals
import org.junit.Test

class FileKindTest {
    private fun k(n: String) = fileKindOf(n, false)
    @Test fun video() { assertEquals(FileKind.VIDEO, k("a.MP4")); assertEquals(FileKind.VIDEO, k("a.mkv")) }
    @Test fun image() { listOf("a.jpg", "a.heic", "a.webp").forEach { assertEquals(FileKind.IMAGE, k(it)) } }
    @Test fun audio() { listOf("a.mp3", "a.m4a", "a.flac", "a.opus").forEach { assertEquals(FileKind.AUDIO, k(it)) } }
    @Test fun pdf() = assertEquals(FileKind.PDF, k("a.pdf"))
    @Test fun documents() { listOf("a.docx", "a.xls", "a.pptx", "a.txt", "a.csv").forEach { assertEquals(FileKind.DOCUMENT, k(it)) } }
    @Test fun archives() { listOf("a.zip", "a.rar", "a.7z").forEach { assertEquals(FileKind.ARCHIVE, k(it)) } }
    @Test fun apk() = assertEquals(FileKind.APK, k("a.apk"))
    @Test fun noExtension() = assertEquals(FileKind.OTHER, k("a"))
    @Test fun folder() = assertEquals(FileKind.FOLDER, fileKindOf("x.mp4", true))
}
