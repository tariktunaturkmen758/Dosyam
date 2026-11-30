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
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.rounded.Check
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.dosyam.app.core.settings.Accent
import com.dosyam.app.core.settings.AppIcon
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
    var icon by remember { mutableStateOf(AppIcon.current(context)) }
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty() }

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
                Section("Uygulama simgesi") {
                    IconPicker(selected = icon) { v ->
                        icon = v
                        AppIcon.apply(context, v)
                        com.dosyam.app.launcher.AppShortcuts.publish(context, v)
                        update { it.copy(accent = v.accent) }
                    }
                    Text(
                        "Ana ekrandaki simge birkaç saniye içinde değişir. Vurgu rengi de simgeye uyar; aşağıdan ayrıca seçebilirsin.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item {
                Section("Vurgu rengi") {
                    AccentPicker(s.accent) { v -> update { it.copy(accent = v) } }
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
                    Text("Dosyam $version. Reklamsız, internet izni yok.", style = MaterialTheme.typography.bodyMedium)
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

@Composable
private fun IconPicker(selected: AppIcon, onSelect: (AppIcon) -> Unit) {
    val context = LocalContext.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        AppIcon.entries.forEach { ic ->
            val bitmap = remember(ic) {
                ContextCompat.getDrawable(context, ic.iconRes)?.toBitmap(144, 144)?.asImageBitmap()
            }
            val on = ic == selected
            Box(
                Modifier.size(48.dp).clip(CircleShape)
                    .border(if (on) 3.dp else 0.dp, if (on) MaterialTheme.colorScheme.primary else Color.Transparent, CircleShape)
                    .clickable { onSelect(ic) }
                    .padding(if (on) 5.dp else 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (bitmap != null) Image(bitmap, iconName(ic), Modifier.fillMaxSize().clip(CircleShape))
            }
        }
    }
}

private fun iconName(ic: AppIcon) = when (ic) {
    AppIcon.NAVY -> "Lacivert"
    AppIcon.SUNSET -> "Gün batımı"
    AppIcon.FOREST -> "Orman"
    AppIcon.NIGHT -> "Gece"
    AppIcon.LIGHT -> "Açık"
    AppIcon.AMBER -> "Amber"
}

@Composable
private fun AccentPicker(selected: Accent, onSelect: (Accent) -> Unit) {
    val options = Accent.entries.filter { it != Accent.WALLPAPER || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        options.forEach { a ->
            val on = a == selected
            Box(
                Modifier.size(44.dp).clip(CircleShape)
                    .border(if (on) 3.dp else 0.dp, if (on) MaterialTheme.colorScheme.onSurface else Color.Transparent, CircleShape)
                    .padding(if (on) 5.dp else 0.dp)
                    .clip(CircleShape)
                    .background(
                        a.argb?.let { SolidColor(Color(it)) }
                            ?: Brush.sweepGradient(listOf(Color(0xFFF2546B), Color(0xFFF2B33D), Color(0xFF1FA67A), Color(0xFF2F7BF6), Color(0xFFF2546B))),
                    )
                    .clickable { onSelect(a) },
                contentAlignment = Alignment.Center,
            ) {
                if (on) Icon(Icons.Rounded.Check, accentName(a), tint = Color.White, modifier = Modifier.size(20.dp))
            }
        }
    }
    Text(accentName(selected), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private fun accentName(a: Accent) = when (a) {
    Accent.BLUE -> "Mavi"
    Accent.CORAL -> "Mercan"
    Accent.GREEN -> "Yeşil"
    Accent.ORANGE -> "Turuncu"
    Accent.AMBER -> "Kehribar"
    Accent.WALLPAPER -> "Duvar kâğıdından (telefonun renkleri)"
}
