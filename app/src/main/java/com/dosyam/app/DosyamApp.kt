package com.dosyam.app

import android.app.Application
import android.content.Intent
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.request.crossfade
import coil3.video.VideoFrameDecoder
import com.dosyam.app.core.ops.OpState
import com.dosyam.app.service.FileOperationService
import com.dosyam.app.ui.files.VideoThumbFetcher
import com.dosyam.app.ui.files.VideoThumbKeyer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DosyamApp : Application(), SingletonImageLoader.Factory {
    lateinit var container: AppContainer
        private set

    override fun attachBaseContext(base: android.content.Context) {
        super.attachBaseContext(com.dosyam.app.core.i18n.AppLanguage.wrap(base))
    }

    override fun onCreate() {
        super.onCreate()
        com.dosyam.app.core.i18n.AppLanguage.init(this)
        // Bekleyen simge değişikliği: uygulamanın hiçbir ekranı görünmüyorken (kullanıcı çıkınca) uygulanır.
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            private var started = 0
            override fun onActivityStarted(activity: android.app.Activity) { started++ }
            override fun onActivityStopped(activity: android.app.Activity) {
                if (--started == 0 && !activity.isChangingConfigurations) com.dosyam.app.core.settings.AppIcon.applyPending(this@DosyamApp)
            }
            override fun onActivityCreated(activity: android.app.Activity, savedInstanceState: android.os.Bundle?) {}
            override fun onActivityResumed(activity: android.app.Activity) {}
            override fun onActivityPaused(activity: android.app.Activity) {}
            override fun onActivitySaveInstanceState(activity: android.app.Activity, outState: android.os.Bundle) {}
            override fun onActivityDestroyed(activity: android.app.Activity) {}
        })
        container = AppContainer(this)
        // İşlem başlayınca ön plan servisini aç: ekran kapansa da kopyalama sürsün.
        container.appScope.launch {
            container.queue.state.collect { state ->
                if (state is OpState.Running && !FileOperationService.running) {
                    startForegroundService(Intent(this@DosyamApp, FileOperationService::class.java))
                }
            }
        }
        container.appScope.launch(Dispatchers.Default) { com.dosyam.app.launcher.AppShortcuts.publish(this@DosyamApp) }
        // 30 günü geçen çöp öğelerini temizle.
        container.appScope.launch(Dispatchers.IO) {
            container.trash.purgeOlderThan(container.volumeRoots(), System.currentTimeMillis())
        }
    }

    /** Resim ve video küçük resimleri için Coil (video karesi çözücüsüyle). */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                // Video küçük resmi önce sistemin hazır kopyasından (hızlı, kalıcı), yoksa kare çıkararak.
                add(VideoThumbKeyer())
                add(com.dosyam.app.ui.files.PdfThumbKeyer())
                add(com.dosyam.app.ui.files.PdfThumbFetcher.Factory())
                add(VideoThumbFetcher.Factory())
                add(VideoFrameDecoder.Factory())
            }
            .crossfade(true)
            .build()
}
