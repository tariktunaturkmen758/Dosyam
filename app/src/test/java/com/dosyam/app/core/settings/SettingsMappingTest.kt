package com.dosyam.app.core.settings

import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.mutablePreferencesOf
import com.dosyam.app.core.util.SortField
import com.dosyam.app.core.util.SortOrder
import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsMappingTest {
    @Test fun emptyPreferences_giveDefaults() = assertEquals(AppSettings(), emptyPreferences().toAppSettings())

    @Test fun roundTrip_keepsEveryField() {
        val s = AppSettings(
            sort = SortOrder(SortField.SIZE, ascending = false),
            viewMode = ViewMode.GALLERY,
            showHidden = true,
            useTrash = false,
            theme = ThemeMode.LIGHT,
            accent = Accent.CORAL,
            favorites = listOf("/storage/emulated/0/DCIM", "/storage/emulated/0/Ödevler"),
            batteryHintShown = true,
            autoNext = false,
            subtitleScale = 1.4f,
            locationSorts = mapOf("/storage/emulated/0/DCIM" to SortOrder(SortField.DATE, false), "all" to SortOrder(SortField.NAME, true)),
            locationViews = mapOf("/storage/emulated/0/Ödevler" to ViewMode.GRID),
        )
        val prefs = mutablePreferencesOf().also { s.writeTo(it) }
        assertEquals(s, prefs.toAppSettings())
    }

    @Test fun unknownEnumValue_fallsBackToDefault() {
        val prefs = mutablePreferencesOf().also { AppSettings().writeTo(it) }
        prefs[Keys.viewMode] = "YOK_BOYLE"
        assertEquals(ViewMode.LIST, prefs.toAppSettings().viewMode)
    }
}
