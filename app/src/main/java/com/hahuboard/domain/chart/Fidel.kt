package com.hahuboard.domain.chart

/** How a letter relates to its sound key. */
enum class FidelKind {
    /** Consonant plus the vowel of its order, e.g. `he hu hi ha hea h ho`. */
    REGULAR,

    /** The vowel carriers አ and ዐ: the key is the bare vowel. */
    VOWEL,

    /** The seven labialised letters whose key is the consonant plus `ua`. */
    LABIALISED,
}

/**
 * One letter of the Ethiopic syllabary.
 *
 * @property glyph the character itself
 * @property soundKey name of the recorded syllable, lower case; letters that sound alike share it
 * @property block 0 for the left block of the chart, 1 for the right block
 * @property row consonant family, 0 to 16
 * @property order vowel order, 0 to 6 (first to seventh)
 * @property kind how the transliteration of this letter is built
 */
data class Fidel(
    val glyph: String,
    val soundKey: String,
    val block: Int,
    val row: Int,
    val order: Int,
    val kind: FidelKind,
) {
    /** True when both letters are pronounced the same, e.g. ሀ and ሐ. */
    fun soundsLike(other: Fidel): Boolean = soundKey == other.soundKey
}
