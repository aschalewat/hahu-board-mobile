package com.hahuboard.audio

import com.hahuboard.domain.speech.AmharicText
import com.hahuboard.domain.speech.Pacing
import com.hahuboard.speech.SystemSpeech
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Which voice reads the text. */
enum class Voice { RECORDED, SYSTEM }

/** State of the reader: whether it is speaking, and where in the text. */
data class ReadState(
    val playing: Boolean = false,
    /** Index in the text of the letter being spoken, or -1. */
    val index: Int = -1,
    /** Characters that cannot be spoken with the recorded voice, for the last text read. */
    val skipped: List<String> = emptyList(),
    val message: String? = null,
)

/**
 * Reads text aloud with the recorded syllables (chained, with pauses) or the system voice.
 * Shared by the Board and the Read aloud screens.
 */
class ReadAloud(
    private val scope: CoroutineScope,
    private val player: SyllablePlayer,
    private val system: SystemSpeech,
    private val volume: () -> Float,
) {
    private val _state = MutableStateFlow(ReadState())
    val state: StateFlow<ReadState> = _state.asStateFlow()
    private var job: Job? = null

    /** [pace] 1.0 is the default speed; larger is slower for the recorded voice. */
    fun start(text: String, voice: Voice, pace: Float) {
        stop()
        if (text.isBlank()) {
            _state.value = ReadState(message = "Nothing to read yet.")
            return
        }
        when (voice) {
            Voice.RECORDED -> startRecorded(text, pace)
            Voice.SYSTEM -> startSystem(text, pace)
        }
    }

    private fun startRecorded(text: String, pace: Float) {
        val plan = AmharicText.plan(text, Pacing.scaled(pace.toDouble()))
        if (plan.isEmpty) {
            _state.value = ReadState(skipped = plan.skipped, message = "No letter in the text can be spoken.")
            return
        }
        _state.value = ReadState(playing = true, skipped = plan.skipped)
        job = scope.launch {
            try {
                for ((i, cue) in plan.cues.withIndex()) {
                    _state.value = _state.value.copy(index = plan.sourceIndex[i])
                    cue.soundKey?.let { player.play(it) }
                    if (cue.pauseMillis > 0) delay(cue.pauseMillis.toLong())
                }
            } finally {
                _state.value = _state.value.copy(playing = false, index = -1)
            }
        }
    }

    private fun startSystem(text: String, pace: Float) {
        _state.value = ReadState(playing = true)
        // A larger pace number means slower for the recorded voice; speech rate is the opposite.
        val rate = (1f / pace).coerceIn(0.4f, 2.5f)
        system.speak(
            text = text,
            rate = rate,
            volume = volume(),
            rangeStart = { _state.value = _state.value.copy(index = it) },
            finished = { _state.value = _state.value.copy(playing = false, index = -1) },
        )
    }

    fun stop() {
        job?.cancel()
        job = null
        system.stop()
        if (_state.value.playing) _state.value = _state.value.copy(playing = false, index = -1)
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null)
    }
}
