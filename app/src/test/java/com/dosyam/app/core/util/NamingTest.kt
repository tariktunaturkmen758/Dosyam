package com.dosyam.app.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NamingTest {
    @Test fun firstCopyGetsOne() = assertEquals("a (1).txt", uniqueName("a.txt", false) { it == "a.txt" })
    @Test fun skipsTakenNumbers() = assertEquals("a (2).txt", uniqueName("a.txt", false) { it in setOf("a.txt", "a (1).txt") })
    @Test fun folderHasNoExtension() = assertEquals("Klasör (1)", uniqueName("Klasör", true) { it == "Klasör" })
    @Test fun onlyLastDotIsExtension() = assertEquals("arsiv.tar (1).gz", uniqueName("arsiv.tar.gz", false) { it == "arsiv.tar.gz" })
    @Test fun dotFileHasNoExtension() = assertEquals(".bashrc (1)", uniqueName(".bashrc", false) { it == ".bashrc" })
    @Test fun folderWithDotKeepsWholeName() = assertEquals("v1.0 (1)", uniqueName("v1.0", true) { it == "v1.0" })
    @Test fun freeNameUnchanged() = assertEquals("şarkı 🎵.mp3", uniqueName("şarkı 🎵.mp3", false) { false })

    @Test fun blankIsEmpty() = assertEquals(NameError.EMPTY, validateName("  "))
    @Test fun slashIsInvalid() = assertEquals(NameError.INVALID_CHAR, validateName("a/b"))
    @Test fun nulIsInvalid() = assertEquals(NameError.INVALID_CHAR, validateName("a\u0000b"))
    @Test fun dotDotIsReserved() = assertEquals(NameError.RESERVED, validateName(".."))
    @Test fun dotIsReserved() = assertEquals(NameError.RESERVED, validateName("."))
    @Test fun over255BytesTooLong() = assertEquals(NameError.TOO_LONG, validateName("ş".repeat(128)))
    @Test fun turkishNameValid() = assertNull(validateName("Ödev ışık.docx"))
}
