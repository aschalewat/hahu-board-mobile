package com.hahuboard.domain.game

import com.hahuboard.domain.chart.Fidel
import com.hahuboard.domain.chart.FidelChart

/**
 * Rules of one game.
 *
 * @property columns width of the field in letters
 * @property rows height of the field in letters
 * @property pileLimit the game ends when any column of fallen letters is this tall
 * @property fallSpeed rows per second at level 1
 * @property spawnInterval seconds between new letters at level 1
 * @property minSpawnInterval the shortest interval the levels may reach
 */
data class GameConfig(
    val columns: Int,
    val rows: Int,
    val pileLimit: Int,
    val fallSpeed: Double,
    val spawnInterval: Double,
    val minSpawnInterval: Double,
) {
    init {
        require(columns >= 2 && rows >= 4) { "field too small" }
        require(pileLimit in 1 until rows) { "pileLimit must be between 1 and rows - 1" }
        require(fallSpeed > 0 && spawnInterval > 0 && minSpawnInterval > 0 && minSpawnInterval <= spawnInterval) {
            "invalid speed settings"
        }
    }
}

/** Speed presets. Speeds are in field rows per second, intervals in seconds. */
enum class Difficulty(
    val title: String,
    private val fallSpeed: Double,
    private val spawnInterval: Double,
    private val minSpawnInterval: Double,
    val pileLimit: Int,
) {
    RELAXED("Relaxed", 0.45, 3.4, 2.0, 6),
    NORMAL("Normal", 0.65, 2.7, 1.5, 5),
    FAST("Fast", 0.95, 2.1, 1.1, 4);

    fun config(): GameConfig = GameConfig(10, 12, pileLimit, fallSpeed, spawnInterval, minSpawnInterval)
}

/** Which letters the game may drop; lets beginners start with the first order only. */
enum class LetterPool(val title: String, filter: (Fidel) -> Boolean) {
    FIRST_ORDER("First order only", { it.order == 0 }),
    FIRST_FOUR_ORDERS("First four orders", { it.order <= 3 }),
    LEFT_BLOCK("Left half of the chart", { it.block == 0 }),
    WHOLE_CHART("Whole chart", { true });

    val letters: List<Fidel> = FidelChart.all().filter(filter)
}

/** Outcome of an answer. */
data class AnswerResult(val outcome: Outcome, val letter: Fidel? = null, val points: Int = 0) {
    enum class Outcome { CORRECT, WRONG, IGNORED }

    val isCorrect: Boolean get() = outcome == Outcome.CORRECT

    companion object {
        val IGNORED = AnswerResult(Outcome.IGNORED)
        val WRONG = AnswerResult(Outcome.WRONG)
    }
}
