package com.hahuboard

import com.hahuboard.domain.chart.Fidel
import com.hahuboard.domain.chart.FidelChart
import com.hahuboard.domain.game.AnswerResult
import com.hahuboard.domain.game.ChoiceGenerator
import com.hahuboard.domain.game.Difficulty
import com.hahuboard.domain.game.GameConfig
import com.hahuboard.domain.game.GameEngine
import com.hahuboard.domain.game.GameListener
import com.hahuboard.domain.game.LetterPool
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GameEngineTest {

    private class Events : GameListener {
        var spawned = 0
        var cleared = 0
        var wrong = 0
        var landed = 0
        var levelUps = 0
        var gameOver = false
        override fun onSpawned(letter: GameEngine.Letter) { spawned++ }
        override fun onCleared(letter: GameEngine.Letter, points: Int) { cleared++ }
        override fun onWrongAnswer() { wrong++ }
        override fun onLanded(letter: Fidel, column: Int) { landed++ }
        override fun onLevelUp(level: Int) { levelUps++ }
        override fun onGameOver(score: Int) { gameOver = true }
    }

    private val config = GameConfig(columns = 4, rows = 8, pileLimit = 3, fallSpeed = 1.0, spawnInterval = 100.0, minSpawnInterval = 50.0)

    private fun engine(events: Events = Events(), seed: Int = 1) =
        GameEngine(config, LetterPool.FIRST_ORDER.letters, Random(seed), events)

    @Test
    fun `start spawns a letter and runs`() {
        val e = Events()
        val g = engine(e)
        g.start()
        assertEquals(GameEngine.Phase.RUNNING, g.phase)
        assertEquals(1, g.falling().size)
        assertEquals(1, e.spawned)
    }

    @Test
    fun `letters fall and land on the pile`() {
        val e = Events()
        val g = engine(e)
        g.start()
        repeat(100) { g.tick(0.1) }
        assertEquals(1, e.landed)
        assertEquals(1, g.highestPile())
        assertEquals(0, g.combo)
        assertEquals(1, g.missed)
    }

    @Test
    fun `right choice scores and clears with combo bonus`() {
        val g = engine()
        g.start()
        val key = g.target()!!.fidel.soundKey
        val r = g.answerChoice(key)
        assertTrue(r.isCorrect)
        assertEquals(10, r.points)
        assertEquals(10, g.score)
        assertEquals(1, g.combo)
        assertTrue(g.falling().isEmpty())
    }

    @Test
    fun `wrong choice resets combo and costs no points`() {
        val g = engine()
        g.start()
        g.answerChoice(g.target()!!.fidel.soundKey)
        g.tick(100.0) // clamped to one step; nothing lands yet
        g.start()
        val wrongKey = LetterPool.FIRST_ORDER.letters.first { it.soundKey != g.target()!!.fidel.soundKey }.soundKey
        val before = g.score
        val r = g.answerChoice(wrongKey)
        assertEquals(AnswerResult.Outcome.WRONG, r.outcome)
        assertEquals(before, g.score)
        assertEquals(0, g.combo)
        assertEquals(1, g.wrongAnswers)
    }

    @Test
    fun `typed answer clears the matching letter`() {
        val g = engine()
        g.start()
        val letter = g.target()!!.fidel
        val r = g.answerText("  " + com.hahuboard.domain.chart.Romanization.label(letter).uppercase() + " ")
        assertTrue(r.isCorrect)
        assertEquals(letter, r.letter)
    }

    @Test
    fun `blank typed answer is ignored`() {
        val g = engine()
        g.start()
        assertEquals(AnswerResult.Outcome.IGNORED, g.answerText("  ").outcome)
        assertEquals(AnswerResult.Outcome.IGNORED, g.answerText(null).outcome)
    }

    @Test
    fun `pile reaching the limit ends the game`() {
        val e = Events()
        val g = GameEngine(
            GameConfig(columns = 2, rows = 6, pileLimit = 2, fallSpeed = 2.0, spawnInterval = 0.5, minSpawnInterval = 0.5),
            LetterPool.FIRST_ORDER.letters, Random(3), e,
        )
        g.start()
        repeat(2000) { g.tick(0.1) }
        assertEquals(GameEngine.Phase.GAME_OVER, g.phase)
        assertTrue(e.gameOver)
        assertTrue(g.highestPile() >= 2)
    }

    @Test
    fun `pause stops time`() {
        val g = engine()
        g.start()
        g.pause()
        val y = g.falling().single().y
        g.tick(1.0)
        assertEquals(y, g.falling().single().y, 0.0)
        g.resume()
        g.tick(0.1)
        assertTrue(g.falling().single().y > y)
    }

    @Test
    fun `level rises every eight cleared letters`() {
        val e = Events()
        val g = GameEngine(config.copy(spawnInterval = 0.2, minSpawnInterval = 0.2, pileLimit = 6, rows = 12), LetterPool.WHOLE_CHART.letters, Random(5), e)
        g.start()
        var guard = 0
        while (g.cleared < 8 && guard++ < 500) {
            g.tick(0.2)
            g.target()?.let { g.answerChoice(it.fidel.soundKey) }
        }
        assertEquals(2, g.level)
        assertEquals(1, e.levelUps)
        assertTrue(g.fallSpeed() > config.fallSpeed)
    }

    @Test
    fun `choices contain the answer once and no duplicates`() {
        val random = Random(7)
        for (target in FidelChart.all()) {
            val choices = ChoiceGenerator.choices(target, LetterPool.WHOLE_CHART.letters, 4, random)
            assertEquals(4, choices.size)
            assertEquals(4, choices.toSet().size)
            assertTrue(target.soundKey in choices)
        }
    }

    @Test
    fun `difficulty presets are valid configs`() {
        Difficulty.entries.forEach { assertEquals(10, it.config().columns) }
    }
}
