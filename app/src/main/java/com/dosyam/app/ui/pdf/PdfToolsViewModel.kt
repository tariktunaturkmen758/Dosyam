package com.dosyam.app.ui.pdf

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import android.os.Environment
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dosyam.app.AppContainer
import com.dosyam.app.core.ops.FileOp
import com.dosyam.app.core.ops.OpState
import com.dosyam.app.core.ops.OperationCancelledException
import com.dosyam.app.core.pdf.PageEdit
import com.dosyam.app.core.pdf.PdfTools
import com.dosyam.app.core.util.uniqueName
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PdfToolsViewModel(private val c: AppContainer) : ViewModel() {
    val tools by lazy { PdfTools(c.app) }

    private val _result = MutableStateFlow<List<File>?>(null)
    /** Son biten işin oluşturduğu dosyalar ("Hazır" kutusu için). */
    val result: StateFlow<List<File>?> = _result.asStateFlow()
    private var pending: FileOp.Task? = null

    init {
        viewModelScope.launch {
            c.queue.state.collect { s ->
                if (s is OpState.Finished && s.op === pending) {
                    pending = null
                    if (!s.result.cancelled && s.result.failures.isEmpty()) _result.value = s.result.touched
                }
            }
        }
    }

    fun dismissResult() { _result.value = null }

    /** Resimlerden ya da taramadan oluşan PDF'ler buraya: Belgeler/Dosyam. */
    private val docsDir: File
        get() = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS), "Dosyam")

    fun defaultName(prefix: String): String =
        "$prefix " + SimpleDateFormat("yyyy-MM-dd HH.mm", Locale.forLanguageTag("tr")).format(Date()) + ".pdf"

    private fun target(dir: File, name: String): File {
        val n = name.trim().let { if (it.endsWith(".pdf", ignoreCase = true)) it else "$it.pdf" }
        return File(dir, uniqueName(n, false) { File(dir, it).exists() })
    }

    private fun run(label: String, done: String, work: (() -> Boolean, (Int, Int) -> Unit) -> List<File>) {
        val task = FileOp.Task(label, done) { cancelled, progress ->
            try {
                work(cancelled, progress)
            } catch (e: OperationCancelledException) {
                throw e
            } catch (e: IOException) {
                throw e
            } catch (e: Exception) {
                // PdfBox bozuk dosyalarda çalışma zamanı hataları da atabiliyor: kartta okunur bir mesaj olsun.
                throw IOException(str(R.string.op_failed, e.message ?: e.javaClass.simpleName), e)
            }
        }
        pending = task
        c.queue.enqueue(task)
    }

    fun imagesToPdf(images: List<File>, name: String, document: Boolean) = run(str(R.string.pdf_creating), str(R.string.pdf_created)) { cancelled, progress ->
        docsDir.mkdirs()
        val out = target(docsDir, name)
        tools.imagesToPdf(images, out, document, cancelled, progress)
        listOf(out)
    }

    fun merge(pdfs: List<File>, name: String) = run(str(R.string.pdf_merging), str(R.string.pdf_merged)) { cancelled, progress ->
        val out = target(pdfs.first().parentFile ?: docsDir, name)
        tools.merge(pdfs, out, cancelled, progress)
        listOf(out)
    }

    fun rebuild(pdf: File, pages: List<PageEdit>, name: String, label: String, done: String) = run(label, done) { cancelled, progress ->
        val out = target(pdf.parentFile ?: docsDir, name)
        tools.rebuild(pdf, pages, out, cancelled, progress)
        listOf(out)
    }

    fun splitAll(pdf: File) = run(str(R.string.pdf_splitting_all), str(R.string.pdf_split_all_done)) { cancelled, progress ->
        val dir = pdf.parentFile ?: docsDir
        val folder = File(dir, uniqueName(str(R.string.pdf_pages_folder, pdf.nameWithoutExtension), true) { File(dir, it).exists() })
        if (!folder.mkdirs()) throw IOException(str(R.string.err_mkdir, folder.name))
        try {
            tools.splitAll(pdf, folder, cancelled, progress) + folder
        } catch (e: Throwable) {
            folder.deleteRecursively()
            throw e
        }
    }

    fun toImages(pdf: File) = run(str(R.string.pdf_rendering), str(R.string.pdf_rendered)) { cancelled, progress ->
        val dir = pdf.parentFile ?: docsDir
        val folder = File(dir, uniqueName(str(R.string.pdf_images_folder, pdf.nameWithoutExtension), true) { File(dir, it).exists() })
        try {
            tools.pdfToImages(pdf, folder, cancelled, progress) + folder
        } catch (e: Throwable) {
            folder.deleteRecursively()
            throw e
        }
    }

    suspend fun mediaList(category: com.dosyam.app.core.model.Category) =
        c.mediaIndex.list(category).filter { it.file.canRead() }.sortedByDescending { it.lastModified }
}
