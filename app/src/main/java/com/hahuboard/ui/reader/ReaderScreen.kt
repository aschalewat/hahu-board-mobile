package com.hahuboard.ui.reader

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import com.hahuboard.AppContainer
import com.hahuboard.audio.Sfx
import com.hahuboard.audio.Voice
import com.hahuboard.domain.speech.SampleText
import com.hahuboard.ui.HighlightTransformation
import com.hahuboard.ui.Panel
import com.hahuboard.ui.appViewModel
import com.hahuboard.ui.theme.EthiopicFont
import com.hahuboard.ui.theme.HahuColors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class ReaderViewModel(private val container: AppContainer, private val saved: SavedStateHandle) : ViewModel() {
    val text: StateFlow<String> = saved.getStateFlow("text", "")
    val reading = container.readAloud.state
    val systemVoiceAvailable = container.systemSpeech.available

    private val _voice = MutableStateFlow(Voice.RECORDED)
    val voice = _voice.asStateFlow()

    /** Pace multiplier for the recorded voice pauses: 1 is normal, larger is slower. */
    val pace: StateFlow<Float> = saved.getStateFlow("pace", 1f)

    fun setText(value: String) {
        saved["text"] = value
    }

    fun setVoice(value: Voice) {
        container.playEffect(Sfx.TAP)
        _voice.value = value
    }

    fun setPace(value: Float) {
        saved["pace"] = value
    }

    fun sample() {
        container.playEffect(Sfx.TAP)
        setText(SampleText.AMHARIC)
    }

    fun toggle() {
        container.playEffect(Sfx.TAP)
        if (reading.value.playing) container.readAloud.stop()
        else container.readAloud.start(text.value, _voice.value, pace.value)
    }

    fun stop() = container.readAloud.stop()

    /** Reads a UTF-8 text file the user picked (at most 200 KB). */
    fun load(uri: Uri, resolver: android.content.ContentResolver) {
        val content = runCatching {
            resolver.openInputStream(uri)?.use { it.readBytes().take(MAX_BYTES).toByteArray().toString(Charsets.UTF_8) }
        }.getOrNull()
        if (content != null) setText(content)
    }

    private companion object {
        const val MAX_BYTES = 200_000
    }
}

/** Paste, type or open a text file and have it read aloud, highlighting the letter being spoken. */
@Composable
fun ReaderScreen() {
    val vm = appViewModel { c -> ReaderViewModel(c, createSavedStateHandle()) }
    val text by vm.text.collectAsStateWithLifecycle()
    val reading by vm.reading.collectAsStateWithLifecycle()
    val voice by vm.voice.collectAsStateWithLifecycle()
    val pace by vm.pace.collectAsStateWithLifecycle()
    val systemAvailable by vm.systemVoiceAvailable.collectAsStateWithLifecycle()
    val resolver = LocalContext.current.contentResolver
    DisposableEffect(Unit) { onDispose { vm.stop() } }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.load(uri, resolver)
    }

    val textField: @Composable (Modifier) -> Unit = { modifier ->
        OutlinedTextField(
            value = text,
            onValueChange = vm::setText,
            modifier = modifier,
            minLines = 6,
            textStyle = TextStyle(fontFamily = EthiopicFont, fontSize = 24.sp, lineHeight = 36.sp),
            placeholder = { Text("Paste or type Amharic text, or open a text file") },
            visualTransformation = HighlightTransformation(reading.index),
        )
    }
    val controls: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { picker.launch(arrayOf("text/*")) }) { Text("Open file\u2026") }
                OutlinedButton(onClick = vm::sample) { Text("Sample") }
                OutlinedButton(onClick = { vm.setText("") }) { Text("Clear") }
            }
            Text("Voice", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = voice == Voice.RECORDED, onClick = { vm.setVoice(Voice.RECORDED) }, label = { Text("Recorded syllables") })
                if (systemAvailable) {
                    FilterChip(selected = voice == Voice.SYSTEM, onClick = { vm.setVoice(Voice.SYSTEM) }, label = { Text("Phone\u2019s Amharic voice") })
                }
            }
            if (!systemAvailable) {
                Text(
                    "This phone has no Amharic text-to-speech voice installed, so only the recorded syllables are offered.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text("Speed: ${"%.1f".format(1f / pace)}\u00D7", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // The slider runs from slow (left) to fast (right); the pace multiplier is its inverse.
            Slider(
                value = 1f / pace,
                onValueChange = { vm.setPace(1f / it) },
                valueRange = 0.5f..2f,
            )
            Button(
                onClick = vm::toggle,
                modifier = Modifier.fillMaxWidth(),
                colors = if (reading.playing) ButtonDefaults.buttonColors(containerColor = HahuColors.Red) else ButtonDefaults.buttonColors(),
            ) { Text(if (reading.playing) "\u23F9 Stop" else "\u25B6 Read aloud") }
            reading.message?.let {
                Text(it, color = MaterialTheme.colorScheme.error)
            }
            if (reading.skipped.isNotEmpty() && voice == Voice.RECORDED) {
                Text(
                    "Not spoken (no recording): ${reading.skipped.joinToString(" ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 4.dp)) {
        if (maxWidth > maxHeight && maxWidth >= 560.dp || maxWidth >= 840.dp) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                textField(Modifier.weight(1f).fillMaxHeight())
                Panel(Modifier.width(340.dp).fillMaxHeight()) {
                    Column(Modifier.verticalScroll(rememberScrollState())) { controls() }
                }
            }
        } else {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                textField(Modifier.fillMaxWidth().padding(top = 4.dp).then(Modifier))
                Panel(Modifier.fillMaxWidth()) { controls() }
            }
        }
    }
}
