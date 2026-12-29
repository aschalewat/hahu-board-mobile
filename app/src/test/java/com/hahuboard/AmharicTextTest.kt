package com.hahuboard

import com.hahuboard.domain.speech.AmharicText
import com.hahuboard.domain.speech.Pacing
import com.hahuboard.domain.speech.SampleText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AmharicTextTest {

    @Test
    fun `letters become syllable cues in order`() {
        val plan = AmharicText.plan("ሀለ", Pacing.DEFAULT)
        assertEquals(listOf("he", "le"), plan.cues.map { it.soundKey })
        assertEquals(listOf(0, 1), plan.sourceIndex)
        assertTrue(plan.skipped.isEmpty())
    }

    @Test
    fun `spaces and sentence marks become single pauses`() {
        val plan = AmharicText.plan("ሀ ሀ።\nሀ", Pacing.DEFAULT)
        val keys = plan.cues.map { it.soundKey }
        assertEquals(listOf("he", null, "he", null, "he"), keys)
        assertEquals(Pacing.DEFAULT.wordPause, plan.cues[1].pauseMillis)
        // "።\n" extends the pause instead of stacking two
        assertEquals(Pacing.DEFAULT.sentencePause, plan.cues[3].pauseMillis)
    }

    @Test
    fun `unspeakable characters are reported once`() {
        val plan = AmharicText.plan("ሀ1ሀ1፩", Pacing.DEFAULT)
        assertEquals(listOf("1", "፩"), plan.skipped)
        assertEquals(2, plan.cues.size)
    }

    @Test
    fun `empty and null text give an empty plan`() {
        assertTrue(AmharicText.plan("", Pacing.DEFAULT).isEmpty)
        assertTrue(AmharicText.plan(null, Pacing.DEFAULT).isEmpty)
    }

    @Test
    fun `sample text is fully speakable`() {
        val plan = AmharicText.plan(SampleText.AMHARIC, Pacing.DEFAULT)
        assertTrue(plan.skipped.isEmpty())
        assertTrue(plan.cues.isNotEmpty())
    }

    @Test
    fun `pacing scales`() {
        assertEquals(Pacing.DEFAULT.wordPause * 2, Pacing.scaled(2.0).wordPause)
    }
}
