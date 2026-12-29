package com.hahuboard.ui.board

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.hahuboard.AppContainer
import com.hahuboard.audio.Sfx
import com.hahuboard.audio.Voice
import com.hahuboard.domain.chart.Fidel
import kotlinx.coroutines.flow.StateFlow

/** State of the Board screen: the letter last tapped and the text line being composed. */
class BoardViewModel(private val container: AppContainer, private val saved: SavedStateHandle) : ViewModel() {

    val text: StateFlow<String> = saved.getStateFlow(KEY_TEXT, "")

    /** Glyph of the last tapped letter, or empty. */
    val selected: StateFlow<String> = saved.getStateFlow(KEY_SELECTED, "")

    val reading = container.readAloud.state
    val systemVoiceAvailable = container.systemSpeech.available

    fun pick(letter: Fidel) {
        container.playLetter(letter.soundKey)
        saved[KEY_TEXT] = text.value + letter.glyph
        saved[KEY_SELECTED] = letter.glyph
    }

    fun setText(value: String) {
        saved[KEY_TEXT] = value
    }

    fun space() {
        container.playEffect(Sfx.TAP)
        saved[KEY_TEXT] = text.value + " "
    }

    fun backspace() {
        container.playEffect(Sfx.TAP)
        val current = text.value
        if (current.isNotEmpty()) saved[KEY_TEXT] = current.dropLast(1)
    }

    fun clear() {
        container.playEffect(Sfx.PAUSE)
        container.readAloud.stop()
        saved[KEY_TEXT] = ""
    }

    fun toggleRead(voice: Voice = Voice.RECORDED) {
        container.playEffect(Sfx.TAP)
        if (reading.value.playing) container.readAloud.stop() else container.readAloud.start(text.value, voice, 1f)
    }

    fun stopReading() = container.readAloud.stop()

    private companion object {
        const val KEY_TEXT = "text"
        const val KEY_SELECTED = "selected"
    }
}
