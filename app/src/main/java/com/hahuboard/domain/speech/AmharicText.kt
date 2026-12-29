package com.hahuboard.domain.speech

import com.hahuboard.domain.chart.FidelChart

/**
 * One step of a playback: a recorded syllable, or a silence.
 *
 * @property soundKey recording to play, or `null` for a pure pause
 * @property pauseMillis silence played after the syllable (or the whole pause), never negative
 */
data class Cue(val soundKey: String?, val pauseMillis: Int) {
    init {
        require(pauseMillis >= 0) { "pauseMillis must not be negative" }
    }

    fun withPause(millis: Int): Cue = Cue(soundKey, millis)

    companion object {
        fun syllable(soundKey: String): Cue = Cue(soundKey, 0)
        fun pause(millis: Int): Cue = Cue(null, millis)
    }
}

/**
 * Silence inserted while reading, in milliseconds.
 *
 * @property syllableGap between two syllables of the same word
 * @property wordPause at a space, `፡` or a comma-like mark
 * @property sentencePause at `።` and other sentence endings
 */
data class Pacing(val syllableGap: Int, val wordPause: Int, val sentencePause: Int) {
    init {
        require(syllableGap >= 0 && wordPause >= 0 && sentencePause >= 0) { "pauses must not be negative" }
    }

    companion object {
        val DEFAULT = Pacing(40, 280, 650)

        /** Scales all pauses; `1.0` is the default pace, larger is slower. */
        fun scaled(factor: Double): Pacing {
            require(factor >= 0 && !factor.isNaN()) { "factor must be >= 0" }
            return Pacing(
                Math.round(DEFAULT.syllableGap * factor).toInt(),
                Math.round(DEFAULT.wordPause * factor).toInt(),
                Math.round(DEFAULT.sentencePause * factor).toInt(),
            )
        }
    }
}

/**
 * Turns Amharic text into a sequence of recorded-syllable cues.
 *
 * Only letters present in the chart (and therefore recorded) can be spoken. Other characters are
 * reported through [Plan.skipped] so the UI can tell the user what was left out.
 */
object AmharicText {
    private const val WORD_MARKS = "\u1361\u1363\u1364\u1365,;:"
    private const val SENTENCE_MARKS = "\u1362\u1367\u1368.!?\n\r"

    /**
     * A reading plan.
     *
     * @property cues what to play
     * @property sourceIndex for each cue, the index in the source text it came from
     * @property skipped distinct characters that could not be spoken, in order of appearance
     */
    data class Plan(val cues: List<Cue>, val sourceIndex: List<Int>, val skipped: List<String>) {
        val isEmpty: Boolean get() = cues.isEmpty()
    }

    fun plan(text: String?, pacing: Pacing): Plan {
        val cues = ArrayList<Cue>()
        val index = ArrayList<Int>()
        val skipped = LinkedHashSet<String>()
        if (text == null) return Plan(cues, index, emptyList())
        for (i in text.indices) {
            val c = text[i]
            val letter = FidelChart.byGlyph(c)
            when {
                letter != null -> {
                    cues.add(Cue(letter.soundKey, pacing.syllableGap))
                    index.add(i)
                }
                SENTENCE_MARKS.indexOf(c) >= 0 -> addPause(cues, index, i, pacing.sentencePause)
                c.isWhitespace() || WORD_MARKS.indexOf(c) >= 0 -> addPause(cues, index, i, pacing.wordPause)
                else -> skipped.add(c.toString())
            }
        }
        return Plan(cues, index, skipped.toList())
    }

    /** Extends the previous pause instead of stacking several (e.g. `"።\n"` or a double space). */
    private fun addPause(cues: MutableList<Cue>, index: MutableList<Int>, at: Int, millis: Int) {
        if (cues.isEmpty()) return
        val last = cues.size - 1
        val previous = cues[last]
        if (previous.soundKey == null) {
            cues[last] = Cue.pause(maxOf(previous.pauseMillis, millis))
        } else {
            cues[last] = previous.withPause(0)
            cues.add(Cue.pause(millis))
            index.add(at)
        }
    }
}

/** Sample text for the reader screen; every letter in it has a recording. */
object SampleText {
    /** "አማርኛ መማር ደስ ይላል። ሰላም ለዓለም።" (Learning Amharic is fun. Hello, world.) */
    const val AMHARIC: String = "\u12A0\u121B\u122D\u129B \u1218\u121B\u122D \u12F0\u1235 \u12ED\u120B\u120D\u1362\n" +
        "\u1230\u120B\u121D \u1208\u12D3\u1208\u121D\u1362"
}
