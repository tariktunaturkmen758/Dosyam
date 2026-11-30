package com.dosyam.app.core.util

import com.dosyam.app.core.model.FileItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SortingTest {
    @get:org.junit.Rule val turkish = com.dosyam.app.TurkishStrings() // Türkçe alfabe (ç, ı) sırası

    private fun f(name: String, size: Long = 0, date: Long = 0) = FileItem(File("/x/$name"), name, false, size, date)
    private fun d(name: String, date: Long = 0) = FileItem(File("/x/$name"), name, true, 0, date)

    @Test fun numbersCompareNumerically() = assertTrue(naturalCompare("bölüm2", "bölüm10") < 0)
    @Test fun leadingZerosIgnoredForOrder() = assertTrue(naturalCompare("a007", "a8") < 0)
    @Test fun turkishAlphabetC() = assertTrue(naturalCompare("çay", "dosya") < 0 && naturalCompare("cam", "çay") < 0)
    @Test fun turkishAlphabetDotlessI() = assertTrue(naturalCompare("ılık", "iğne") < 0)
    @Test fun caseInsensitive() = assertEquals(0, naturalCompare("Elma", "elma"))

    @Test fun foldersFirstThenName() {
        val r = listOf(f("b.txt"), d("z"), f("a.txt")).sortedFor(SortOrder())
        assertEquals(listOf("z", "a.txt", "b.txt"), r.map { it.name })
    }

    @Test fun sizeDescendingKeepsFoldersFirst() {
        val r = listOf(f("k", 1), d("z"), f("b", 100)).sortedFor(SortOrder(SortField.SIZE, ascending = false))
        assertEquals(listOf("z", "b", "k"), r.map { it.name })
    }

    @Test fun dateAscending() {
        val r = listOf(f("yeni", date = 20), f("eski", date = 10)).sortedFor(SortOrder(SortField.DATE))
        assertEquals(listOf("eski", "yeni"), r.map { it.name })
    }

    @Test fun typeThenName() {
        val r = listOf(f("b.txt"), f("a.zip"), f("c.mp4"), f("a.txt")).sortedFor(SortOrder(SortField.TYPE))
        assertEquals(listOf("c.mp4", "a.txt", "b.txt", "a.zip"), r.map { it.name })
    }
}
