package com.dosyam.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dosyam.app.AppContainer
import com.dosyam.app.core.model.Category
import com.dosyam.app.core.model.FileItem
import com.dosyam.app.core.storage.VolumeInfo
import com.dosyam.app.core.storage.storageVolumes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class HomeUiState(
    val volumes: List<VolumeInfo> = emptyList(),
    val counts: Map<Category, Int> = emptyMap(),
    val bytes: Map<Category, Long> = emptyMap(),
    val recent: List<FileItem> = emptyList(),
    val favorites: List<File> = emptyList(),
)

class HomeViewModel(private val c: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(HomeUiState())
    val state: StateFlow<HomeUiState> = _state.asStateFlow()
    private var job: Job? = null

    init {
        viewModelScope.launch {
            combine(c.queue.lastChange, c.settings.settings.map { it.favorites }.distinctUntilChanged()) { _, fav -> fav }
                .collect { refresh() }
        }
    }

    /** Ekrana dönüldüğünde ve her işlemden sonra çağrılır. */
    fun refresh() {
        job?.cancel()
        job = viewModelScope.launch {
            val volumes = withContext(Dispatchers.IO) { storageVolumes(c.app) }
            _state.value = _state.value.copy(volumes = volumes)
            val counts = c.mediaIndex.counts()
            val bytes = c.mediaIndex.sizes()
            val recent = c.mediaIndex.recent(limit = 15)
            val favorites = c.settings.settings.first().favorites.map(::File)
            _state.value = HomeUiState(volumes, counts, bytes, recent, favorites)
        }
    }
}
