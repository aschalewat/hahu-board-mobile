package com.hahuboard.speech

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The phone's own Amharic text-to-speech voice, if it has one.
 *
 * [available] becomes true only when the installed engine reports Amharic as supported, so the
 * Read aloud screen offers the voice only where it can work. (Google's speech engine provides
 * Amharic on many devices; it may need a voice download in system settings.)
 */
class SystemSpeech(context: Context) {

    private val _available = MutableStateFlow(false)
    val available: StateFlow<Boolean> = _available.asStateFlow()

    private var tts: TextToSpeech? = null
    private var onRange: ((Int) -> Unit)? = null
    private var onFinished: (() -> Unit)? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            val engine = tts
            if (status == TextToSpeech.SUCCESS && engine != null) {
                val supported = listOf(Locale.forLanguageTag("am-ET"), Locale.forLanguageTag("am")).firstOrNull {
                    val r = engine.isLanguageAvailable(it)
                    r == TextToSpeech.LANG_AVAILABLE || r == TextToSpeech.LANG_COUNTRY_AVAILABLE ||
                        r == TextToSpeech.LANG_COUNTRY_VAR_AVAILABLE
                }
                if (supported != null) {
                    engine.language = supported
                    engine.setOnUtteranceProgressListener(listener)
                    _available.value = true
                }
            }
        }
    }

    private val listener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {}
        override fun onDone(utteranceId: String?) {
            onFinished?.invoke()
        }

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) {
            onFinished?.invoke()
        }

        override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
            onRange?.invoke(start)
        }
    }

    /**
     * Speaks [text]. [rangeStart] is called with the character index being spoken (when the engine
     * reports it); [finished] when speech ends, fails or is stopped.
     */
    fun speak(text: String, rate: Float, volume: Float, rangeStart: (Int) -> Unit, finished: () -> Unit) {
        val engine = tts
        if (engine == null || !_available.value) {
            finished()
            return
        }
        onRange = rangeStart
        onFinished = finished
        engine.setSpeechRate(rate)
        val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, volume.coerceIn(0f, 1f)) }
        if (engine.speak(text, TextToSpeech.QUEUE_FLUSH, params, "hahuboard") != TextToSpeech.SUCCESS) {
            finished()
        }
    }

    fun stop() {
        onFinished = null
        onRange = null
        runCatching { tts?.stop() }
    }

    fun shutdown() {
        stop()
        runCatching { tts?.shutdown() }
        tts = null
    }
}
