package com.dosyam.app.player

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import android.app.PictureInPictureParams
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Build
import android.util.Rational
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.dosyam.app.DosyamApp
import com.dosyam.app.core.settings.AppSettings
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import com.dosyam.app.core.open.resolveFile
import com.dosyam.app.core.storage.storageVolumes
import com.dosyam.app.docs.isUnderRoots
import android.provider.OpenableColumns
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.dosyam.app.core.settings.ThemeMode
import com.dosyam.app.ui.theme.DosyamTheme
import java.io.File

/** Tam ekran video oynatıcı. Uygulamadan (yol listesiyle) ya da dış uygulamalardan (VIEW intent) açılır. */
class VideoPlayerActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.dosyam.app.core.i18n.AppLanguage.wrap(newBase))
    }

    private val vm: PlayerViewModel by viewModels()
    private var inPip by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        hideSystemBars()
        // Her zaman dikey başlar; yatay yalnız döndür düğmesiyle.
        if (savedInstanceState == null) requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        val (specs, index) = readIntent(intent)
        if (specs.isEmpty() && savedInstanceState == null) {
            android.widget.Toast.makeText(this, str(R.string.video_open_failed), android.widget.Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        vm.load(specs, index)
        val settingsRepo = (application as DosyamApp).container.settings
        setContent {
            val settings by settingsRepo.settings.collectAsState(initial = AppSettings())
            val scope = rememberCoroutineScope()
            DosyamTheme(ThemeMode.DARK) {
                PlayerScreen(
                    vm, inPip, settings.subtitleScale,
                    onSubtitleScale = { v -> scope.launch { settingsRepo.update { it.copy(subtitleScale = v) } } },
                    onRotate = ::toggleRotation,
                    onPip = { enterPictureInPictureMode(pipParams(vm.ui.value.videoAspect)) },
                    onEdit = { vm.currentFile()?.let { vm.pause(); startActivity(com.dosyam.app.edit.VideoEditorActivity.intent(this, it)) } },
                    onBack = ::finish,
                )
            }
        }
        // Ekran yalnız oynarken açık kalır; küçük pencereye otomatik geçiş de yalnız oynarken.
        lifecycleScope.launch {
            vm.ui.map { it.isPlaying }.distinctUntilChanged().collect { playing ->
                if (playing) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                setPictureInPictureParams(pipParams(vm.ui.value.videoAspect))
            }
        }
        // Küçük pencere oranı videonun gerçek en/boyuna göre.
        lifecycleScope.launch {
            vm.ui.map { it.videoAspect }.distinctUntilChanged().collect { aspect -> setPictureInPictureParams(pipParams(aspect)) }
        }
    }

    /** Küçük penceredeyken (singleTask) başka bir video açıldı: yeni listeyi yükle, tam ekrana dön. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val (specs, index) = readIntent(intent)
        if (specs.isEmpty()) {
            android.widget.Toast.makeText(this, str(R.string.video_open_failed), android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        vm.replace(specs, index)
    }

    private fun toggleRotation() {
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        requestedOrientation = if (landscape) ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }

    private fun pipParams(aspect: Float?): PictureInPictureParams {
        // Sistem sınırları (1/2.39 … 2.39) yuvarlamaya takılmadan, tam kesirle sıkıştırılır.
        val a = aspect ?: (16f / 9f)
        val ratio = when {
            a >= 2.39f -> Rational(239, 100)
            a <= 100f / 239f -> Rational(100, 239)
            else -> Rational((a * 10_000).toInt(), 10_000)
        }
        return PictureInPictureParams.Builder()
            .setAspectRatio(ratio)
            .apply { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setAutoEnterEnabled(vm.player.isPlaying) }
            .build()
    }

    /** Android 11'de otomatik PiP yok: ana ekrana dönülünce oynuyorsa küçük pencereye geç. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && vm.player.isPlaying) enterPictureInPictureMode(pipParams(vm.ui.value.videoAspect))
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPip = isInPictureInPictureMode
    }

    override fun onStop() {
        super.onStop()
        vm.saveNow()
        if (!isInPictureInPictureMode) vm.player.pause()
    }

    private fun hideSystemBars() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    /**
     * Uygulama içinden: yol listesi + sıra. Dışarıdan (yalnız [ALIAS] üzerinden): URI; yol paylaşılan depolamada
     * çözülürse klasördeki videolar listelenir. Dosya yolu (EXTRA_FILE) dışarıdan kabul edilmez; aksi halde
     * Dosyam'ın tüm dosyalara erişim izni başka bir uygulamanın, izni olmadığı dosyaları açtırmasına aracı olurdu.
     */
    private fun readIntent(intent: Intent): Pair<List<MediaSpec>, Int> {
        val internal = intent.component?.className == VideoPlayerActivity::class.java.name
        val fromApp = if (internal) intent.getStringExtra(EXTRA_FILE)?.let(::File) else null
        // Uygulama içinden: ekranda görülen sıra (boyut sıralaması, kategori…), klasörler arası.
        val ordered = fromApp?.let { PlaylistHandoff.take(it) }
        if (fromApp != null && ordered != null) {
            val (items, index) = listPlaylist(fromApp, ordered) { dir -> dir.listFiles()?.toList().orEmpty() }
            return items.map { (f, subs) -> MediaSpec(f.path, Uri.fromFile(f), f.nameWithoutExtension, subs) } to index
        }
        val roots = storageVolumes(this).map { it.root.path }
        val file = fromApp ?: intent.data?.let { resolveFile(this, it) }?.canonicalFile?.takeIf { isUnderRoots(it.path, roots) }
        if (file == null && intent.data?.scheme == "file") return emptyList<MediaSpec>() to 0
        if (file != null) {
            // Klasör bir kez listelenir; liste tıklanan videonun klasöründen kurulur.
            val folder = file.parentFile?.listFiles()?.filter { !it.name.startsWith(".") }.orEmpty()
            val (items, index) = folderPlaylist(file, folder)
            return items.map { (f, subs) -> MediaSpec(f.path, Uri.fromFile(f), f.nameWithoutExtension, subs) } to index
        }
        val uri = intent.data ?: return emptyList<MediaSpec>() to 0
        return listOf(MediaSpec(uri.toString(), uri, displayName(uri) ?: "Video")) to 0
    }

    private fun displayName(uri: Uri): String? = runCatching {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0)?.substringBeforeLast('.') else null
        }
    }.getOrNull()

    companion object {
        private const val EXTRA_FILE = "file"

        /** Yalnız tıklanan dosya taşınır (binlerce yol intent sınırını aşmasın); liste klasörden kurulur. */
        fun intent(context: Context, file: File): Intent =
            Intent(context, VideoPlayerActivity::class.java).putExtra(EXTRA_FILE, file.path)
    }
}
