package com.dosyam.app.ui.settings

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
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
    var draftTheme by remember(s.theme) { mutableStateOf(s.theme) }
    var draftAccent by remember(s.accent) { mutableStateOf(s.accent) }
    var draftIcon by remember(icon) { mutableStateOf(icon) }
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty() }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        com.dosyam.app.ui.theme.ScreenHeader(str(R.string.settings), onBack)
        LazyColumn(contentPadding = PaddingValues(bottom = bottomContentPadding())) {
            item {
                Section(str(R.string.language)) {
                    LanguagePicker()
                }
            }
            // Görünüm seçimleri önce taslak; "Kaydet" ile uygulanır. Simge, uygulamadan çıkınca değişir: açık olan
            // simge girişi kapatılınca Android o girişten açılmış ekranı da kapatır.
            item {
                Section(str(R.string.theme)) {
                    Choices(listOf(ThemeMode.DARK to str(R.string.theme_dark), ThemeMode.LIGHT to str(R.string.theme_light), ThemeMode.SYSTEM to str(R.string.theme_system)), draftTheme) { v ->
                        draftTheme = v
                    }
                }
            }
            item {
                Section(str(R.string.app_icon)) {
                    IconPicker(selected = draftIcon) { v ->
                        draftIcon = v
                        draftAccent = v.accent
                    }
                    Text(
                        str(R.string.app_icon_note),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item {
                Section(str(R.string.accent_color)) {
                    AccentPicker(draftAccent) { v -> draftAccent = v }
                }
            }
            item {
                val changed = draftTheme != s.theme || draftAccent != s.accent || draftIcon != icon
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End)) {
                    androidx.compose.material3.TextButton(enabled = changed, onClick = {
                        draftTheme = s.theme
                        draftAccent = s.accent
                        draftIcon = icon
                    }) { Text(str(R.string.cancel)) }
                    androidx.compose.material3.Button(shape = MaterialTheme.shapes.small, enabled = changed, onClick = {
                        if (draftIcon != icon) {
                            AppIcon.schedule(context, draftIcon)
                            icon = draftIcon
                            android.widget.Toast.makeText(context, str(R.string.icon_on_exit), android.widget.Toast.LENGTH_LONG).show()
                        }
                        val theme = draftTheme
                        val accent = draftAccent
                        update { it.copy(theme = theme, accent = accent) }
                    }) { Text(str(R.string.save)) }
                }
            }
            item {
                Section(str(R.string.default_view)) {
                    Choices(listOf(ViewMode.LIST to str(R.string.view_list), ViewMode.GRID to str(R.string.view_grid), ViewMode.GALLERY to str(R.string.view_gallery)), s.viewMode) { v ->
                        update { it.copy(viewMode = v) }
                    }
                }
            }
            item {
                Section(str(R.string.default_sort)) {
                    Choices(
                        listOf(SortField.NAME to str(R.string.sort_name), SortField.DATE to str(R.string.sort_date), SortField.SIZE to str(R.string.prop_size), SortField.TYPE to str(R.string.prop_type)),
                        s.sort.field,
                    ) { v -> update { it.copy(sort = it.sort.copy(field = v)) } }
                    Choices(listOf(true to str(R.string.sort_asc), false to str(R.string.sort_desc)), s.sort.ascending) { v ->
                        update { it.copy(sort = it.sort.copy(ascending = v)) }
                    }
                }
            }
            item {
                Section(str(R.string.files_section)) {
                    Toggle(str(R.string.show_hidden), str(R.string.show_hidden_note), s.showHidden) { v ->
                        update { it.copy(showHidden = v) }
                    }
                    Toggle(str(R.string.use_trash), str(R.string.use_trash_note), s.useTrash) { v ->
                        update { it.copy(useTrash = v) }
                    }
                }
            }
            item {
                Section(str(R.string.video_section)) {
                    Toggle(str(R.string.autoplay_next), str(R.string.autoplay_next_note), s.autoNext) { v ->
                        update { it.copy(autoNext = v) }
                    }
                }
            }
            item {
                Section(str(R.string.battery)) {
                    Column(
                        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable {
                            context.startActivity(
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }.padding(vertical = 8.dp),
                    ) {
                        Text(str(R.string.battery_unrestrict), style = MaterialTheme.typography.titleMedium)
                        Text(
                            str(R.string.battery_unrestrict_note),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            item {
                Section(str(R.string.about)) {
                    Text(str(R.string.about_text, version), style = MaterialTheme.typography.bodyMedium)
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

/** Uygulama dili: telefonun dili ya da listedeki dillerden biri; her dil kendi adıyla yazılır. */
@Composable
private fun LanguagePicker() {
    val context = LocalContext.current
    val activity = context as? android.app.Activity ?: return
    var open by remember { mutableStateOf(false) }
    val current = remember { com.dosyam.app.core.i18n.AppLanguage.current(context) }
    val options = listOf("" to str(R.string.language_system)) + com.dosyam.app.core.i18n.AppLanguage.options
    val label = options.firstOrNull { it.first == current }?.second
        ?: options.firstOrNull { current.startsWith(it.first) && it.first.isNotEmpty() }?.second ?: options.first().second
    Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { open = true }.padding(vertical = 8.dp)) {
        Text(label, style = MaterialTheme.typography.titleMedium)
        Text(str(R.string.language_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (open) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(str(R.string.language)) },
            text = {
                LazyColumn {
                    items(options) { (tag, name) ->
                        Row(
                            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable {
                                open = false
                                if (tag != current) com.dosyam.app.core.i18n.AppLanguage.set(activity, tag)
                            }.padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            androidx.compose.material3.RadioButton(selected = tag == current, onClick = null)
                            Text(name, Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { open = false }) { Text(str(R.string.cancel)) } },
        )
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
    AppIcon.NAVY -> str(R.string.icon_navy)
    AppIcon.SUNSET -> str(R.string.icon_sunset)
    AppIcon.FOREST -> str(R.string.icon_forest)
    AppIcon.NIGHT -> str(R.string.icon_night)
    AppIcon.LIGHT -> str(R.string.theme_light)
    AppIcon.AMBER -> str(R.string.icon_amber)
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
    Accent.BLUE -> str(R.string.accent_blue)
    Accent.CORAL -> str(R.string.accent_coral)
    Accent.GREEN -> str(R.string.accent_green)
    Accent.ORANGE -> str(R.string.accent_orange)
    Accent.AMBER -> str(R.string.accent_amber)
    Accent.WALLPAPER -> str(R.string.accent_wallpaper)
}
