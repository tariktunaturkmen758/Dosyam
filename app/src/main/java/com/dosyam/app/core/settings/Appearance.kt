package com.dosyam.app.core.settings

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.dosyam.app.R

/** Vurgu rengi; [WALLPAPER] telefonun duvar kâğıdından (Android 12+) alınır. */
enum class Accent(val argb: Long?) {
    BLUE(0xFF2F7BF6),
    CORAL(0xFFF2546B),
    GREEN(0xFF1FA67A),
    ORANGE(0xFFF26B2E),
    AMBER(0xFFD9822B),
    WALLPAPER(null),
}

/**
 * Ana ekran simgesi. Her biri manifestte MainActivity'ye giden bir activity-alias ([alias]); aynı anda yalnız biri
 * açık olur. Simge seçilince vurgu rengi de eşi olan [accent] olur (sonradan ayrıca değiştirilebilir).
 */
enum class AppIcon(val alias: String, val iconRes: Int, val accent: Accent) {
    NAVY("SimgeLacivert", R.mipmap.ic_launcher_lacivert, Accent.BLUE),
    SUNSET("SimgeGunbatimi", R.mipmap.ic_launcher_gunbatimi, Accent.CORAL),
    FOREST("SimgeOrman", R.mipmap.ic_launcher_orman, Accent.GREEN),
    NIGHT("SimgeGece", R.mipmap.ic_launcher_gece, Accent.ORANGE),
    LIGHT("SimgeAcik", R.mipmap.ic_launcher_acik, Accent.BLUE),
    AMBER("SimgeAmber", R.mipmap.ic_launcher_amber, Accent.AMBER),
    ;

    /** Paket adı (applicationId, ör. .deneme ekiyle) ile sınıf adı (kaynak paketi) farklı olabilir. */
    fun component(context: Context) = ComponentName(context.packageName, "com.dosyam.app.$alias")

    companion object {
        /** Şu an açık olan simge; hiçbiri açıkça seçilmediyse manifestteki varsayılan ([NAVY]). */
        fun current(context: Context): AppIcon {
            val pm = context.packageManager
            return entries.firstOrNull { pm.getComponentEnabledSetting(it.component(context)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED }
                ?: NAVY
        }

        /** Önce yenisi açılır, sonra diğerleri kapanır: arada simgesiz an olmaz. Başlatıcı birkaç saniyede yeniler. */
        fun apply(context: Context, icon: AppIcon) {
            val pm = context.packageManager
            pm.setComponentEnabledSetting(icon.component(context), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
            entries.filter { it != icon }.forEach {
                pm.setComponentEnabledSetting(it.component(context), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
            }
        }
    }
}
