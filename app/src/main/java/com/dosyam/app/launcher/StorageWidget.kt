package com.dosyam.app.launcher

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Environment
import android.os.StatFs
import android.widget.RemoteViews
import com.dosyam.app.R
import com.dosyam.app.core.util.formatSize

/** Ana ekran widget'ı: dahili depolamanın doluluğu; dokununca ya da "Temizle" ile depolama temizliği açılır. */
class StorageWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val views = views(context)
        ids.forEach { manager.updateAppWidget(it, views) }
    }

    companion object {
        /** Uygulamadan çıkarken (dosya silinmiş olabilir) güncel doluluğu yansıt. */
        fun refresh(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, StorageWidget::class.java))
            if (ids.isNotEmpty()) manager.updateAppWidget(ids, views(context))
        }

        private fun views(context: Context): RemoteViews {
            val v = RemoteViews(context.packageName, R.layout.widget_depolama)
            runCatching { StatFs(Environment.getExternalStorageDirectory().path) }.getOrNull()?.let { s ->
                val used = s.totalBytes - s.availableBytes
                v.setTextViewText(R.id.widget_bos, context.getString(R.string.bos_alan, formatSize(s.availableBytes)))
                v.setTextViewText(R.id.widget_dolu, context.getString(R.string.dolu_alan, formatSize(used), formatSize(s.totalBytes)))
                v.setProgressBar(R.id.widget_cubuk, 1000, if (s.totalBytes > 0) (used * 1000 / s.totalBytes).toInt() else 0, false)
            }
            val open = PendingIntent.getActivity(
                context, 1, Entry.intent(context, Entry.STORAGE), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            v.setOnClickPendingIntent(R.id.widget_kok, open)
            v.setOnClickPendingIntent(R.id.widget_temizle, open)
            return v
        }
    }
}
