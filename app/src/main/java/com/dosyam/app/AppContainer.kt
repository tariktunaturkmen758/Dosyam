package com.dosyam.app

import android.app.Application
import android.media.MediaScannerConnection
import com.dosyam.app.core.open.FileOpener
import com.dosyam.app.player.ResumeStore
import com.dosyam.app.core.ops.CopyEngine
import com.dosyam.app.core.ops.FileClipboard
import com.dosyam.app.core.ops.KernelCopier
import com.dosyam.app.core.ops.OperationQueue
import com.dosyam.app.core.ops.Trash
import com.dosyam.app.core.settings.SettingsRepository
import com.dosyam.app.core.storage.MediaIndex
import com.dosyam.app.core.storage.storageVolumes
import com.dosyam.app.core.storage.volumeRootOf
import com.dosyam.app.core.vault.VaultSession
import android.os.Environment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File

/** Uygulama boyunca tek olan bağımlılıklar. */
class AppContainer(val app: Application) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val settings = SettingsRepository(app)
    val mediaIndex = MediaIndex(app)
    val trash = Trash { volumeRootOf(app, it) }
    val clipboard = FileClipboard()
    /** Kasa dahili depolamanın kökünde: uygulama kaldırılsa da kalır. */
    val vault = VaultSession(app, Environment.getExternalStorageDirectory())
    val queue = OperationQueue(
        engine = CopyEngine(KernelCopier()),
        trash = trash,
        scope = appScope,
        onTouched = ::notifyChanged,
        vault = vault.vault,
    )
    val opener = FileOpener(app)
    val resume = ResumeStore(app)

    /** Müzik çalarda en son uygulanan açılış isteği (Screen.MusicPlayer.requestId). */
    var lastMusicRequest: Long = 0L

    /** Ekranda açık olan klasör: yapıştırma çubuğunun hedefi. Klasör ekranı yoksa null. */
    val currentFolder = MutableStateFlow<File?>(null)

    fun volumeRoots(): List<File> = storageVolumes(app).map { it.root }

    /** Dosyalar değişti (kuyruk ya da yeniden adlandırma): medya taraması + dizin tazeleme. */
    fun notifyChanged(files: List<File>) {
        mediaIndex.invalidate()
        if (files.isEmpty()) return
        MediaScannerConnection.scanFile(app, files.map { it.path }.toTypedArray(), null) { _, _ -> mediaIndex.invalidate() }
    }
}
