package com.dosyam.app.docs

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import android.annotation.SuppressLint
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import java.io.ByteArrayInputStream

/**
 * Word/Excel/PowerPoint: uygulamaya gömülü JS kütüphaneleriyle WebView'de. Belge baytları yalnız
 * https://appassets.androidplatform.net/dosya/belge adresinden verilir; başka her istek engellenir.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun OfficeViewer(source: DocumentSource, type: DocType, onReady: () -> Unit, onError: (String) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val html = type == DocType.HTML
    val page = when (type) {
        DocType.HTML -> null
        DocType.WORD -> "word.html"
        DocType.EXCEL -> if (isCsv(source)) "excel.html?csv=1" else "excel.html"
        else -> "sunum.html"
    }
    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            val loader = WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(ctx))
                .addPathHandler("/dosya/") { path ->
                    if (path != "belge") null
                    else runCatching { WebResourceResponse(if (html) "text/html" else "application/octet-stream", null, source.open(context)) }.getOrNull()
                }
                .build()
            WebView(ctx).apply {
                setBackgroundColor(if (html) android.graphics.Color.WHITE else android.graphics.Color.parseColor("#111111"))
                // HTML dosyası bize ait değil: JavaScript'i kapalı, yalnız görüntülenir.
                settings.javaScriptEnabled = !html
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                // Mobil ayarı olmayan HTML sayfaları masaüstü genişliğinde küçücük çizilmesin.
                settings.useWideViewPort = !html
                settings.loadWithOverviewMode = !html
                settings.builtInZoomControls = true
                settings.displayZoomControls = false
                settings.textZoom = 100
                addJavascriptInterface(object {
                    @JavascriptInterface fun hazir() = post(onReady)
                    @JavascriptInterface fun hata(message: String) = post { onError(message) }
                }, "Android")
                webViewClient = object : WebViewClient() {
                    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse =
                        loader.shouldInterceptRequest(request.url)
                            ?: WebResourceResponse("text/plain", "utf-8", 403, str(R.string.blocked), emptyMap(), ByteArrayInputStream(ByteArray(0)))

                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean = true

                    override fun onPageFinished(view: WebView, url: String) {
                        if (html) onReady()
                    }

                    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                        if (request.isForMainFrame) onError(error.description.toString())
                    }

                    // Varsayılan (false) davranış: WebView işleyicisi çökerse uygulama da kapanır. Bunun yerine hata göster;
                    // hata ekranına geçince WebView kaldırılıp yok edilir.
                    override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                        onError(str(R.string.doc_too_complex))
                        return true
                    }
                }
                loadUrl(if (page == null) "https://appassets.androidplatform.net/dosya/belge" else "https://appassets.androidplatform.net/assets/belge/$page")
            }
        },
        onRelease = { it.destroy() },
    )
}

private fun isCsv(source: DocumentSource): Boolean =
    source.name.endsWith(".csv", ignoreCase = true) || source.mime == "text/csv" || source.mime == "text/comma-separated-values"
