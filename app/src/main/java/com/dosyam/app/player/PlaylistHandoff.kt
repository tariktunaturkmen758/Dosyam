package com.dosyam.app.player

import java.io.File

/**
 * Uygulama içinden açılan videonun, ekranda görülen sıradaki listesi (boyut sıralaması, kategori vb.).
 * Binlerce yol intent sınırını aşabileceği için bellekte aktarılır; süreç yeniden başlarsa boştur
 * ve oynatıcı klasör listesine döner.
 */
object PlaylistHandoff {
    @Volatile private var list: List<File>? = null

    fun put(files: List<File>) {
        list = files
    }

    /** Tıklanan dosya listedeyse listeyi verir ve temizler. */
    fun take(clicked: File): List<File>? {
        val l = list ?: return null
        list = null
        return l.takeIf { clicked in it }
    }
}
