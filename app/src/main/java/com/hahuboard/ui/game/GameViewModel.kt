package com.hahuboard.ui.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hahuboard.AppContainer
import com.hahuboard.audio.Sfx
import com.hahuboard.domain.chart.Fidel
import com.hahuboard.domain.chart.Romanization
import com.hahuboard.domain.game.AnswerResult
import com.hahuboard.domain.game.ChoiceGenerator
import com.hahuboard.domain.game.Difficulty
import com.hahuboard.domain.game.GameEngine
import com.hahuboard.domain.game.GameListener
import com.hahuboard.domain.game.LetterPool
import kotlin.random.Random
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch

data class FallingUi(val id: Int, val glyph: String, val column: Int, val y: Float, val order: Int)
data class PileUi(val glyph: String, val order: Int)
data class ChoiceUi(val key: String, val label: String)

/** A floating "+12" that rises and fades where a letter was cleared. */
data class EffectUi(val id: Int, val text: String, val column: Int, val y: Float, val age: Float)

/** Result of the last answer, shown under the field for a moment. */
data class FeedbackUi(val id: Int, val correct: Boolean, val text: String)

enum class AnswerMode { CHOICES, TYPING }

data class GameUiState(
    val phase: GameEngine.Phase = GameEngine.Phase.READY,
    val columns: Int = 10,
    val rows: Int = 12,
    val pileLimit: Int = 5,
    val score: Int = 0,
    val level: Int = 1,
    val combo: Int = 0,
    val bestCombo: Int = 0,
    val cleared: Int = 0,
    val missed: Int = 0,
    val best: Int = 0,
    val newBest: Boolean = false,
    val falling: List<FallingUi> = emptyList(),
    val pile: List<List<PileUi>> = emptyList(),
    val highestPile: Int = 0,
    val targetId: Int = -1,
    val choices: List<ChoiceUi> = emptyList(),
    val effects: List<EffectUi> = emptyList(),
    val feedback: FeedbackUi? = null,
    val difficulty: Difficulty = Difficulty.NORMAL,
    val pool: LetterPool = LetterPool.FIRST_ORDER,
    val mode: AnswerMode = AnswerMode.CHOICES,
) {
    val running: Boolean get() = phase == GameEngine.Phase.RUNNING
}

/** Owns the game for the Letter Fall screen: runs the engine, plays the sounds, remembers best scores. */
@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModel(private val container: AppContainer) : ViewModel() {

    private val random = Random.Default
    private var difficulty = Difficulty.NORMAL
    private var pool = LetterPool.FIRST_ORDER
    private var mode = AnswerMode.CHOICES
    private var best = 0
    private var newBest = false
    private var effects = listOf<EffectUi>()
    private var nextEffectId = 0

    private val listener = object : GameListener {
        override fun onSpawned(letter: GameEngine.Letter) {}

        override fun onCleared(letter: GameEngine.Letter, points: Int) {
            container.playEffect(Sfx.CORRECT)
            if (container.settings.value.pronounceCleared) container.playLetter(letter.fidel.soundKey)
            effects = effects + EffectUi(nextEffectId++, "+$points", letter.column, letter.y.toFloat(), 0f)
        }

        override fun onWrongAnswer() = container.playEffect(Sfx.WRONG)

        override fun onLanded(letter: Fidel, column: Int) = container.playEffect(Sfx.LAND)

        override fun onLevelUp(level: Int) = container.playEffect(Sfx.LEVEL_UP)

        override fun onGameOver(score: Int) {
            container.playEffect(Sfx.GAME_OVER)
            if (score > best) newBest = true
            viewModelScope.launch { container.settingsRepository.recordScore(difficulty, pool, score) }
        }
    }

    private var engine: GameEngine = newEngine()
    private var feedback: FeedbackUi? = null
    private var feedbackAge = 0f
    private var choicesFor = -1
    private var choices = listOf<ChoiceUi>()

    private val _state = MutableStateFlow(snapshot())
    val state: StateFlow<GameUiState> = _state.asStateFlow()

    private val selection = MutableStateFlow(difficulty to pool)

    init {
        viewModelScope.launch {
            selection.flatMapLatest { (d, p) -> container.settingsRepository.bestScore(d, p) }.collect {
                best = it
                publish()
            }
        }
    }

    private fun newEngine() = GameEngine(difficulty.config(), pool.letters, random, listener)

    // ---- user actions -------------------------------------------------------------------

    fun selectDifficulty(value: Difficulty) {
        if (engine.phase == GameEngine.Phase.RUNNING || engine.phase == GameEngine.Phase.PAUSED) return
        container.playEffect(Sfx.TAP)
        difficulty = value
        reset()
    }

    fun selectPool(value: LetterPool) {
        if (engine.phase == GameEngine.Phase.RUNNING || engine.phase == GameEngine.Phase.PAUSED) return
        container.playEffect(Sfx.TAP)
        pool = value
        reset()
    }

    fun selectMode(value: AnswerMode) {
        container.playEffect(Sfx.TAP)
        mode = value
        publish()
    }

    private fun reset() {
        engine = newEngine()
        effects = emptyList()
        feedback = null
        newBest = false
        choicesFor = -1
        selection.value = difficulty to pool
        publish()
    }

    fun start() {
        container.playEffect(Sfx.START)
        engine = newEngine()
        effects = emptyList()
        feedback = null
        newBest = false
        choicesFor = -1
        engine.start()
        publish()
    }

    fun togglePause() {
        when (engine.phase) {
            GameEngine.Phase.RUNNING -> {
                container.playEffect(Sfx.PAUSE)
                engine.pause()
            }
            GameEngine.Phase.PAUSED -> {
                container.playEffect(Sfx.PAUSE)
                engine.resume()
            }
            else -> Unit
        }
        publish()
    }

    /** Called when the screen or the app goes to the background. */
    fun pauseIfRunning() {
        if (engine.phase == GameEngine.Phase.RUNNING) {
            engine.pause()
            publish()
        }
    }

    fun hear() {
        engine.target()?.let { container.playLetter(it.fidel.soundKey) }
    }

    fun answerChoice(key: String) {
        report(engine.answerChoice(key), Romanization.labelOf(key))
    }

    /** Returns true when the typed answer cleared a letter. */
    fun answerText(text: String): Boolean {
        val result = engine.answerText(text)
        report(result, text.trim())
        return result.isCorrect
    }

    private fun report(result: AnswerResult, said: String) {
        when (result.outcome) {
            AnswerResult.Outcome.CORRECT -> {
                val letter = result.letter!!
                feedback = FeedbackUi(nextEffectId++, true, "${letter.glyph} = ${Romanization.label(letter)}  +${result.points}")
            }
            AnswerResult.Outcome.WRONG -> feedback = FeedbackUi(nextEffectId++, false, "\u201C$said\u201D is not it \u2014 try again")
            AnswerResult.Outcome.IGNORED -> Unit
        }
        feedbackAge = 0f
        publish()
    }

    /** Advances the game by one frame. */
    fun tick(seconds: Double) {
        if (engine.phase != GameEngine.Phase.RUNNING) return
        engine.tick(seconds)
        val dt = seconds.toFloat().coerceAtMost(0.25f)
        effects = effects.map { it.copy(age = it.age + dt) }.filter { it.age < EFFECT_SECONDS }
        feedbackAge += dt
        if (feedbackAge > FEEDBACK_SECONDS) feedback = null
        publish()
    }

    // ---- state ------------------------------------------------------------------------

    private fun publish() {
        _state.value = snapshot()
    }

    private fun snapshot(): GameUiState {
        val target = engine.target()
        if ((target?.id ?: -1) != choicesFor) {
            choicesFor = target?.id ?: -1
            choices = target?.let { t ->
                ChoiceGenerator.choices(t.fidel, pool.letters, CHOICE_COUNT, random)
                    .map { ChoiceUi(it, Romanization.labelOf(it)) }
            } ?: emptyList()
        }
        val config = engine.config
        return GameUiState(
            phase = engine.phase,
            columns = config.columns,
            rows = config.rows,
            pileLimit = config.pileLimit,
            score = engine.score,
            level = engine.level,
            combo = engine.combo,
            bestCombo = engine.bestCombo,
            cleared = engine.cleared,
            missed = engine.missed,
            best = maxOf(best, if (engine.phase == GameEngine.Phase.GAME_OVER) engine.score else best),
            newBest = newBest,
            falling = engine.falling().map { FallingUi(it.id, it.fidel.glyph, it.column, it.y.toFloat(), it.fidel.order) },
            pile = (0 until config.columns).map { c -> engine.pileColumn(c).map { PileUi(it.glyph, it.order) } },
            highestPile = engine.highestPile(),
            targetId = choicesFor,
            choices = choices,
            effects = effects,
            feedback = feedback,
            difficulty = difficulty,
            pool = pool,
            mode = mode,
        )
    }

    private companion object {
        const val CHOICE_COUNT = 4
        const val EFFECT_SECONDS = 0.9f
        const val FEEDBACK_SECONDS = 1.6f
    }
}
