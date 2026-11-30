package com.dosyam.app.core.settings

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.dosyam.app.core.util.SortField
import com.dosyam.app.core.util.SortOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode { DARK, LIGHT, SYSTEM }

enum class ViewMode { LIST, GRID, GALLERY }

data class AppSettings(
    val sort: SortOrder = SortOrder(),
    val viewMode: ViewMode = ViewMode.LIST,
    val showHidden: Boolean = false,
    val useTrash: Boolean = true,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val accent: Accent = Accent.BLUE,
    val favorites: List<String> = emptyList(),
    val batteryHintShown: Boolean = false,
    val autoNext: Boolean = true,
    val subtitleScale: Float = 1f,
    /** Klasöre/listeye özel sıralama ve görünüm; anahtarı [locationKey]. Kaydı olmayan yer varsayılanı kullanır. */
    val locationSorts: Map<String, SortOrder> = emptyMap(),
    val locationViews: Map<String, ViewMode> = emptyMap(),
)

internal object Keys {
    val sortField = stringPreferencesKey("sort_field")
    val sortAscending = booleanPreferencesKey("sort_ascending")
    val viewMode = stringPreferencesKey("view_mode")
    val showHidden = booleanPreferencesKey("show_hidden")
    val useTrash = booleanPreferencesKey("use_trash")
    // v0.6'ya kadar her ayar kaydında tema da (varsayılan KOYU) yazılıyordu; seçilmiş mi bilinmiyor.
    // Yeni anahtar: v0.7 ile herkes "sistemi takip et"ten başlar.
    val theme = stringPreferencesKey("theme_mode")
    val accent = stringPreferencesKey("accent")
    val favorites = stringPreferencesKey("favorites") // sıra korunsun diye satır satır
    val batteryHintShown = booleanPreferencesKey("battery_hint_shown")
    val autoNext = booleanPreferencesKey("auto_next")
    val subtitleScale = floatPreferencesKey("subtitle_scale")
    val locationSorts = stringPreferencesKey("location_sorts") // satır başına: anahtar, ALAN, artan (sekmeyle ayrılı)
    val locationViews = stringPreferencesKey("location_views") // satır başına: anahtar, GÖRÜNÜM (sekmeyle ayrılı)
}

private fun parseLines(raw: String?): List<List<String>> =
    raw?.split('\n')?.filter { it.isNotEmpty() }?.map { it.split('\t') }.orEmpty()

private fun parseSorts(raw: String?): Map<String, SortOrder> = parseLines(raw).mapNotNull { p ->
    if (p.size != 3) return@mapNotNull null
    val field = SortField.entries.firstOrNull { it.name == p[1] } ?: return@mapNotNull null
    p[0] to SortOrder(field, p[2] == "1")
}.toMap()

private fun parseViews(raw: String?): Map<String, ViewMode> = parseLines(raw).mapNotNull { p ->
    if (p.size != 2) return@mapNotNull null
    p[0] to (ViewMode.entries.firstOrNull { it.name == p[1] } ?: return@mapNotNull null)
}.toMap()

private inline fun <reified E : Enum<E>> enumOr(name: String?, default: E): E =
    name?.let { n -> enumValues<E>().firstOrNull { it.name == n } } ?: default

internal fun Preferences.toAppSettings(): AppSettings {
    val d = AppSettings()
    return AppSettings(
        sort = SortOrder(enumOr(this[Keys.sortField], d.sort.field), this[Keys.sortAscending] ?: d.sort.ascending),
        viewMode = enumOr(this[Keys.viewMode], d.viewMode),
        showHidden = this[Keys.showHidden] ?: d.showHidden,
        useTrash = this[Keys.useTrash] ?: d.useTrash,
        theme = enumOr(this[Keys.theme], d.theme),
        accent = enumOr(this[Keys.accent], d.accent),
        favorites = this[Keys.favorites]?.split('\n')?.filter { it.isNotEmpty() } ?: d.favorites,
        batteryHintShown = this[Keys.batteryHintShown] ?: d.batteryHintShown,
        autoNext = this[Keys.autoNext] ?: d.autoNext,
        subtitleScale = this[Keys.subtitleScale] ?: d.subtitleScale,
        locationSorts = parseSorts(this[Keys.locationSorts]),
        locationViews = parseViews(this[Keys.locationViews]),
    )
}

internal fun AppSettings.writeTo(p: MutablePreferences) {
    p[Keys.sortField] = sort.field.name
    p[Keys.sortAscending] = sort.ascending
    p[Keys.viewMode] = viewMode.name
    p[Keys.showHidden] = showHidden
    p[Keys.useTrash] = useTrash
    p[Keys.theme] = theme.name
    p[Keys.accent] = accent.name
    p[Keys.favorites] = favorites.joinToString("\n")
    p[Keys.batteryHintShown] = batteryHintShown
    p[Keys.autoNext] = autoNext
    p[Keys.subtitleScale] = subtitleScale
    p[Keys.locationSorts] = locationSorts.entries.joinToString("\n") { (k, o) -> "$k\t${o.field.name}\t${if (o.ascending) 1 else 0}" }
    p[Keys.locationViews] = locationViews.entries.joinToString("\n") { (k, v) -> "$k\t${v.name}" }
}

private val Context.dataStore by preferencesDataStore(name = "ayarlar")

class SettingsRepository(private val context: Context) {
    val settings: Flow<AppSettings> = context.dataStore.data.map { it.toAppSettings() }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs -> transform(prefs.toAppSettings()).writeTo(prefs) }
    }
}
