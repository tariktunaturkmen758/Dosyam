package com.dosyam.app.ui.vault

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import com.dosyam.app.core.i18n.plural
import android.graphics.BitmapFactory
import android.os.Environment
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dosyam.app.AppContainer
import com.dosyam.app.core.ops.FileOp
import com.dosyam.app.core.vault.VaultItem
import com.dosyam.app.core.vault.VaultKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class VaultPhase { SETUP, LOCKED, OPEN }

data class VaultUiState(
    val phase: VaultPhase = VaultPhase.LOCKED,
    val items: List<VaultItem> = emptyList(),
    val selection: Set<String> = emptySet(),
    /** PIN türetme/şifre çözme sürüyor. */
    val busy: Boolean = false,
    val error: String? = null,
    val biometricAvailable: Boolean = false,
    val biometricEnabled: Boolean = false,
)

const val MIN_PIN = 4

/** PIN kurallarına uymuyorsa Türkçe hata, uyuyorsa null. */
fun pinProblem(pin: String, repeat: String): String? = when {
    pin.length < MIN_PIN -> str(R.string.pin_too_short, MIN_PIN)
    pin != repeat -> str(R.string.pin_mismatch)
    else -> null
}

class VaultViewModel(private val c: AppContainer) : ViewModel() {
    private val session = c.vault
    private val _state = MutableStateFlow(VaultUiState())
    val state: StateFlow<VaultUiState> = _state.asStateFlow()
    private val thumbs = HashMap<String, ImageBitmap?>()

    init {
        viewModelScope.launch {
            combine(session.key, c.queue.lastChange) { k, _ -> k }.collect { key -> refresh(key) }
        }
    }

    private suspend fun refresh(key: VaultKey?) {
        val setUp = withContext(Dispatchers.IO) { session.vault.isSetUp() }
        val items = if (key != null) withContext(Dispatchers.IO) { session.vault.list(key) } else emptyList()
        _state.update { s ->
            s.copy(
                phase = when {
                    !setUp -> VaultPhase.SETUP
                    key == null -> VaultPhase.LOCKED
                    else -> VaultPhase.OPEN
                },
                items = items,
                selection = s.selection.filter { id -> items.any { it.id == id } }.toSet(),
                biometricAvailable = session.biometric.isAvailable(),
                biometricEnabled = session.biometric.isEnabled(),
            )
        }
    }

    private fun work(block: suspend () -> String?) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            val error = block()
            _state.update { it.copy(busy = false, error = error) }
        }
    }

    fun setUp(pin: String, repeat: String) = work {
        pinProblem(pin, repeat) ?: run {
            val key = withContext(Dispatchers.IO) { session.vault.setUp(pin) }
            session.opened(key)
            null
        }
    }

    fun unlock(pin: String) = work {
        val key = withContext(Dispatchers.IO) { session.vault.unlock(pin) }
        if (key == null) str(R.string.pin_wrong) else { session.opened(key); null }
    }

    fun unlockWithBiometric() {
        session.biometric.unlock(
            onKey = { key ->
                viewModelScope.launch {
                    val ok = withContext(Dispatchers.IO) { session.vault.accepts(key) }
                    if (ok) session.opened(key)
                    else {
                        session.biometric.disable()
                        _state.update { it.copy(error = str(R.string.bio_wrong_vault), biometricEnabled = false) }
                    }
                }
            },
            onFail = { msg -> if (msg != null) _state.update { it.copy(error = msg) } },
        )
    }

    fun toggleBiometric() {
        val key = session.key.value ?: return
        if (session.biometric.isEnabled()) {
            session.biometric.disable()
            _state.update { it.copy(biometricEnabled = false) }
        } else {
            session.biometric.enable(key) { msg -> _state.update { it.copy(error = msg, biometricEnabled = session.biometric.isEnabled()) } }
        }
    }

    /** Hata mesajı ya da null (başarılı). */
    fun changePin(pin: String, repeat: String, onDone: (String?) -> Unit) {
        val key = session.key.value ?: return
        pinProblem(pin, repeat)?.let { return onDone(it) }
        viewModelScope.launch {
            val r = runCatching { withContext(Dispatchers.IO) { session.vault.changePin(key, pin) } }
            onDone(r.exceptionOrNull()?.let { str(R.string.pin_change_failed, it.message) })
        }
    }

    fun lock() = session.lock()

    fun clearError() = _state.update { it.copy(error = null) }

    fun toggle(item: VaultItem) = _state.update { s ->
        s.copy(selection = if (item.id in s.selection) s.selection - item.id else s.selection + item.id)
    }

    fun selectAll() = _state.update { s -> s.copy(selection = s.items.map { it.id }.toSet()) }

    fun clearSelection() = _state.update { it.copy(selection = emptySet()) }

    private fun selectedItems() = _state.value.items.filter { it.id in _state.value.selection }

    /** Seçilenleri eski yerlerine çıkarır (işlem kartında ilerler). */
    fun restoreSelected() {
        val key = session.key.value ?: return
        val fallback = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "Dosyam")
        c.queue.enqueue(FileOp.RestoreFromVault(selectedItems(), key, fallback))
        clearSelection()
    }

    fun deleteSelected() {
        val items = selectedItems()
        clearSelection()
        work {
            val failed = withContext(Dispatchers.IO) { items.count { runCatching { session.vault.delete(it) }.isFailure } }
            refresh(session.key.value)
            if (failed > 0) plural(R.plurals.items_not_deleted, failed, failed) else null
        }
    }

    suspend fun thumbnail(item: VaultItem): ImageBitmap? {
        if (!item.hasThumbnail) return null
        thumbs[item.id]?.let { return it }
        val key = session.key.value ?: return null
        val bmp = withContext(Dispatchers.IO) {
            session.vault.thumbnail(key, item)?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
        }
        thumbs[item.id] = bmp
        return bmp
    }

    /** Öğeyi geçici klasöre çözüp [onReady]'e verir; kilitlenince silinir. */
    fun open(item: VaultItem, onReady: (File) -> Unit) {
        val key = session.key.value ?: return
        work {
            val target = File(File(session.openDir, item.id), item.name)
            val r = runCatching {
                withContext(Dispatchers.IO) {
                    if (!target.isFile || target.length() != item.size) {
                        target.parentFile!!.mkdirs()
                        session.vault.decryptTo(key, item, target)
                    }
                }
            }
            if (r.isSuccess) { onReady(target); null } else r.exceptionOrNull()?.message ?: str(R.string.open_failed)
        }
    }
}
