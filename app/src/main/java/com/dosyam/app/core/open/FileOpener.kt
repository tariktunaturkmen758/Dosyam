package com.dosyam.app.core.open

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.core.content.FileProvider
import com.dosyam.app.core.model.FileItem
import com.dosyam.app.core.model.FileKind
import com.dosyam.app.docs.DocumentViewerActivity
import com.dosyam.app.docs.docTypeOf
import com.dosyam.app.player.PlaylistHandoff
import com.dosyam.app.player.VideoPlayerActivity
import com.dosyam.app.player.buildPlaylist
import java.io.File

/** Dosyaları uygulama içinde (resim) ya da dış uygulamalarda açar, paylaşır, APK kurar. */
class FileOpener(private val context: Context) {

    /** Resim → [openImage], video → oynatıcı (aynı listedeki videolarla), ZIP → [askExtract], APK → kurulum, diğerleri → dış uygulama. */
    fun open(item: FileItem, siblings: List<FileItem>, openImage: () -> Unit, openAudio: (List<File>, Int) -> Unit, askExtract: (File) -> Unit) {
        when {
            item.kind == FileKind.IMAGE -> openImage()
            item.kind == FileKind.VIDEO -> playVideo(item.file, siblings.map { it.file })
            item.kind == FileKind.AUDIO -> {
                val playlist = buildPlaylist(item.file, siblings.map { it.file }, FileKind.AUDIO)
                openAudio(playlist.items, playlist.index)
            }
            docTypeOf(item.name) != null -> start(DocumentViewerActivity.intent(context, item.file))
            item.extension == "zip" -> askExtract(item.file)
            item.kind == FileKind.APK -> installApk(item.file)
            else -> view(item.file, chooser = false)
        }
    }

    /** Videoyu tam oynatıcıda açar; "sonraki/önceki" [playlist] sırasıyla. */
    fun playVideo(file: File, playlist: List<File>) {
        PlaylistHandoff.put(playlist)
        start(VideoPlayerActivity.intent(context, file))
    }

    fun editVideo(file: File) = start(com.dosyam.app.edit.VideoEditorActivity.intent(context, file))

    fun openWith(file: File) = view(file, chooser = true)

    fun share(files: List<File>) {
        if (files.isEmpty()) return
        val uris = files.map(::uriOf)
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0]).setType(mimeTypeOf(files[0]))
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris)).setType("*/*")
        }
        intent.clipData = ClipData.newRawUri(null, uris[0]).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        start(Intent.createChooser(intent, str(R.string.share)))
    }

    fun installApk(file: File) {
        if (!context.packageManager.canRequestPackageInstalls()) {
            toast(str(R.string.apk_install_permission))
            start(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")))
            return
        }
        start(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uriOf(file), "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
        )
    }

    fun mimeTypeOf(file: File): String =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "*/*"

    private fun view(file: File, chooser: Boolean) {
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uriOf(file), mimeTypeOf(file))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        start(if (chooser) Intent.createChooser(intent, str(R.string.open_with)) else intent)
    }

    private fun uriOf(file: File): Uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)

    private fun start(intent: Intent) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            toast(str(R.string.no_app_to_open))
        }
    }

    private fun toast(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
}
