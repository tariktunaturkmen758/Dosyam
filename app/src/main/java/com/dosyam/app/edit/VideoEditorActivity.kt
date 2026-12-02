package com.dosyam.app.edit

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.media3.common.MimeTypes
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.VideoEncoderSettings
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.dosyam.app.DosyamApp
import com.dosyam.app.core.settings.ThemeMode
import com.dosyam.app.ui.theme.DosyamTheme
import java.io.File

/** Video düzenleyici: kes, birleştir, döndür, ses/müzik, hız, kırp → aynı klasöre "ad_duzenlendi.mp4" (orijinal değişmez). */
class VideoEditorActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.dosyam.app.core.i18n.AppLanguage.wrap(newBase))
    }

    private var transformer: Transformer? = null
    private var partFile: File? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val file = intent.getStringExtra(EXTRA_FILE)?.let(::File)?.takeIf { it.canRead() }
        val meta = file?.let(::readVideoMeta)
        setContent {
            DosyamTheme(ThemeMode.DARK) {
                if (file == null || meta == null) {
                    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) { Text(str(R.string.video_open_failed), color = Color.White) }
                } else {
                    VideoEditorScreen(file, meta, onClose = ::finish, onExport = ::export, onCancelExport = ::cancelExport, progress = ::progress)
                }
            }
        }
    }

    override fun onDestroy() {
        if (transformer != null) cancelExport()
        super.onDestroy()
    }

    private fun cancelExport() {
        transformer?.cancel()
        transformer = null
        partFile?.delete()
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun export(edit: VideoEdit, metas: Map<String, VideoMeta>, instagram: Boolean, onDone: (File?) -> Unit) {
        val first = File(edit.clips.first().path)
        val dir = first.parentFile ?: return onDone(null)
        val target = File(dir, editedVideoName(first.name, if (instagram) "instagram" else "duzenlendi") { File(dir, it).exists() })
        val tmp = File(dir, ".${target.name}.dosyam-part")
        partFile = tmp
        val composition = runCatching { buildComposition(edit, metas, instagram) }.getOrElse { return onDone(null) }
        val t = Transformer.Builder(this)
            .setVideoMimeType(MimeTypes.VIDEO_H264)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .apply {
                if (instagram) setEncoderFactory(
                    DefaultEncoderFactory.Builder(this@VideoEditorActivity)
                        .setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(INSTAGRAM_VIDEO_BITRATE).build())
                        .build(),
                )
            }
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    transformer = null
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    val ok = tmp.renameTo(target)
                    if (ok) (application as DosyamApp).container.notifyChanged(listOf(target)) else tmp.delete()
                    onDone(if (ok) target else null)
                }

                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                    android.util.Log.e("Dosyam", "Video dışa aktarılamadı", exportException)
                    transformer = null
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    tmp.delete()
                    onDone(null)
                }
            })
            .build()
        transformer = t
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        t.start(composition, tmp.path)
    }

    /** Dışa aktarma ilerlemesi (0..100); sürmüyorsa null. */
    private fun progress(): Int? {
        val t = transformer ?: return null
        val holder = ProgressHolder()
        return if (t.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) holder.progress else 0
    }

    companion object {
        private const val EXTRA_FILE = "file"
        fun intent(context: Context, file: File): Intent = Intent(context, VideoEditorActivity::class.java).putExtra(EXTRA_FILE, file.path)
    }
}
