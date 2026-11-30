package com.dosyam.app.core.i18n

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import java.util.Locale

/**
 * Uygulama dili. Android 13+'da sistemin uygulama dili ayarı (LocaleManager) kullanılır: Ayarlar > Uygulamalar >
 * Dosyam > Dil'den de değiştirilebilir. Daha eskide seçim saklanıp her bağlam ([wrap]) o dille açılır.
 */
object AppLanguage {
    /** Dil etiketi ve kendi dilindeki adı; "" telefonun dili. */
    val options: List<Pair<String, String>> = listOf(
        "tr" to "Türkçe",
        "en" to "English",
        "es" to "Español",
        "pt" to "Português",
        "ru" to "Русский",
        "hi" to "हिन्दी",
        "id" to "Bahasa Indonesia",
        "zh-Hans" to "中文（简体）",
    )

    private const val PREFS = "dil"
    private const val KEY = "etiket"

    /** Seçili dil etiketi; "" telefonun dili. */
    fun current(context: Context): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java).applicationLocales.toLanguageTags().substringBefore(',')
        } else {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "").orEmpty()
        }

    /** Android 13+'da sistem etkinlikleri kendisi yeniden kurar; eskide [activity] yeniden oluşturulur. */
    fun set(activity: Activity, tag: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activity.getSystemService(LocaleManager::class.java).applicationLocales =
                if (tag.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
        } else {
            activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, tag).apply()
            localized = null
            activity.recreate()
        }
    }

    /** Etkinliklerin ve uygulamanın attachBaseContext'inde: Android 12 ve öncesinde seçili dili uygular. */
    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return base
        val tag = base.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "").orEmpty()
        if (tag.isEmpty()) return base
        val locales = LocaleList.forLanguageTags(tag)
        Locale.setDefault(locales[0])
        val config = Configuration(base.resources.configuration).apply { setLocales(locales) }
        return base.createConfigurationContext(config)
    }

    private lateinit var app: Context
    @Volatile private var localized: Pair<String, Context>? = null

    fun init(context: Context) {
        app = context.applicationContext
    }

    /**
     * Seçili dildeki bağlam. Android 13+'da sistem uygulama dilini tüm sürece uygular (uygulama bağlamı da o dilde);
     * eskide seçim değişince [set] önbelleği boşaltır.
     */
    fun context(): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return app
        localized?.let { return it.second }
        return wrap(app).also { localized = "" to it }
    }

    /** Birim testlerinde Android kaynakları yok: metinler buradan (ör. values-tr dosyasından) gelir. */
    @androidx.annotation.VisibleForTesting
    var testResolver: ((id: Int, quantity: Int?, args: Array<out Any?>) -> String)? = null
}

/** Kod içinden metin: `str(R.string.x, arg)`. Dil değişince etkinlik yeniden kurulduğundan ekranlarda da kullanılır. */
fun str(@StringRes id: Int, vararg args: Any?): String =
    AppLanguage.testResolver?.invoke(id, null, args) ?: AppLanguage.context().getString(id, *args)

fun plural(@PluralsRes id: Int, count: Int, vararg args: Any?): String =
    AppLanguage.testResolver?.invoke(id, count, args) ?: AppLanguage.context().resources.getQuantityString(id, count, *args)
