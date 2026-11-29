package com.dosyam.app.ui.settings

import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.border
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.dosyam.app.core.settings.AppSettings
import com.dosyam.app.core.settings.SettingsRepository
import com.dosyam.app.core.settings.ThemeMode
import com.dosyam.app.core.settings.ViewMode
import com.dosyam.app.core.util.SortField
import com.dosyam.app.ui.nav.bottomContentPadding
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(repo: SettingsRepository, onBack: () -> Unit) {
    val s by repo.settings.collectAsState(initial = AppSettings())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    fun update(t: (AppSettings) -> AppSettings) = scope.launch { repo.update(t) }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        com.dosyam.app.ui.theme.ScreenHeader("Ayarlar", onBack)
        LazyColumn(contentPadding = PaddingValues(bottom = bottomContentPadding())) {
            item {
                Section("Tema") {
                    Choices(listOf(ThemeMode.DARK to "Koyu", ThemeMode.LIGHT to "Açık", ThemeMode.SYSTEM to "Sistem"), s.theme) { v ->
                        update { it.copy(theme = v) }
                    }
                }
            }
            item {
                Section("Varsayılan görünüm") {
                    Choices(listOf(ViewMode.LIST to "Liste", ViewMode.GRID to "Izgara", ViewMode.GALLERY to "Galeri"), s.viewMode) { v ->
                        update { it.copy(viewMode = v) }
                    }
                }
            }
            item {
                Section("Varsayılan sıralama") {
                    Choices(
                        listOf(SortField.NAME to "Ad", SortField.DATE to "Tarih", SortField.SIZE to "Boyut", SortField.TYPE to "Tür"),
                        s.sort.field,
                    ) { v -> update { it.copy(sort = it.sort.copy(field = v)) } }
                    Choices(listOf(true to "Artan", false to "Azalan"), s.sort.ascending) { v ->
                        update { it.copy(sort = it.sort.copy(ascending = v)) }
                    }
                }
            }
            item {
                Section("Dosyalar") {
                    Toggle("Gizli dosyaları göster", "Adı nokta ile başlayan dosya ve klasörler", s.showHidden) { v ->
                        update { it.copy(showHidden = v) }
                    }
                    Toggle("Silerken çöp kutusunu kullan", "Silinenler 30 gün boyunca geri getirilebilir", s.useTrash) { v ->
                        update { it.copy(useTrash = v) }
                    }
                }
            }
            item {
                Section("Video") {
                    Toggle("Bitince sonraki videoyu oynat", "Klasördeki bir sonraki video kendiliğinden başlar", s.autoNext) { v ->
                        update { it.copy(autoNext = v) }
                    }
                }
            }
            item {
                Section("Pil") {
                    Column(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }.padding(vertical = 8.dp),
                    ) {
                        Text("Pil kısıtlamasını kaldır", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Uzun kopyalamalar yarıda kesilmesin diye: Uygulama bilgisi → Pil tasarrufu → Kısıtlama yok",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item {
                Section("Hakkında") {
                    Text("Dosyam 0.7.1. Reklamsız, internet izni yok.", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        com.dosyam.app.ui.theme.SectionLabel(title)
        com.dosyam.app.ui.theme.Group {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
        }
    }
}

/** Parçalı seçim: çerçeve içinde eşit parçalar, seçili olan mavi dolgulu. */
@Composable
private fun <T> Choices(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    val frame = MaterialTheme.colorScheme.outlineVariant
    Row(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).border(1.dp, frame, MaterialTheme.shapes.small)) {
        options.forEachIndexed { i, (value, label) ->
            val on = value == selected
            if (i > 0) Box(Modifier.width(1.dp).height(44.dp).background(frame))
            Box(
                Modifier.weight(1f).height(44.dp)
                    .background(if (on) com.dosyam.app.ui.theme.DosyamColors.accentFill else androidx.compose.ui.graphics.Color.Transparent)
                    .clickable { onSelect(value) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    color = if (on) com.dosyam.app.ui.theme.DosyamColors.onAccentFill else MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }
    }
}

@Composable
private fun Toggle(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
