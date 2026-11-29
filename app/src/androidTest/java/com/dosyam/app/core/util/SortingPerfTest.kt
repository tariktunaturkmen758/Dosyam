package com.dosyam.app.core.util

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.dosyam.app.core.model.FileItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Android'in Collator'ı karşılaştırma başına pahalı: doğal sıralama düz ad sıralamasından ~29 kat yavaştı
 * (5.000 dosya: 1,9 sn'ye karşı 67 ms). Karşılaştırma başına Collator işi yapılmamalı.
 */
@RunWith(AndroidJUnit4::class)
class SortingPerfTest {
    private fun check(names: List<String>, expectedFirst: String) {
        val items = names.map { FileItem(File("/x/$it"), it, false, 0, 0) }
        fun time(block: () -> Unit): Long { val t = System.nanoTime(); block(); return System.nanoTime() - t }
        repeat(2) { items.sortedFor(SortOrder()); items.sortedBy { it.name.lowercase() } } // ısınma
        // Gürültüyü azaltmak için üç ölçümün en iyisi.
        val natural = (1..3).minOf { time { items.sortedFor(SortOrder()) } }
        val plain = (1..3).minOf { time { items.sortedBy { it.name.lowercase() } } }
        Log.i("Dosyam", "sıralama ${names[0]}…: doğal ${natural / 1_000_000} ms, düz ${plain / 1_000_000} ms")
        assertEquals(expectedFirst, items.sortedFor(SortOrder()).first().name)
        assertTrue("doğal sıralama düz sıralamanın ${natural / plain} katı", natural < plain * 8)
    }

    @Test fun photoNames() = check((1..5_000).map { "Fotoğraf_IMG_${(it * 7919) % 5_000}_çekim.jpg" }, "Fotoğraf_IMG_0_çekim.jpg")

    @Test fun numberedNames() = check((1..5_000).map { "dosya_${(it * 7919) % 5_000 + 1}.txt" }, "dosya_1.txt")
}
