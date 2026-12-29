package com.hahuboard.ui.board

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hahuboard.domain.chart.Fidel
import com.hahuboard.domain.chart.FidelChart
import com.hahuboard.domain.chart.Romanization
import com.hahuboard.ui.HighlightTransformation
import com.hahuboard.ui.Panel
import com.hahuboard.ui.appViewModel
import com.hahuboard.ui.theme.EthiopicFont
import com.hahuboard.ui.theme.HahuColors
import androidx.lifecycle.createSavedStateHandle

private val OrderHeaders = listOf("e", "u", "i", "a", "ie", "\u0259", "o")

/**
 * The original HahuBoard: tap a letter to hear it and add it to the text line; read the line back
 * aloud. On a phone in portrait the chart fills the screen and the text line sits underneath; on
 * a tablet or a phone on its side the chart takes the left and the selected letter and the text
 * line the right.
 */
@Composable
fun BoardScreen() {
    val vm = appViewModel { c -> BoardViewModel(c, createSavedStateHandle()) }
    val text by vm.text.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val reading by vm.reading.collectAsStateWithLifecycle()
    DisposableEffect(Unit) { onDispose { vm.stopReading() } }

    val selectedLetter = remember(selected) { selected.takeIf { it.isNotEmpty() }?.let { FidelChart.byGlyph(it) } }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sideWidth = if (maxWidth < 800.dp) 300.dp else 340.dp
        val wide = maxWidth >= 560.dp && maxWidth > maxHeight || maxWidth >= 840.dp
        if (wide) {
            val side = sideWidth
            Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ChartPane(Modifier.weight(1f).fillMaxSize(), selected, vm::pick)
                Column(
                    Modifier.width(side).fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PreviewCard(selectedLetter, big = true)
                    Panel(Modifier.fillMaxWidth()) {
                        Composer(
                            text = text, onText = vm::setText, playing = reading.playing, highlight = reading.index,
                            onSpace = vm::space, onBack = vm::backspace, onClear = vm::clear,
                            onRead = { vm.toggleRead() }, lines = 4, preview = null,
                        )
                    }
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                ChartPane(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp), selected, vm::pick)
                Panel(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
                    Composer(
                        text = text, onText = vm::setText, playing = reading.playing, highlight = reading.index,
                        onSpace = vm::space, onBack = vm::backspace, onClear = vm::clear,
                        onRead = { vm.toggleRead() }, lines = 2, preview = selectedLetter,
                    )
                }
            }
        }
    }
}

// ---- chart ---------------------------------------------------------------------------------

@Composable
private fun ChartPane(modifier: Modifier, selectedGlyph: String, onPick: (Fidel) -> Unit) {
    BoxWithConstraints(modifier) {
        // Both blocks side by side when there is room for 14 comfortable cells, otherwise stacked.
        val sideBySide = maxWidth >= 700.dp
        val gap = 4.dp
        val blockGap = 16.dp
        val columns = if (sideBySide) 14 else 7
        val available = maxWidth - blockGap.takeIf { sideBySide }.orZero() - gap * (columns - 1)
        val cell = (available / columns).coerceAtMost(72.dp)

        LazyColumn(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(gap),
            contentPadding = PaddingValues(bottom = 8.dp),
        ) {
            item(key = "header") {
                HeaderRow(cell, gap, blockGap, sideBySide)
            }
            if (sideBySide) {
                items(FidelChart.ROWS, key = { "r$it" }) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        BlockRow(0, row, cell, gap, selectedGlyph, onPick)
                        Spacer(Modifier.width(blockGap - gap))
                        BlockRow(1, row, cell, gap, selectedGlyph, onPick)
                    }
                }
            } else {
                for (block in 0 until FidelChart.BLOCKS) {
                    items(FidelChart.ROWS, key = { "b${block}r$it" }) { row ->
                        BlockRow(block, row, cell, gap, selectedGlyph, onPick)
                    }
                    if (block == 0) item(key = "sep") { Spacer(Modifier.height(blockGap)) }
                }
            }
        }
    }
}

private fun Dp?.orZero(): Dp = this ?: 0.dp

@Composable
private fun HeaderRow(cell: Dp, gap: Dp, blockGap: Dp, twoBlocks: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
        repeat(if (twoBlocks) 2 else 1) { block ->
            if (block == 1) Spacer(Modifier.width(blockGap - gap))
            OrderHeaders.forEachIndexed { order, label ->
                Box(Modifier.size(cell, 24.dp), contentAlignment = Alignment.Center) {
                    Text(label, color = HahuColors.order(order), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun BlockRow(block: Int, row: Int, cell: Dp, gap: Dp, selectedGlyph: String, onPick: (Fidel) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
        FidelChart.row(block, row).forEach { letter ->
            ChartCell(letter, cell, letter.glyph == selectedGlyph, onPick)
        }
    }
}

@Composable
private fun ChartCell(letter: Fidel, size: Dp, selected: Boolean, onPick: (Fidel) -> Unit) {
    val colour = HahuColors.order(letter.order)
    val shape = RoundedCornerShape(8.dp)
    val label = Romanization.label(letter)
    val fontSize = with(LocalDensity.current) { (size * 0.52f).toSp() }
    Box(
        Modifier
            .size(size)
            .clip(shape)
            .background(colour.copy(alpha = if (selected) 0.38f else 0.14f))
            .border(
                BorderStroke(if (selected) 2.dp else 1.dp, if (selected) HahuColors.Yellow else colour.copy(alpha = 0.35f)),
                shape,
            )
            .clickable(onClickLabel = "Hear $label") { onPick(letter) }
            .semantics { contentDescription = "${letter.glyph}, $label" },
        contentAlignment = Alignment.Center,
    ) {
        Text(letter.glyph, fontFamily = EthiopicFont, fontSize = fontSize, color = HahuColors.Text)
    }
}

// ---- preview and composer -------------------------------------------------------------------

@Composable
private fun PreviewCard(letter: Fidel?, big: Boolean) {
    Panel(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                letter?.glyph ?: "\u1200",
                fontFamily = EthiopicFont,
                fontSize = if (big) 110.sp else 56.sp,
                color = if (letter == null) HahuColors.TextDim else HahuColors.Yellow,
            )
            val label = letter?.let { Romanization.label(it) }
            Text(label ?: "Tap a letter", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text(
                if (label != null) "sounds like \u201C$label\u201D" else " ",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Composer(
    text: String,
    onText: (String) -> Unit,
    playing: Boolean,
    highlight: Int,
    onSpace: () -> Unit,
    onBack: () -> Unit,
    onClear: () -> Unit,
    onRead: () -> Unit,
    lines: Int,
    preview: Fidel?,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (preview != null) {
                // Compact layout: the selected letter sits beside the text line.
                Column(Modifier.width(64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(preview.glyph, fontFamily = EthiopicFont, fontSize = 40.sp, color = HahuColors.Yellow)
                    Text(Romanization.label(preview), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
            OutlinedTextField(
                value = text,
                onValueChange = onText,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                minLines = lines,
                maxLines = lines,
                textStyle = TextStyle(fontFamily = EthiopicFont, fontSize = 26.sp),
                placeholder = { Text("Tap letters, or type Amharic here") },
                visualTransformation = HighlightTransformation(highlight),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = onSpace, contentPadding = PaddingValues(horizontal = 12.dp)) { Text("Space") }
            OutlinedButton(
                onClick = onBack,
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.semantics { contentDescription = "Delete the last letter" },
            ) { Text("\u232B") }
            OutlinedButton(onClick = onClear, contentPadding = PaddingValues(horizontal = 12.dp)) { Text("Clear") }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = onRead,
                colors = if (playing) ButtonDefaults.buttonColors(containerColor = HahuColors.Red) else ButtonDefaults.buttonColors(),
            ) { Text(if (playing) "\u23F9 Stop" else "\u25B6 Read", textAlign = TextAlign.Center) }
        }
    }
}
