package com.dosyam.app.ui.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NameProblemTest {
    @get:org.junit.Rule val turkish = com.dosyam.app.TurkishStrings()

    private val none: (String) -> Boolean = { false }

    @Test fun empty() = assertEquals("Ad boş olamaz", nameProblem("  ", none))
    @Test fun slash() = assertEquals("Ad '/' içeremez", nameProblem("a/b", none))
    @Test fun reserved() = assertEquals("Bu ad kullanılamaz", nameProblem("..", none))
    @Test fun tooLong() = assertEquals("Ad çok uzun", nameProblem("ş".repeat(200), none))
    @Test fun taken() = assertEquals("Bu adda bir öğe zaten var", nameProblem("a.txt") { it == "a.txt" })
    @Test fun ok() = assertNull(nameProblem("Ödev.docx", none))
    @Test fun trimsBeforeChecking() = assertEquals("Bu adda bir öğe zaten var", nameProblem(" a.txt ") { it == "a.txt" })
}
