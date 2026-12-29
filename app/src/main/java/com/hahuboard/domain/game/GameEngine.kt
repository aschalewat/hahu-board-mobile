package com.hahuboard.domain.game

import com.hahuboard.domain.chart.Fidel
import com.hahuboard.domain.chart.Romanization
import kotlin.math.min
import kotlin.math.pow
import kotlin.random.Random

/** Notifications from the engine; all are called on the thread that calls the engine. */
interface GameListener {
    fun onSpawned(letter: GameEngine.Letter) {}

    /** A correct answer removed [letter], which was at its last position when cleared. */
    fun onCleared(letter: GameEngine.Letter, points: Int) {}

    fun onWrongAnswer() {}

    /** A letter reached the pile. */
    fun onLanded(letter: Fidel, column: Int) {}

    fun onLevelUp(level: Int) {}

    fun onGameOver(score: Int) {}
}

/**
 * The rules of the letter-catching game, free of any user-interface code so it can be tested
 * deterministically: the caller supplies time through [tick] and randomness through the [Random].
 *
 * Letters fall from the top of a field of `columns x rows` cells. The player answers with the
 * sound of a letter; a correct answer scores and removes it. A letter that reaches the bottom (or
 * the pile below it) stays there. When any column of the pile reaches [GameConfig.pileLimit]
 * letters, the game is over.
 */
class GameEngine(
    val config: GameConfig,
    pool: List<Fidel>,
    private val random: Random,
    private val listener: GameListener,
) {
    enum class Phase { READY, RUNNING, PAUSED, GAME_OVER }

    /** A letter in flight. [y] is the top edge in rows, 0 at the top of the field. */
    class Letter internal constructor(val id: Int, val fidel: Fidel, val column: Int) {
        var y: Double = 0.0
            internal set
    }

    private val pool: List<Fidel> = pool.toList()
    private val falling = ArrayList<Letter>()
    private val pile: List<MutableList<Fidel>> = List(config.columns) { ArrayList() }
    private var sinceSpawn = 0.0
    private var nextId = 0
    private var lastSpawned: Fidel? = null

    var phase: Phase = Phase.READY
        private set
    var score = 0
        private set
    var level = 1
        private set
    var combo = 0
        private set
    var bestCombo = 0
        private set
    var cleared = 0
        private set
    var missed = 0
        private set
    var wrongAnswers = 0
        private set

    init {
        require(pool.size >= 2) { "the letter pool needs at least two letters" }
    }

    // ---- lifecycle -------------------------------------------------------------------------

    /** Starts a fresh game; the first letter appears immediately. */
    fun start() {
        falling.clear()
        pile.forEach { it.clear() }
        score = 0
        level = 1
        combo = 0
        bestCombo = 0
        cleared = 0
        missed = 0
        wrongAnswers = 0
        lastSpawned = null
        phase = Phase.RUNNING
        spawn()
        sinceSpawn = 0.0
    }

    fun pause() {
        if (phase == Phase.RUNNING) phase = Phase.PAUSED
    }

    fun resume() {
        if (phase == Phase.PAUSED) phase = Phase.RUNNING
    }

    // ---- time ------------------------------------------------------------------------------

    /** Advances the game; ignored unless running. Steps longer than 0.25 s are clamped. */
    fun tick(seconds: Double) {
        if (phase != Phase.RUNNING || seconds <= 0) return
        val dt = min(seconds, MAX_STEP_SECONDS)
        sinceSpawn += dt
        val interval = spawnInterval()
        while (sinceSpawn >= interval) {
            sinceSpawn -= interval
            spawn()
        }
        val step = fallSpeed() * dt
        falling.sortByDescending { it.y }
        val it = falling.iterator()
        while (it.hasNext() && phase == Phase.RUNNING) {
            val letter = it.next()
            letter.y += step
            val column = pile[letter.column]
            val floor = config.rows - 1 - column.size
            if (letter.y >= floor) {
                it.remove()
                column.add(letter.fidel)
                missed++
                combo = 0
                listener.onLanded(letter.fidel, letter.column)
                if (column.size >= config.pileLimit) {
                    phase = Phase.GAME_OVER
                    listener.onGameOver(score)
                }
            }
        }
    }

    private fun spawn() {
        val fidel = pickLetter()
        val column = pickColumn()
        val letter = Letter(nextId++, fidel, column)
        falling.add(letter)
        lastSpawned = fidel
        listener.onSpawned(letter)
    }

    private fun pickLetter(): Fidel {
        var pick = pool[random.nextInt(pool.size)]
        var attempt = 0
        while (attempt < 12 && isRecentOrFalling(pick)) {
            pick = pool[random.nextInt(pool.size)]
            attempt++
        }
        return pick
    }

    private fun isRecentOrFalling(candidate: Fidel): Boolean {
        if (lastSpawned?.soundsLike(candidate) == true) return true
        return falling.any { it.fidel.soundsLike(candidate) }
    }

    private fun pickColumn(): Int {
        var column = random.nextInt(config.columns)
        var attempt = 0
        while (attempt < 12 && crowded(column)) {
            column = random.nextInt(config.columns)
            attempt++
        }
        return column
    }

    private fun crowded(column: Int): Boolean =
        falling.any { it.column == column && it.y < SPAWN_CLEARANCE_ROWS }

    // ---- answers ---------------------------------------------------------------------------

    /**
     * The letter the multiple-choice answers refer to: the one closest to the pile, because it is
     * the most urgent. `null` when nothing is falling.
     */
    fun target(): Letter? = falling.maxByOrNull { it.y }

    /** Multiple choice: the chosen sound key is checked against the target letter. */
    fun answerChoice(soundKey: String?): AnswerResult {
        val target = target()
        if (phase != Phase.RUNNING || target == null || soundKey == null) return AnswerResult.IGNORED
        return if (target.fidel.soundKey == soundKey) clear(target) else wrong()
    }

    /**
     * Typed answer: clears the lowest falling letter that the text is an accepted transliteration
     * for. See [Romanization] for what is accepted.
     */
    fun answerText(text: String?): AnswerResult {
        if (phase != Phase.RUNNING || text.isNullOrBlank()) return AnswerResult.IGNORED
        val keys = Romanization.resolve(text)
        val hit = falling.filter { it.fidel.soundKey in keys }.maxByOrNull { it.y }
        return if (hit == null) wrong() else clear(hit)
    }

    private fun clear(letter: Letter): AnswerResult {
        falling.remove(letter)
        val points = BASE_POINTS + COMBO_BONUS * min(combo, COMBO_CAP)
        score += points
        combo++
        bestCombo = maxOf(bestCombo, combo)
        cleared++
        listener.onCleared(letter, points)
        val newLevel = 1 + cleared / LETTERS_PER_LEVEL
        if (newLevel > level) {
            level = newLevel
            listener.onLevelUp(level)
        }
        return AnswerResult(AnswerResult.Outcome.CORRECT, letter.fidel, points)
    }

    private fun wrong(): AnswerResult {
        combo = 0
        wrongAnswers++
        listener.onWrongAnswer()
        return AnswerResult.WRONG
    }

    // ---- derived speed ---------------------------------------------------------------------

    fun fallSpeed(): Double =
        min(config.fallSpeed * 3, config.fallSpeed * (1 + SPEED_GROWTH * (level - 1)))

    fun spawnInterval(): Double =
        maxOf(config.minSpawnInterval, config.spawnInterval * SPAWN_SHRINK.pow(level - 1))

    // ---- state for display and tests ---------------------------------------------------------

    fun falling(): List<Letter> = falling.toList()

    /** Fallen letters of one column, bottom first. */
    fun pileColumn(column: Int): List<Fidel> = pile[column].toList()

    fun pileHeight(column: Int): Int = pile[column].size

    /** Height of the tallest column, the number the game-over rule looks at. */
    fun highestPile(): Int = pile.maxOfOrNull { it.size } ?: 0

    private companion object {
        const val MAX_STEP_SECONDS = 0.25
        const val LETTERS_PER_LEVEL = 8
        const val BASE_POINTS = 10
        const val COMBO_BONUS = 2
        const val COMBO_CAP = 10
        const val SPEED_GROWTH = 0.10
        const val SPAWN_SHRINK = 0.93
        const val SPAWN_CLEARANCE_ROWS = 3
    }
}
