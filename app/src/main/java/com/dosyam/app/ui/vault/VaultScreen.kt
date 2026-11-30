package com.dosyam.app.ui.vault

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import com.dosyam.app.core.i18n.plural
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
            confirmButton = { TextButton(onClick = vm::clearError) { Text(str(R.string.ok)) } },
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
    ScreenHeader(str(R.string.secret_vault), onBack)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LockHeader(
            str(R.string.vault_setup),
            str(R.string.vault_setup_text),
        )
        PinField(pin, str(R.string.vault_pin_hint, MIN_PIN), { pin = it })
        Spacer(Modifier.height(8.dp))
        PinField(repeat, str(R.string.repeat_pin), { repeat = it }) { vm.setUp(pin, repeat) }
        Spacer(Modifier.height(12.dp))
        Text(
            str(R.string.vault_pin_warning),
            style = MetaText.small, color = MaterialTheme.colorScheme.error,
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = { vm.setUp(pin, repeat) }, enabled = !s.busy, modifier = Modifier.fillMaxWidth()) {
            if (s.busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text(str(R.string.vault_setup))
        }
    }
}

@Composable
private fun Locked(s: VaultUiState, vm: VaultViewModel, onBack: () -> Unit) {
    var pin by rememberSaveable { mutableStateOf("") }
    // Parmak izi açıksa ekran açılınca kendiliğinden sorulur.
    LaunchedEffect(s.biometricEnabled) { if (s.biometricEnabled) vm.unlockWithBiometric() }
    ScreenHeader(str(R.string.secret_vault), onBack)
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LockHeader(str(R.string.vault_locked), str(R.string.vault_enter_pin))
        PinField(pin, "PIN", { pin = it }) { vm.unlock(pin); pin = "" }
        Spacer(Modifier.height(16.dp))
        Button(onClick = { vm.unlock(pin); pin = "" }, enabled = !s.busy && pin.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
            if (s.busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text(str(R.string.open))
        }
        if (s.biometricEnabled) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = vm::unlockWithBiometric, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Fingerprint, null)
                Spacer(Modifier.width(8.dp))
                Text(str(R.string.unlock_fingerprint))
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
        ScreenHeader(str(R.string.secret_vault), onBack, subtitle = plural(R.plurals.files_with_size, s.items.size, s.items.size, formatSize(s.items.sumOf { it.size }))) {
            IconButton(onClick = vm::lock) { Icon(Icons.Rounded.Lock, str(R.string.lock)) }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, str(R.string.more)) }
                DropdownMenu(menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(str(R.string.change_pin)) }, onClick = { menu = false; changingPin = true })
                    if (s.biometricAvailable) {
                        DropdownMenuItem(
                            text = { Text(if (s.biometricEnabled) str(R.string.bio_disable) else str(R.string.bio_enable_unlock)) },
                            onClick = { menu = false; vm.toggleBiometric() },
                        )
                    }
                }
            }
        }
    } else {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = vm::clearSelection) { Icon(Icons.Rounded.Close, str(R.string.close_selection)) }
            Text(str(R.string.selected_count, s.selection.size), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            IconButton(onClick = vm::selectAll) { Icon(Icons.Rounded.SelectAll, str(R.string.select_all)) }
            IconButton(onClick = vm::restoreSelected) { Icon(Icons.Rounded.Unarchive, str(R.string.move_out_of_vault)) }
            IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.Delete, str(R.string.delete_permanently)) }
        }
    }

    if (s.items.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text(
                str(R.string.vault_empty),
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
                                Icon(Icons.Rounded.Check, str(R.string.selected), Modifier.size(16.dp), tint = DosyamColors.onAccentFill)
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
            title = { Text(plural(R.plurals.vault_delete_title, s.selection.size, s.selection.size)) },
            text = { Text(str(R.string.vault_delete_text)) },
            confirmButton = { TextButton(onClick = { confirmDelete = false; vm.deleteSelected() }) { Text(str(R.string.delete), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(str(R.string.cancel_vazgec)) } },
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
        title = { Text(str(R.string.change_pin)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PinField(pin, str(R.string.new_pin), { pin = it })
                PinField(repeat, str(R.string.repeat_pin), { repeat = it })
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MetaText.small) }
            }
        },
        confirmButton = {
            TextButton(onClick = { vm.changePin(pin, repeat) { e -> if (e == null) onDismiss() else error = e } }) { Text(str(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(str(R.string.cancel_vazgec)) } },
    )
}

/** Gözat'tan str(R.string.move_to_vault): kasa kilitliyse önce PIN sorar. */
@Composable
fun MoveToVaultDialog(count: Int, setUp: Boolean, needsPin: Boolean, onPin: (String, (String?) -> Unit) -> Unit, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(str(R.string.move_to_vault)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    !setUp -> Text(str(R.string.vault_not_setup))
                    else -> {
                        Text(plural(R.plurals.vault_move_text, count, count))
                        if (needsPin) PinField(pin, str(R.string.vault_pin), { pin = it })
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
            }) { Text(str(R.string.move)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (setUp) str(R.string.cancel_vazgec) else str(R.string.ok)) } },
    )
}
