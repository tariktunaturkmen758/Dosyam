package com.dosyam.app.ui.image

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IndexAfterDeleteTest {
    @Test fun middle_staysOnSameIndex_whichIsTheNextImage() = assertEquals(1, indexAfterDelete(index = 1, sizeBefore = 3))
    @Test fun last_goesToPrevious() = assertEquals(1, indexAfterDelete(index = 2, sizeBefore = 3))
    @Test fun first() = assertEquals(0, indexAfterDelete(index = 0, sizeBefore = 3))
    @Test fun onlyImage_closesViewer() = assertNull(indexAfterDelete(index = 0, sizeBefore = 1))
}
