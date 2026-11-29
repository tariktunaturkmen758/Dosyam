package com.dosyam.app.ui.nav

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class AppNavigatorTest {
    @Test fun startsAtHome() {
        val n = AppNavigator()
        assertEquals(Screen.Home, n.current)
        assertEquals(Screen.Home, n.currentTab)
    }

    @Test fun navigateThenBack() {
        val n = AppNavigator()
        n.navigate(Screen.TrashBin)
        assertEquals(Screen.TrashBin, n.current)
        assertTrue(n.back())
        assertEquals(Screen.Home, n.current)
    }

    @Test fun backAtRoot_returnsFalse() = assertFalse(AppNavigator().back())

    /** Kullanıcı bildirimi: Dahili depolamada geri, uygulamadan çıkmak yerine ana sayfaya dönmeli. */
    @Test fun backAtBrowseTabRoot_goesHome() {
        val n = AppNavigator()
        n.selectTab(Screen.Browse())
        assertTrue(n.back())
        assertEquals(Screen.Home, n.current)
        assertFalse(n.back())
    }

    @Test fun selectTab_resetsStack() {
        val n = AppNavigator()
        n.navigate(Screen.Recent)
        n.selectTab(Screen.Search)
        assertEquals(listOf<Screen>(Screen.Search), n.stack.value)
        assertEquals(Screen.Search, n.currentTab)
    }

    @Test fun browseWithFolder_countsAsBrowseTab() {
        val n = AppNavigator()
        n.selectTab(Screen.Browse(File("/x")))
        assertEquals(Screen.Browse(), n.currentTab)
    }

    @Test fun nonTabRoot_tabIsHome() {
        val n = AppNavigator()
        n.navigate(Screen.Settings)
        assertEquals(Screen.Home, n.currentTab)
    }
}
