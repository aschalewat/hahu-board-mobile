package com.hahuboard.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hahuboard.audio.Sfx
import com.hahuboard.ui.Panel
import com.hahuboard.ui.rememberContainer
import kotlinx.coroutines.launch

/** Volume, mute, sound effects and the other preferences. The content is capped in width on tablets. */
@Composable
fun SettingsScreen() {
    val container = rememberContainer()
    val settings by container.settings.collectAsStateWithLifecycle()
    val systemVoice by container.systemSpeech.available.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val repo = container.settingsRepository

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(
        Modifier.widthIn(max = 640.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Panel(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Sound", style = MaterialTheme.typography.titleMedium)
                SettingRow("Mute everything", "Silences letters, effects and the reader", settings.muted) {
                    scope.launch { repo.setMuted(it) }
                }
                Text("Volume ${(settings.volume * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                Slider(
                    value = settings.volume,
                    onValueChange = { scope.launch { repo.setVolume(it) } },
                    onValueChangeFinished = { container.playEffect(Sfx.CORRECT) },
                    modifier = Modifier.semantics { contentDescription = "Volume" },
                )
                SettingRow("Sound effects", "Taps, correct and wrong answers, landings, levels", settings.effectsEnabled) {
                    scope.launch { repo.setEffectsEnabled(it) }
                }
                SettingRow("Pronounce letters I clear", "Plays the letter\u2019s recording after a right answer", settings.pronounceCleared) {
                    scope.launch { repo.setPronounceCleared(it) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { container.playEffect(Sfx.CORRECT) }) { Text("Test \u2713") }
                    OutlinedButton(onClick = { container.playEffect(Sfx.WRONG) }) { Text("Test \u2717") }
                    OutlinedButton(onClick = { container.playLetter("he") }) { Text("Test letter") }
                }
            }
        }
        Panel(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("About", style = MaterialTheme.typography.titleMedium)
                Text(
                    "HahuBoard is a tool for learning and using the Amharic (Ethiopic, fidel) script: the 238-letter chart, " +
                        "a read-aloud screen and the Letter Fall game. It is the Android version of the desktop HahuBoard 2.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "Letter recordings and chart: the original HahuBoard. Font: Abyssinica SIL \u00A9 SIL Global, " +
                        "SIL Open Font License 1.1.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    if (systemVoice) "This phone has an Amharic text-to-speech voice; it is offered on the Read aloud screen."
                    else "No Amharic text-to-speech voice found on this phone. Read aloud uses the recorded syllables.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Speech recognition is not included on purpose: Android has no offline Amharic recogniser, and the cloud ones " +
                        "would send your voice to a third party. Say the sound aloud yourself, then answer by tapping or typing.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    }
}

@Composable
private fun SettingRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
