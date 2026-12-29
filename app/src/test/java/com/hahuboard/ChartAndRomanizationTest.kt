package com.hahuboard

import com.hahuboard.domain.chart.FidelChart
import com.hahuboard.domain.chart.FidelKind
import com.hahuboard.domain.chart.Romanization
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChartAndRomanizationTest {

    @Test
    fun `chart has 238 letters with unique glyphs`() {
        assertEquals(2 * 17 * 7, FidelChart.all().size)
        assertEquals(238, FidelChart.all().map { it.glyph }.toSet().size)
    }

    @Test
    fun `every letter has a recording in the assets`() {
        val dir = File("src/main/assets/audio")
        assertTrue("audio folder missing: ${dir.absolutePath}", dir.isDirectory)
        val keys = FidelChart.all().map { it.soundKey }.toSet()
        assertEquals(203, keys.size)
        keys.forEach { assertTrue("missing $it.wav", File(dir, "$it.wav").isFile) }
    }

    @Test
    fun `letters that sound alike share a key`() {
        assertEquals("he", FidelChart.byGlyph("ሀ")!!.soundKey)
        assertEquals("he", FidelChart.byGlyph("ሐ")!!.soundKey)
        assertEquals("he", FidelChart.byGlyph("ኀ")!!.soundKey)
        assertTrue(FidelChart.byGlyph("ሠ")!!.soundsLike(FidelChart.byGlyph("ሰ")!!))
    }

    @Test
    fun `lookup by glyph and kinds`() {
        assertEquals(FidelKind.VOWEL, FidelChart.byGlyph("አ")!!.kind)
        assertEquals(FidelKind.LABIALISED, FidelChart.byGlyph("ሏ")!!.kind)
        assertEquals(FidelKind.REGULAR, FidelChart.byGlyph("ሀ")!!.kind)
        assertEquals(null, FidelChart.byGlyph("x"))
    }

    @Test
    fun `labels are friendly`() {
        assertEquals("she", Romanization.labelOf("xe"))
        assertEquals("ch'e", Romanization.labelOf("ce"))
        assertEquals("nyu", Romanization.labelOf("gnu"))
        assertEquals("lwa", Romanization.labelOf("lua"))
        assertEquals("aa", Romanization.labelOf("aa"))
    }

    @Test
    fun `typed answers ignore case spaces and apostrophes`() {
        val sha = FidelChart.byGlyph("ሸ")!!
        assertTrue(Romanization.matches(sha, "SHE"))
        assertTrue(Romanization.matches(sha, " xe "))
        assertTrue(Romanization.matches(FidelChart.byGlyph("ጨ")!!, "ch'e"))
        assertTrue(Romanization.matches(FidelChart.byGlyph("ቸ")!!, "che"))
        assertFalse(Romanization.matches(sha, "ke"))
        assertTrue(Romanization.resolve("zzz").isEmpty())
    }

    @Test
    fun `every label resolves back to its own key`() {
        FidelChart.all().forEach { f ->
            assertTrue("${f.glyph} ${Romanization.label(f)}", Romanization.matches(f, Romanization.label(f)))
        }
        assertNotNull(Romanization.labelOf("he"))
    }
}
