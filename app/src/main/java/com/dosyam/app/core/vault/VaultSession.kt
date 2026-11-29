package com.dosyam.app.core.vault

import android.content.Context
import android.graphics.Bitmap
import android.media.ThumbnailUtils
import android.os.SystemClock
import android.util.Size
import com.dosyam.app.core.model.FileKind
import com.dosyam.app.core.model.fileKindOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Uygulama boyunca tek kasa ve açık oturumu. Uygulama 1 dakikadan uzun arka planda kalınca kilitlenir;
 * kilitlenince açılan geçici kopyalar (cache/kasa) silinir.
 */
class VaultSession(private val context: Context, root: File) {
    val vault = Vault(File(root, Vault.DIR_NAME), thumbnailer = ::thumbnail)
    val biometric = BiometricVault(context)

    private val _key = MutableStateFlow<VaultKey?>(null)
    val key: StateFlow<VaultKey?> = _key.asStateFlow()

    /** Kasadan açılan dosyaların geçici çözülmüş kopyaları burada durur. */
    val openDir: File get() = File(context.cacheDir, "kasa")

    private var backgroundSince = 0L

    init {
        openDir.deleteRecursively()
    }

    fun opened(key: VaultKey) {
        _key.value = key
    }

    fun lock() {
        _key.value = null
        openDir.deleteRecursively()
    }

    fun onAppBackground() {
        backgroundSince = SystemClock.elapsedRealtime()
    }

    fun onAppForeground() {
        if (backgroundSince != 0L && SystemClock.elapsedRealtime() - backgroundSince > LOCK_AFTER_MS) lock()
        backgroundSince = 0L
    }

    private fun thumbnail(file: File): ByteArray? {
        val size = Size(320, 320)
        val bmp: Bitmap = when (fileKindOf(file.name, false)) {
            FileKind.IMAGE -> ThumbnailUtils.createImageThumbnail(file, size, null)
            FileKind.VIDEO -> ThumbnailUtils.createVideoThumbnail(file, size, null)
            else -> return null
        }
        return ByteArrayOutputStream().use { out ->
            bmp.compress(Bitmap.CompressFormat.JPEG, 80, out)
            bmp.recycle()
            out.toByteArray()
        }
    }

    companion object {
        const val LOCK_AFTER_MS = 60_000L
    }
}
