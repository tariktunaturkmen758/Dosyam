package com.dosyam.app

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import android.content.Intent
import com.dosyam.app.core.model.FileKind
import com.dosyam.app.launcher.Entry
import com.dosyam.app.core.open.resolveFile
import com.dosyam.app.player.buildPlaylist
import com.dosyam.app.ui.nav.Screen
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.graphics.Color
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import com.dosyam.app.core.settings.ThemeMode
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import com.dosyam.app.core.settings.AppSettings
import com.dosyam.app.ui.nav.AppShell
import com.dosyam.app.ui.permission.PermissionScreen
import com.dosyam.app.ui.theme.DosyamTheme

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.dosyam.app.core.i18n.AppLanguage.wrap(newBase))
    }

    companion object {
        const val EXTRA_OPEN_MUSIC = "open_music"
    }

    private val hasAccess = mutableStateOf(false)
    /** Dışarıdan istenen ekran ve isteğe özgü kimlik: aynı ekran ikinci kez istenince de açılsın. */
    private val external = mutableStateOf<Pair<Screen, Long>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as DosyamApp).container
        // Yeniden oluşturmada (döndürme, yüzen pencere) aynı intent tekrar işlenmez.
        if (savedInstanceState == null) external.value = screenFor(intent)?.let { it to System.nanoTime() }
        setContent {
            val settings by container.settings.settings.collectAsState(initial = AppSettings())
            val dark = when (settings.theme) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            // Durum çubuğu simgeleri temaya uysun (koyu temada açık renk simgeler).
            LaunchedEffect(dark) {
                val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT) else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            DosyamTheme(settings.theme, settings.accent) {
                if (hasAccess.value) AppShell(container, external.value) else PermissionScreen(onGrant = ::requestAllFilesAccess)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        external.value = screenFor(intent)?.let { it to System.nanoTime() }
    }

    /** Müzik bildirimi → çalar ekranı; "Birlikte aç" ile gelen ses dosyası → klasör listesiyle çalar. */
    private fun screenFor(intent: Intent): Screen? {
        if (intent.getBooleanExtra(EXTRA_OPEN_MUSIC, false)) return Screen.MusicPlayer()
        when (Entry.from(intent)) {
            Entry.STORAGE -> return Screen.StorageAnalysis
            Entry.SEARCH -> return Screen.Search
            Entry.TRASH -> return Screen.TrashBin
            Entry.VAULT -> return Screen.Vault
            null -> {}
        }
        val uri = intent.data?.takeIf { intent.action == Intent.ACTION_VIEW } ?: return null
        // Belge ve video girişlerindeki gibi: yalnız depolama birimlerindeki dosyalar (uygulamanın kendi özel
        // klasörü gösterilip listelenemesin). Dışarıdaki dosya yolu verilirse yalnız o URI çalınır.
        val roots = com.dosyam.app.core.storage.storageVolumes(this).map { it.root.path }
        val file = resolveFile(this, uri)?.canonicalFile?.takeIf { com.dosyam.app.docs.isUnderRoots(it.path, roots) }
        if (file == null && uri.scheme == "file") return null
        if (file != null) {
            val siblings = file.parentFile?.listFiles()?.sortedBy { it.name.lowercase() }.orEmpty()
            val p = buildPlaylist(file, siblings, FileKind.AUDIO)
            return Screen.MusicPlayer(p.items.map { Uri.fromFile(it).toString() }, p.items.map { it.nameWithoutExtension }, p.index)
        }
        return Screen.MusicPlayer(listOf(uri.toString()), listOf(uri.lastPathSegment ?: str(R.string.audio_fallback_title)), 0)
    }

    override fun onStart() {
        super.onStart()
        (application as DosyamApp).container.vault.onAppForeground()
    }

    override fun onStop() {
        super.onStop()
        (application as DosyamApp).container.vault.onAppBackground()
        com.dosyam.app.launcher.StorageWidget.refresh(this)
    }

    override fun onResume() {
        super.onResume()
        hasAccess.value = Environment.isExternalStorageManager()
    }

    private fun requestAllFilesAccess() {
        startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
    }
}
