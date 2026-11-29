package com.dosyam.app.ui.nav

import com.dosyam.app.core.model.Category
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

sealed interface Screen {
    data object Home : Screen
    data class Browse(val dir: File? = null) : Screen
    data object Search : Screen
    data class CategoryList(val category: Category) : Screen
    data object Recent : Screen
    data object TrashBin : Screen
    data object Settings : Screen
    data object StorageAnalysis : Screen
    data object Vault : Screen
    data object PdfTools : Screen
    /** [readOnly]: kasadan açılan geçici kopyalar; silme/düzenleme gösterilmez. */
    data class ImageViewer(val images: List<File>, val startIndex: Int, val readOnly: Boolean = false) : Screen
    data class PhotoEditor(val file: File) : Screen
    /** [uris] boşsa çalmakta olana bağlanır. */
    data class MusicPlayer(
        val uris: List<String> = emptyList(),
        val titles: List<String> = emptyList(),
        val index: Int = 0,
        /** Her açılış isteğine özgü; ekran yeniden oluşunca liste baştan başlatılmasın diye. */
        val requestId: Long = System.nanoTime(),
    ) : Screen
}

/** Basit geri yığını. Alt gezinme sekmeleri: Ana sayfa, Gözat, Ara. */
class AppNavigator {
    private val _stack = MutableStateFlow<List<Screen>>(listOf(Screen.Home))
    val stack: StateFlow<List<Screen>> = _stack.asStateFlow()

    val current: Screen get() = _stack.value.last()

    /** Yığının kökü bir sekmeyse o sekme; değilse Ana sayfa. Gözat her zaman `Browse()` olarak döner. */
    val currentTab: Screen
        get() = when (val root = _stack.value.first()) {
            is Screen.Browse -> Screen.Browse()
            Screen.Search -> Screen.Search
            else -> Screen.Home
        }

    fun navigate(screen: Screen) {
        _stack.value = _stack.value + screen
    }

    /** Bir adım geri; sekmenin ilk sayfasındaysa (Gözat/Ara) ana sayfaya döner. Ana sayfadaysa false. */
    fun back(): Boolean {
        if (_stack.value.size > 1) {
            _stack.value = _stack.value.dropLast(1)
            return true
        }
        if (_stack.value.first() == Screen.Home) return false
        _stack.value = listOf(Screen.Home)
        return true
    }

    fun selectTab(tab: Screen) {
        _stack.value = listOf(tab)
    }
}
