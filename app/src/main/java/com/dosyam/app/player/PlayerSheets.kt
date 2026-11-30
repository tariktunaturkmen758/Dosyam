package com.dosyam.app.player

import com.dosyam.app.R
import com.dosyam.app.core.i18n.str
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

enum class PlayerSheet { SPEED, SUBTITLES }

/** Hız menüsü ya da altyazı/ses menüsü. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerSheetContent(sheet: PlayerSheet, ui: PlayerUi, vm: PlayerViewModel, subtitleScale: Float, onScale: (Float) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).navigationBarsPadding().padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            when (sheet) {
                PlayerSheet.SPEED -> {
                    Title(str(R.string.playback_speed))
                    SPEEDS.forEach { sp ->
                        Choice("${if (sp % 1f == 0f) sp.toInt() else sp}×", selected = ui.speed == sp) { vm.setSpeed(sp); onDismiss() }
                    }
                }
                PlayerSheet.SUBTITLES -> {
                    Title(str(R.string.subtitles))
                    Choice(str(R.string.off), selected = ui.subtitlesOff) { vm.setSubtitlesOff(true) }
                    ui.textTracks.forEach { t -> Choice(t.label, selected = !ui.subtitlesOff && t.selected) { vm.selectTrack(t) } }
                    if (ui.textTracks.isEmpty()) Note(str(R.string.no_subtitles))
                    if (ui.otherSubtitleFiles.isNotEmpty()) {
                        Title(str(R.string.folder_subtitles))
                        ui.otherSubtitleFiles.forEach { f -> Choice(f.name, selected = false) { vm.addSubtitle(f); onDismiss() } }
                    }
                    Title(str(R.string.subtitle_size))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0.8f to str(R.string.size_small), 1f to str(R.string.size_normal), 1.3f to str(R.string.size_large), 1.6f to str(R.string.size_xlarge)).forEach { (v, l) ->
                            FilterChip(selected = subtitleScale == v, onClick = { onScale(v) }, label = { Text(l) })
                        }
                    }
                    if (ui.audioTracks.size > 1) {
                        Title(str(R.string.audio_track))
                        ui.audioTracks.forEach { t -> Choice(t.label, selected = t.selected) { vm.selectTrack(t) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun Title(text: String) =
    Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))

@Composable
private fun Note(text: String) = Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = onClick)
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}
