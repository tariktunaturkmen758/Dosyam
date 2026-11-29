package com.dosyam.app.ui.files

import org.junit.Assert.assertEquals
import org.junit.Test

class DocBadgeTest {
    @Test fun officeFamiliesShareLetterAndColor() {
        assertEquals("W", docBadge("docx").first)
        assertEquals(docBadge("docx"), docBadge("doc"))
        assertEquals("X", docBadge("xlsx").first)
        assertEquals(docBadge("xlsx"), docBadge("csv"))
        assertEquals("P", docBadge("pptx").first)
        assertEquals("TXT", docBadge("txt").first)
        assertEquals("HTML", docBadge("html").first)
        assertEquals("EPUB", docBadge("epub").first)
    }

    @Test fun unknownExtensionShowsShortUppercase() {
        assertEquals("PROP", docBadge("properties").first)
        assertEquals("?", docBadge("").first)
    }
}
