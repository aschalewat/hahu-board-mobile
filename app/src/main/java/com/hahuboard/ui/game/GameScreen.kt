package com.hahuboard.ui.game

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hahuboard.domain.game.Difficulty
import com.hahuboard.domain.game.GameEngine
import com.hahuboard.domain.game.LetterPool
import com.hahuboard.ui.Panel
import com.hahuboard.ui.appViewModel
import com.hahuboard.ui.theme.EthiopicFont
import com.hahuboard.ui.theme.HahuColors

/**
 * "Letter Fall": random letters fall from the top; the player gives the sound of the lowest letter
 * (multiple choice) or types the sound of any falling letter. Correct answers score and clear the
 * letter; missed letters pile up, and the game ends when a pile reaches the red line.
 *
 * The field is drawn at a fixed 10:12 shape and scaled to fit whatever space is left, so it is
 * fully visible on any screen: above the answer panel in portrait, beside it in landscape.
 */
@Composable
fun GameScreen() {
    val vm = appViewModel { c -> GameViewModel(c) }
    val state by vm.state.collectAsStateWithLifecycle()
    val view = LocalView.current

    // Time advances once per display frame, only while a game is running.
    LaunchedEffect(state.running) {
        if (state.running) {
            var last = androidx.compose.runtime.withFrameNanos { it }
            while (true) {
                val now = androidx.compose.runtime.withFrameNanos { it }
                vm.tick((now - last) / 1_000_000_000.0)
                last = now
            }
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { vm.pauseIfRunning() }
    DisposableEffect(Unit) { onDispose { vm.pauseIfRunning() } }
    DisposableEffect(state.running) {
        view.keepScreenOn = state.running
        onDispose { view.keepScreenOn = false }
    }

    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
        val landscape = maxWidth > maxHeight
        val sidePanelWidth = if (maxWidth < 800.dp) 300.dp else 340.dp
        if (landscape) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f).fillMaxHeight()) { FittedField(state, vm) }
                Column(
                    Modifier.width(sidePanelWidth).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Stats(state, compact = false)
                    ControlPanel(state, vm)
                }
            }
        } else {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Stats(state, compact = true)
                Box(Modifier.weight(1f).fillMaxWidth()) { FittedField(state, vm) }
                Column(Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState())) {
                    ControlPanel(state, vm)
                }
            }
        }
    }
}

// ---- field ----------------------------------------------------------------------------------

@Composable
private fun FittedField(state: GameUiState, vm: GameViewModel) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val ratio = state.columns.toFloat() / state.rows
        val width: Dp = minOf(maxWidth, maxHeight * ratio)
        Box(Modifier.size(width, width / ratio), contentAlignment = Alignment.Center) {
            GameField(state)
            FieldOverlay(state, vm)
        }
    }
}

@Composable
private fun GameField(state: GameUiState) {
    val measurer = rememberTextMeasurer()
    val surface = MaterialTheme.colorScheme.surface
    val outline = MaterialTheme.colorScheme.outline
    val description = remember(state.targetId, state.falling.size, state.highestPile) {
        "Game field. ${state.falling.size} letters falling, tallest pile ${state.highestPile} of ${state.pileLimit}."
    }
    Canvas(Modifier.fillMaxSize().semantics { contentDescription = description }) {
        val cell = size.width / state.columns
        drawRoundRect(surface, size = size, cornerRadius = CornerRadius(cell * 0.3f))
        // Faint column guides.
        for (c in 1 until state.columns) {
            drawLine(outline.copy(alpha = 0.35f), Offset(c * cell, 0f), Offset(c * cell, size.height), strokeWidth = 1f)
        }
        // Danger zone: the game ends when a pile reaches the red line.
        val lineY = (state.rows - state.pileLimit) * cell
        drawRect(HahuColors.Red.copy(alpha = 0.08f), Offset(0f, lineY), Size(size.width, size.height - lineY))
        drawLine(
            HahuColors.Red, Offset(0f, lineY), Offset(size.width, lineY), strokeWidth = cell * 0.05f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(cell * 0.3f, cell * 0.2f)),
        )
        // Fallen letters stack from the bottom.
        state.pile.forEachIndexed { column, letters ->
            letters.forEachIndexed { index, letter ->
                drawLetter(measurer, letter.glyph, letter.order, column * cell, (state.rows - 1 - index) * cell, cell, dim = true, target = false)
            }
        }
        // Falling letters; the lowest one is the one multiple choice refers to.
        state.falling.forEach { letter ->
            drawLetter(measurer, letter.glyph, letter.order, letter.column * cell, letter.y * cell, cell, dim = false, target = letter.id == state.targetId)
        }
        // "+points" effects.
        state.effects.forEach { e ->
            val alpha = (1f - e.age / 0.9f).coerceIn(0f, 1f)
            val layout = measurer.measure(e.text, TextStyle(color = HahuColors.Green.copy(alpha = alpha), fontSize = (cell * 0.4f).toSp(), fontWeight = FontWeight.Bold))
            drawText(layout, topLeft = Offset((e.column + 0.5f) * cell - layout.size.width / 2f, (e.y - e.age * 1.5f) * cell))
        }
    }
}

private fun DrawScope.drawLetter(
    measurer: TextMeasurer,
    glyph: String,
    order: Int,
    x: Float,
    y: Float,
    cell: Float,
    dim: Boolean,
    target: Boolean,
) {
    val colour = HahuColors.order(order)
    val inset = cell * 0.06f
    val topLeft = Offset(x + inset, y + inset)
    val box = Size(cell - 2 * inset, cell - 2 * inset)
    val radius = CornerRadius(cell * 0.2f)
    drawRoundRect(colour.copy(alpha = if (dim) 0.12f else 0.25f), topLeft, box, radius)
    drawRoundRect(
        if (target) HahuColors.Yellow else colour.copy(alpha = if (dim) 0.35f else 0.8f),
        topLeft, box, radius, style = Stroke(width = if (target) cell * 0.07f else cell * 0.03f),
    )
    val layout = measurer.measure(
        glyph,
        TextStyle(
            color = if (dim) HahuColors.TextDim else HahuColors.Text,
            fontFamily = EthiopicFont,
            fontSize = (cell * 0.55f).toSp(),
        ),
    )
    drawText(layout, topLeft = Offset(x + (cell - layout.size.width) / 2f, y + (cell - layout.size.height) / 2f))
}

@Composable
private fun FieldOverlay(state: GameUiState, vm: GameViewModel) {
    val title: String
    val body: String
    when (state.phase) {
        GameEngine.Phase.READY -> {
            title = "Letter Fall"
            body = "Letters fall from the top.\nSay the sound of the lowest one, then pick or type it.\nMissed letters pile up \u2014 if a pile reaches the red line, the game is over."
        }
        GameEngine.Phase.PAUSED -> {
            title = "Paused"
            body = "Tap Resume to carry on."
        }
        GameEngine.Phase.GAME_OVER -> {
            title = "Game over"
            body = "Score ${state.score}  \u00B7  level ${state.level}\n" +
                "${state.cleared} cleared, best streak ${state.bestCombo}\n" +
                if (state.newBest) "New best score!" else "Best: ${state.best}"
        }
        GameEngine.Phase.RUNNING -> return
    }
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.72f), RoundedCornerShape(16.dp)).padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = HahuColors.Yellow)
            Text(body, textAlign = TextAlign.Center, color = HahuColors.Text, fontSize = 14.sp, lineHeight = 20.sp)
            if (state.phase == GameEngine.Phase.PAUSED) {
                Button(onClick = vm::togglePause) { Text("Resume") }
            }
        }
    }
}

// ---- stats and controls -----------------------------------------------------------------------

@Composable
private fun Stats(state: GameUiState, compact: Boolean) {
    Panel(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                Stat("SCORE", state.score.toString(), big = true)
                Stat("LEVEL", state.level.toString())
                Stat("STREAK", state.combo.toString())
                Stat("BEST", state.best.toString())
                if (!compact) Stat("CLEARED", state.cleared.toString())
            }
            val fraction = (state.highestPile.toFloat() / state.pileLimit).coerceIn(0f, 1f)
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Pile ${state.highestPile} of ${state.pileLimit}" },
                color = if (fraction >= 0.8f) HahuColors.Red else if (fraction >= 0.5f) HahuColors.Yellow else HahuColors.Green,
            )
        }
    }
}

@Composable
private fun Stat(label: String, value: String, big: Boolean = false) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = if (big) 26.sp else 18.sp, fontWeight = FontWeight.Bold, color = if (big) HahuColors.Yellow else HahuColors.Text)
        Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ControlPanel(state: GameUiState, vm: GameViewModel) {
    Panel(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (state.phase) {
                GameEngine.Phase.RUNNING, GameEngine.Phase.PAUSED -> {
                    AnswerPanel(state, vm)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = vm::togglePause, Modifier.weight(1f)) {
                            Text(if (state.phase == GameEngine.Phase.PAUSED) "Resume" else "Pause")
                        }
                        OutlinedButton(onClick = vm::hear, Modifier.weight(1f), enabled = state.running) { Text("\uD83D\uDD0A Hear it") }
                    }
                }
                else -> {
                    Text("Speed", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Difficulty.entries.forEach { d ->
                            FilterChip(selected = state.difficulty == d, onClick = { vm.selectDifficulty(d) }, label = { Text(d.title) })
                        }
                    }
                    Text("Letters", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LetterPool.entries.forEach { p ->
                            FilterChip(selected = state.pool == p, onClick = { vm.selectPool(p) }, label = { Text(p.title) })
                        }
                    }
                    Button(onClick = vm::start, Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Text(if (state.phase == GameEngine.Phase.GAME_OVER) "Play again" else "Start game", fontSize = 16.sp)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnswerPanel(state: GameUiState, vm: GameViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = state.mode == AnswerMode.CHOICES, onClick = { vm.selectMode(AnswerMode.CHOICES) }, label = { Text("Choices") })
            FilterChip(selected = state.mode == AnswerMode.TYPING, onClick = { vm.selectMode(AnswerMode.TYPING) }, label = { Text("Type it") })
        }
        when (state.mode) {
            AnswerMode.CHOICES -> {
                val enabled = state.running
                // Two rows of two big buttons: easy to hit with a thumb on any screen.
                state.choices.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { choice ->
                            FilledTonalButton(
                                onClick = { vm.answerChoice(choice.key) },
                                enabled = enabled,
                                modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                            ) { Text(choice.label, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
                        }
                        if (pair.size == 1) Box(Modifier.weight(1f))
                    }
                }
            }
            AnswerMode.TYPING -> TypedAnswer(state.running, vm)
        }
        val feedback = state.feedback
        Text(
            feedback?.text ?: " ",
            color = if (feedback?.correct == true) HahuColors.Green else HahuColors.Red,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = feedback?.text ?: "" },
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun TypedAnswer(enabled: Boolean, vm: GameViewModel) {
    var typed by rememberSaveable { mutableStateOf("") }
    val submit = {
        if (typed.isNotBlank()) {
            vm.answerText(typed)
            typed = ""
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = typed,
            onValueChange = { typed = it },
            modifier = Modifier.weight(1f),
            singleLine = true,
            enabled = enabled,
            placeholder = { Text("he, lu, shi\u2026") },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { submit() }),
        )
        Button(onClick = { submit() }, enabled = enabled) { Text("Go") }
    }
}
