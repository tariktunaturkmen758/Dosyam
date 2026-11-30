package com.dosyam.app.ui.trash

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import com.dosyam.app.core.i18n.plural
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dosyam.app.AppContainer
import com.dosyam.app.core.ops.FileOp
import com.dosyam.app.core.ops.TrashEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val DAY = 24L * 60 * 60 * 1000
private const val KEEP_DAYS = 30

/** "3 gün önce silindi, 27 gün sonra kalıcı olarak silinecek". */
fun trashAgeText(deletedAt: Long, now: Long): String {
    val days = ((now - deletedAt) / DAY).toInt()
    val left = KEEP_DAYS - days
    val ago = if (days == 0) str(R.string.trash_deleted_today) else plural(R.plurals.trash_deleted_days_ago, days, days)
    val until = if (left > 0) plural(R.plurals.trash_purge_in_days, left, left) else str(R.string.trash_purge_soon)
    return str(R.string.op_with_errors, ago, until)
}

data class TrashUiState(val entries: List<TrashEntry> = emptyList(), val selection: Set<TrashEntry> = emptySet(), val loading: Boolean = true)

class TrashViewModel(private val c: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(TrashUiState())
    val state: StateFlow<TrashUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch { c.queue.lastChange.collect { reload() } }
    }

    fun reload() {
        viewModelScope.launch {
            val entries = withContext(Dispatchers.IO) { c.trash.list(c.volumeRoots()) }
            _state.value = TrashUiState(entries, _state.value.selection.filter { it in entries }.toSet(), loading = false)
        }
    }

    fun toggle(e: TrashEntry) {
        val sel = _state.value.selection
        _state.value = _state.value.copy(selection = if (e in sel) sel - e else sel + e)
    }

    fun clearSelection() {
        _state.value = _state.value.copy(selection = emptySet())
    }

    fun restoreSelected() = enqueue(FileOp.Restore(_state.value.selection.toList()))
    fun deleteSelected() = enqueue(FileOp.PurgeTrash(_state.value.selection.toList()))
    fun emptyTrash() = enqueue(FileOp.PurgeTrash(_state.value.entries))

    private fun enqueue(op: FileOp) {
        c.queue.enqueue(op)
        clearSelection()
    }
}
