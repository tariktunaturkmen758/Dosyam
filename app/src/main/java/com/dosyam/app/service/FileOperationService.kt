package com.dosyam.app.service

import com.dosyam.app.core.i18n.str
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import com.dosyam.app.DosyamApp
import com.dosyam.app.MainActivity
import com.dosyam.app.R
import com.dosyam.app.core.ops.OpState
import com.dosyam.app.core.ops.statusLine
import com.dosyam.app.core.ops.summary
import com.dosyam.app.core.ops.title
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Kuyrukta işlem varken uygulamayı ayakta tutar ve ilerlemeyi bildirimde gösterir. */
class FileOperationService : Service() {
    private val scope = MainScope()
    private val queue get() = (application as DosyamApp).container.queue
    private lateinit var nm: NotificationManager
    private var lastUpdate = 0L
    private var lastStartId = 0
    private var isForeground = false

    override fun onCreate() {
        super.onCreate()
        nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, str(R.string.notif_channel_ops), NotificationManager.IMPORTANCE_LOW))
        scope.launch {
            queue.state.collect { state ->
                when (state) {
                    is OpState.Running -> {
                        ensureForeground()
                        val now = System.currentTimeMillis()
                        if (now - lastUpdate >= 500) {
                            lastUpdate = now
                            val p = state.progress
                            val pct = if (p.totalBytes > 0) (p.bytesDone * 100 / p.totalBytes).toInt() else -1
                            nm.notify(PROGRESS_ID, build("${state.op.title()} — ${state.statusLine()}", pct, ongoing = true, sub = p.currentName))
                        }
                    }
                    is OpState.Finished -> if (isForeground) {
                        nm.notify(RESULT_ID, build(state.result.summary(state.op), null, ongoing = false))
                        finish()
                    }
                    OpState.Idle -> if (isForeground) finish()
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        lastStartId = startId
        if (intent?.action == ACTION_CANCEL) {
            queue.cancelCurrent()
        } else {
            ensureForeground()
            // Kısa bir işlem servis ayağa kalkmadan bitmiş olabilir: o durumda str(R.string.op_preparing) bildirimi takılı kalmasın.
            if (queue.state.value !is OpState.Running) finish()
        }
        return START_NOT_STICKY
    }

    /** Android 15+: dataSync günlük süre sınırı dolunca çağrılır. */
    override fun onTimeout(startId: Int, fgsType: Int) {
        queue.cancelCurrent()
        finish()
    }

    private fun ensureForeground() {
        if (isForeground) return
        startForeground(PROGRESS_ID, build(str(R.string.op_preparing), null, ongoing = true), ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        isForeground = true
        running = true
    }

    private fun finish() {
        isForeground = false
        running = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        // Bu arada yeni bir başlatma geldiyse stopSelf(id) servisi durdurmaz.
        stopSelf(lastStartId)
    }

    override fun onDestroy() {
        running = false
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun build(text: String, percent: Int?, ongoing: Boolean, sub: String? = null): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val b = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_dosyam)
            .setContentTitle(text)
            .setContentIntent(open)
            .setOngoing(ongoing)
            .setOnlyAlertOnce(true)
        sub?.takeIf { it.isNotEmpty() }?.let { b.setContentText(it) }
        if (ongoing) {
            if (percent != null && percent >= 0) b.setProgress(100, percent, false) else b.setProgress(0, 0, true)
            val cancel = PendingIntent.getService(
                this, 1, Intent(this, FileOperationService::class.java).setAction(ACTION_CANCEL),
                PendingIntent.FLAG_IMMUTABLE,
            )
            b.addAction(Notification.Action.Builder(null, str(R.string.cancel), cancel).build())
        } else {
            b.setAutoCancel(true)
        }
        return b.build()
    }

    companion object {
        @Volatile var running = false
            private set
        private const val CHANNEL = "dosya_islemleri"
        private const val PROGRESS_ID = 1
        private const val RESULT_ID = 2
        private const val ACTION_CANCEL = "com.dosyam.app.CANCEL"
    }
}
