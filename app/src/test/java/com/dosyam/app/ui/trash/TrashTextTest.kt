package com.dosyam.app.ui.trash

import org.junit.Assert.assertEquals
import org.junit.Test

class TrashTextTest {
    @get:org.junit.Rule val turkish = com.dosyam.app.TurkishStrings()

    private val day = 24L * 60 * 60 * 1000

    @Test fun today() = assertEquals("Bugün silindi, 30 gün sonra kalıcı olarak silinecek", trashAgeText(0, 2 * 60 * 60 * 1000))
    @Test fun threeDays() = assertEquals("3 gün önce silindi, 27 gün sonra kalıcı olarak silinecek", trashAgeText(0, 3 * day + 5))
    @Test fun lastDay() = assertEquals("29 gün önce silindi, 1 gün sonra kalıcı olarak silinecek", trashAgeText(0, 29 * day))
    @Test fun overdue() = assertEquals("31 gün önce silindi, yakında kalıcı olarak silinecek", trashAgeText(0, 31 * day))
}
