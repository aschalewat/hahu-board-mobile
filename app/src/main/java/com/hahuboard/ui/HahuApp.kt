package com.hahuboard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hahuboard.audio.Sfx
import com.hahuboard.ui.board.BoardScreen
import com.hahuboard.ui.game.GameScreen
import com.hahuboard.ui.reader.ReaderScreen
import com.hahuboard.ui.settings.SettingsScreen
import com.hahuboard.ui.theme.EthiopicFont
import kotlinx.coroutines.launch

enum class Destination(val label: String, val icon: String) {
    Board("Board", "\u1200"),
    Read("Read aloud", "\uD83D\uDCD6"),
    Game("Letter Fall", "\uD83C\uDFAE"),
    Settings("Settings", "\u2699"),
}

/** Below this width the navigation sits at the bottom; at or above it, in a rail on the left. */
private val RailBreakpoint = 600.dp

@Composable
fun HahuApp() {
    var destination by rememberSaveable { mutableStateOf(Destination.Board) }
    val container = rememberContainer()
    val settings by container.settings.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    val select: (Destination) -> Unit = {
        if (it != destination) container.playEffect(Sfx.TAP)
        destination = it
    }
    val toggleMute: () -> Unit = {
        scope.launch { container.settingsRepository.setMuted(!settings.muted) }
    }

    @Composable
    fun Content(modifier: Modifier) {
        Column(modifier.fillMaxSize()) {
            TopStrip(destination, settings.muted, toggleMute)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (destination) {
                    Destination.Board -> BoardScreen()
                    Destination.Read -> ReaderScreen()
                    Destination.Game -> GameScreen()
                    Destination.Settings -> SettingsScreen()
                }
            }
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (maxWidth < RailBreakpoint) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                bottomBar = {
                    NavigationBar {
                        Destination.entries.forEach { d ->
                            NavigationBarItem(
                                selected = d == destination,
                                onClick = { select(d) },
                                icon = { NavIcon(d) },
                                label = { Text(d.label, maxLines = 1) },
                            )
                        }
                    }
                },
            ) { padding: PaddingValues -> Content(Modifier.padding(padding)) }
        } else {
            Row(Modifier.fillMaxSize()) {
                NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                    Destination.entries.forEach { d ->
                        NavigationRailItem(
                            selected = d == destination,
                            onClick = { select(d) },
                            icon = { NavIcon(d) },
                            label = { Text(d.label, maxLines = 1) },
                        )
                    }
                }
                Content(
                    Modifier.weight(1f).windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.End + WindowInsetsSides.Vertical),
                    ),
                )
            }
        }
    }
}

@Composable
private fun NavIcon(d: Destination) {
    Text(
        d.icon,
        fontSize = 22.sp,
        fontFamily = if (d == Destination.Board) EthiopicFont else null,
    )
}

@Composable
private fun TopStrip(destination: Destination, muted: Boolean, onToggleMute: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(52.dp).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "HahuBoard",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            "  \u00B7  ${destination.label}",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
            maxLines = 1,
        )
        IconButton(
            onClick = onToggleMute,
            modifier = Modifier.semantics { contentDescription = if (muted) "Unmute sound" else "Mute sound" },
        ) {
            Text(if (muted) "\uD83D\uDD07" else "\uD83D\uDD0A", fontSize = 22.sp)
        }
    }
}
