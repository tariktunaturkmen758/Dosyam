package com.dosyam.app.launcher

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.dosyam.app.R
import com.dosyam.app.core.settings.AppIcon

/** Ana ekrandan (kısayol, hızlı ayar kutucuğu, widget) doğrudan açılabilen ekranlar. */
enum class Entry(val id: String, val labelRes: Int, val iconRes: Int) {
    STORAGE("depolama", R.string.ks_depolama, R.drawable.ks_depolama),
    SEARCH("ara", R.string.ks_ara, R.drawable.ks_ara),
    TRASH("cop", R.string.ks_cop, R.drawable.ks_cop),
    VAULT("kasa", R.string.ks_kasa, R.drawable.ks_kasa),
    ;

    companion object {
        const val EXTRA = "com.dosyam.app.GIRIS"

        fun from(intent: Intent?): Entry? = intent?.getStringExtra(EXTRA)?.let { id -> entries.firstOrNull { it.id == id } }

        /** MainActivity'ye doğrudan (simge takma adına değil): simge değişince eski kısayollar da çalışır. */
        fun intent(context: Context, entry: Entry): Intent =
            Intent(EXTRA).setClassName(context.packageName, "com.dosyam.app.MainActivity")
                .putExtra(EXTRA, entry.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
}

object AppShortcuts {
    /**
     * Simgeye uzun basınca çıkan kısayollar. Kısayollar açık olan simge takma adına bağlıdır; simge değişince
     * sistem eskilerini kaldırdığından her açılışta ve simge değişiminde yeniden yayımlanır.
     */
    fun publish(context: Context, icon: AppIcon = AppIcon.enabled(context)) {
        val shortcuts = Entry.entries.mapIndexed { rank, e ->
            ShortcutInfoCompat.Builder(context, e.id)
                .setShortLabel(context.getString(e.labelRes))
                .setIcon(IconCompat.createWithResource(context, e.iconRes))
                .setIntent(Entry.intent(context, e))
                .setActivity(icon.component(context))
                .setRank(rank)
                .build()
        }
        runCatching { ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts) }
    }
}
