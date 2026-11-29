package com.dosyam.app.ui.vault

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dosyam.app.core.util.formatSize
import com.dosyam.app.core.vault.VaultItem
import com.dosyam.app.ui.files.KindIcon
import com.dosyam.app.ui.nav.bottomContentPadding
import com.dosyam.app.ui.theme.DosyamColors
import com.dosyam.app.ui.theme.MetaText
import com.dosyam.app.ui.theme.ScreenHeader
import java.io.File

@Composable
fun VaultScreen(vm: VaultViewModel, onBack: () -> Unit, openFile: (VaultItem, File) -> Unit) {
    val s by vm.state.collectAsState()
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        when (s.phase) {
            VaultPhase.SETUP -> SetUp(s, vm, onBack)
            VaultPhase.LOCKED -> Locked(s, vm, onBack)
            VaultPhase.OPEN -> Open(s, vm, onBack, openFile)
        }
    }
    s.error?.let { msg ->
        AlertDialog(
            onDismissRequest = vm::clearError,
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = vm::clearError) { Text("Tamam") } },
        )
    }
}

@Composable
private fun PinField(value: String, label: String, onChange: (String) -> Unit, onDone: (() -> Unit)? = null) {
    OutlinedTextField(
        value, onChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = if (onDone != null) ImeAction.Done else ImeAction.Next),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { onDone?.invoke() }),
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun LockHeader(title: String, text: String) {
    Icon(Icons.Rounded.Lock, null, Modifier.size(56.dp), tint = DosyamColors.accentFill)
    Spacer(Modifier.height(12.dp))
    Text(title, style = MaterialTheme.typography.headlineSmall)
    Spacer(Modifier.height(6.dp))
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    Spacer(Modifier.height(20.dp))
}

@Composable
private fun SetUp(s: VaultUiState, vm: VaultViewModel, onBack: () -> Unit) {
    var pin by rememberSaveable { mutableStateOf("") }
    var repeat by rememberSaveable { mutableStateOf("") }
    ScreenHeader("Gizli kasa", onBack)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LockHeader(
            "Kasayı kur",
            "Kasaya taşıdığın dosyalar şifrelenir; galeride ve başka uygulamalarda görünmez. Bilgisayara bağlansan da açılamaz.",
        )
        PinField(pin, "PIN ya da parola (en az $MIN_PIN karakter)", { pin = it })
        Spacer(Modifier.height(8.dp))
        PinField(repeat, "Tekrar", { repeat = it }) { vm.setUp(pin, repeat) }
        Spacer(Modifier.height(12.dp))
        Text(
            "Önemli: PIN'i unutursan kasadaki dosyalar hiçbir şekilde geri getirilemez. Daha güvenli olması için 6 haneden uzun bir parola seç.",
            style = MetaText.small, color = MaterialTheme.colorScheme.error,
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = { vm.setUp(pin, repeat) }, enabled = !s.busy, modifier = Modifier.fillMaxWidth()) {
            if (s.busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text("Kasayı kur")
        }
    }
}

@Composable
private fun Locked(s: VaultUiState, vm: VaultViewModel, onBack: () -> Unit) {
    var pin by rememberSaveable { mutableStateOf("") }
    // Parmak izi açıksa ekran açılınca kendiliğinden sorulur.
    LaunchedEffect(s.biometricEnabled) { if (s.biometricEnabled) vm.unlockWithBiometric() }
    ScreenHeader("Gizli kasa", onBack)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LockHeader("Kasa kilitli", "Açmak için PIN'ini gir.")
        PinField(pin, "PIN", { pin = it }) { vm.unlock(pin); pin = "" }
        Spacer(Modifier.height(16.dp))
        Button(onClick = { vm.unlock(pin); pin = "" }, enabled = !s.busy && pin.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
            if (s.busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text("Aç")
        }
        if (s.biometricEnabled) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = vm::unlockWithBiometric, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Fingerprint, null)
                Spacer(Modifier.width(8.dp))
                Text("Parmak iziyle aç")
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Open(s: VaultUiState, vm: VaultViewModel, onBack: () -> Unit, openFile: (VaultItem, File) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var changingPin by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    BackHandler(s.selection.isNotEmpty()) { vm.clearSelection() }

    if (s.selection.isEmpty()) {
        ScreenHeader("Gizli kasa", onBack, subtitle = "${s.items.size} dosya, ${formatSize(s.items.sumOf { it.size })}") {
            IconButton(onClick = vm::lock) { Icon(Icons.Rounded.Lock, "Kilitle") }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "Diğer") }
                DropdownMenu(menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("PIN'i değiştir") }, onClick = { menu = false; changingPin = true })
                    if (s.biometricAvailable) {
                        DropdownMenuItem(
                            text = { Text(if (s.biometricEnabled) "Parmak izini kapat" else "Parmak iziyle açmayı etkinleştir") },
                            onClick = { menu = false; vm.toggleBiometric() },
                        )
                    }
                }
            }
        }
    } else {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = vm::clearSelection) { Icon(Icons.Rounded.Close, "Seçimi kapat") }
            Text("${s.selection.size} seçili", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = vm::selectAll) { Icon(Icons.Rounded.SelectAll, "Hepsini seç") }
            IconButton(onClick = vm::restoreSelected) { Icon(Icons.Rounded.Unarchive, "Kasadan çıkar") }
            IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.Delete, "Kalıcı olarak sil") }
        }
    }

    if (s.items.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text(
                "Kasa boş.\n\nDosya eklemek için Gözat'ta dosyaları seç, sonra ⋮ → Kasaya taşı.",
                textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge,
            )
        }
    } else {
        LazyVerticalGrid(
            GridCells.Adaptive(108.dp),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = bottomContentPadding()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(s.items, key = { it.id }) { item ->
                val selected = item.id in s.selection
                Column(
                    Modifier.clip(RoundedCornerShape(12.dp)).combinedClickable(
                        onClick = { if (s.selection.isNotEmpty()) vm.toggle(item) else vm.open(item) { openFile(item, it) } },
                        onLongClick = { vm.toggle(item) },
                    ),
                ) {
                    Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                        val thumb by produceState<ImageBitmap?>(null, item.id) { value = vm.thumbnail(item) }
                        val t = thumb
                        if (t != null) Image(t, item.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        else KindIcon(item.kind, Modifier.size(40.dp))
                        if (selected) {
                            Box(Modifier.fillMaxSize().background(DosyamColors.accentFill.copy(alpha = 0.25f)))
                            Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp).background(DosyamColors.accentFill, RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Check, "Seçili", Modifier.size(16.dp), tint = DosyamColors.onAccentFill)
                            }
                        }
                    }
                    Text(item.name, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.MiddleEllipsis, modifier = Modifier.padding(top = 4.dp, start = 2.dp))
                    Text(formatSize(item.size), style = MetaText.small, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 2.dp))
                }
            }
        }
    }
    if (s.busy) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("${s.selection.size} dosya kalıcı olarak silinsin mi?") },
            text = { Text("Kasadan silinen dosyalar Çöp kutusuna gitmez ve geri getirilemez. Dosyayı saklamak istiyorsan önce \"Kasadan çıkar\"ı kullan.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; vm.deleteSelected() }) { Text("Sil", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Vazgeç") } },
        )
    }
    if (changingPin) ChangePinDialog(vm) { changingPin = false }
}

@Composable
private fun ChangePinDialog(vm: VaultViewModel, onDismiss: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("PIN'i değiştir") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PinField(pin, "Yeni PIN", { pin = it })
                PinField(repeat, "Tekrar", { repeat = it })
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MetaText.small) }
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.changePin(pin, repeat) { e -> if (e == null) onDismiss() else error = e } }) { Text("Kaydet") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
}

/** Gözat'tan "Kasaya taşı": kasa kilitliyse önce PIN sorar. */
@Composable
fun MoveToVaultDialog(count: Int, setUp: Boolean, needsPin: Boolean, onPin: (String, (String?) -> Unit) -> Unit, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kasaya taşı") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    !setUp -> Text("Henüz kasa kurulmamış. Ana sayfa → Gizli kasa'dan bir PIN belirleyip kasayı kur.")
                    else -> {
                        Text("$count öğe şifrelenip kasaya taşınacak; asıl yerlerinden silinecek.")
                        if (needsPin) PinField(pin, "Kasa PIN'i", { pin = it })
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MetaText.small) }
            }
        },
        confirmButton = {
            if (setUp) TextButton(enabled = !busy, onClick = {
                if (!needsPin) { onConfirm(); onDismiss() }
                else {
                    busy = true
                    onPin(pin) { e -> busy = false; if (e == null) { onConfirm(); onDismiss() } else error = e }
                }
            }) { Text("Taşı") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (setUp) "Vazgeç" else "Tamam") } },
    )
}
