package com.hahuboard.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.hahuboard.R

/** The palette borrows the Ethiopian flag: green, yellow, red, on the desktop app's dark surfaces. */
object HahuColors {
    val Background = Color(0xFF12151C)
    val Surface = Color(0xFF1B2029)
    val SurfaceHigh = Color(0xFF252B37)
    val Outline = Color(0xFF343C4B)
    val Text = Color(0xFFE8ECF3)
    val TextDim = Color(0xFF8E98AB)
    val Green = Color(0xFF2FBF71)
    val Yellow = Color(0xFFFCC93B)
    val Red = Color(0xFFEF4B4B)

    /** One colour per vowel order (first to seventh), to help the eye learn the columns. */
    private val orderColours = listOf(
        Color(0xFF4C8DFF), Color(0xFF2FBF71), Color(0xFFFCC93B), Color(0xFFFF8A4C),
        Color(0xFFE262A8), Color(0xFF9B7BFF), Color(0xFF35C4D6),
    )

    fun order(order: Int): Color = orderColours[order.coerceIn(0, orderColours.lastIndex)]
}

/** Abyssinica SIL (SIL Open Font License 1.1), bundled because many phones lack a good Ethiopic font. */
val EthiopicFont = FontFamily(Font(R.font.abyssinica_sil))

private val colours = darkColorScheme(
    primary = HahuColors.Yellow,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF4A3B0B),
    onPrimaryContainer = HahuColors.Yellow,
    secondary = HahuColors.Green,
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF123B28),
    onSecondaryContainer = HahuColors.Green,
    tertiary = Color(0xFF4C8DFF),
    background = HahuColors.Background,
    onBackground = HahuColors.Text,
    surface = HahuColors.Surface,
    onSurface = HahuColors.Text,
    surfaceVariant = HahuColors.SurfaceHigh,
    onSurfaceVariant = HahuColors.TextDim,
    surfaceContainer = HahuColors.Surface,
    surfaceContainerHigh = HahuColors.SurfaceHigh,
    outline = HahuColors.Outline,
    outlineVariant = HahuColors.Outline,
    error = HahuColors.Red,
    onError = Color.Black,
)

@Composable
fun HahuTheme(content: @Composable () -> Unit) {
    // Like the desktop app, the interface is dark only; the system setting is not consulted.
    @Suppress("UNUSED_VARIABLE") val ignored = isSystemInDarkTheme()
    MaterialTheme(colorScheme = colours, typography = Typography(), content = content)
}
