package com.hahuboard.domain.chart

import java.util.Locale

/**
 * Latin transliteration of the letters, used for the game's answer options and for typed answers.
 *
 * Each sound key of the original recordings has one display [label] (for example `xe` is shown as
 * `she`, `ce` as `ch'e`). Typed answers are normalised (lower case, spaces and apostrophes
 * removed) and matched against both the display label and the raw recording key, so `she`, `xe`
 * and `SHE` are all accepted for ሸ. Apostrophes are deliberately ignored: `che` therefore matches
 * both ቸ and ጨ, since ejectives are hard to type and are not what a beginner is being tested on.
 */
object Romanization {
    private val ORDER_SUFFIX = listOf("e", "u", "i", "a", "ea", "", "o")
    private val ORDER_LABEL_SUFFIX = listOf("e", "u", "i", "a", "ie", "\u0259", "o")
    private val VOWEL_LABELS = listOf("a", "u", "i", "aa", "ie", "e", "o")
    private val IGNORED = Regex("[\\s'\u2019`\u02bc\u0259]")

    private val labelByKey = LinkedHashMap<String, String>()
    private val keysByAnswer = HashMap<String, MutableSet<String>>()

    init {
        for (f in FidelChart.all()) {
            labelByKey.getOrPut(f.soundKey) { buildLabel(f) }
        }
        for (f in FidelChart.all()) {
            register(f.soundKey, f.soundKey)
            register(labelOf(f.soundKey), f.soundKey)
            if (f.kind == FidelKind.REGULAR && f.order == 4) {
                val consonant = consonantOf(f)
                register(consonant + "ie", f.soundKey)
                register(consonant + "ee", f.soundKey)
            }
        }
    }

    private fun register(answer: String, soundKey: String) {
        val normalised = normalise(answer)
        if (normalised.isNotEmpty()) {
            keysByAnswer.getOrPut(normalised) { HashSet() }.add(soundKey)
        }
    }

    private fun consonantOf(f: Fidel): String {
        val suffix = ORDER_SUFFIX[f.order]
        return f.soundKey.substring(0, f.soundKey.length - suffix.length)
    }

    private fun friendlyConsonant(c: String): String = when (c) {
        "x" -> "sh"
        "gn" -> "ny"
        "c" -> "ch'"
        "tt" -> "t'"
        "pp" -> "p'"
        else -> c
    }

    private fun buildLabel(f: Fidel): String = when (f.kind) {
        FidelKind.VOWEL -> VOWEL_LABELS[f.order]
        FidelKind.LABIALISED -> friendlyConsonant(f.soundKey.dropLast(2)) + "wa"
        FidelKind.REGULAR -> friendlyConsonant(consonantOf(f)) + ORDER_LABEL_SUFFIX[f.order]
    }

    /** Display label of a recording key, e.g. `xe` gives `she`. */
    fun labelOf(soundKey: String): String =
        labelByKey[soundKey] ?: throw IllegalArgumentException("Unknown sound key: $soundKey")

    fun label(f: Fidel): String = labelOf(f.soundKey)

    /** Lower-cases and strips whitespace, apostrophes and the schwa mark from an answer. */
    fun normalise(answer: String?): String =
        answer?.lowercase(Locale.ROOT)?.replace(IGNORED, "") ?: ""

    /** All sound keys that a typed answer can mean; empty when it matches nothing. */
    fun resolve(answer: String?): Set<String> = keysByAnswer[normalise(answer)]?.toSet() ?: emptySet()

    /** True when the typed answer is an accepted transliteration of the letter. */
    fun matches(letter: Fidel, answer: String?): Boolean = letter.soundKey in resolve(answer)
}
