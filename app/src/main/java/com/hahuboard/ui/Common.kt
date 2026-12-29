package com.hahuboard.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import com.hahuboard.AppContainer
import com.hahuboard.HahuApplication
import com.hahuboard.ui.theme.HahuColors

/** The app's dependencies, from anywhere in the composition. */
@Composable
fun rememberContainer(): AppContainer =
    ((LocalContext.current.applicationContext) as HahuApplication).container

/** Creates an activity-scoped ViewModel with access to the [AppContainer] and its saved state. */
@Composable
inline fun <reified VM : ViewModel> appViewModel(crossinline create: CreationExtras.(AppContainer) -> VM): VM =
    viewModel(
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
                val app = extras[APPLICATION_KEY] as HahuApplication
                return extras.create(app.container) as T
            }
        },
    )

/** A rounded panel in the desktop app's card style. */
@Composable
fun Panel(modifier: Modifier = Modifier, padding: Dp = 14.dp, content: @Composable () -> Unit) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Box(Modifier.padding(padding)) { content() }
    }
}

/** Highlights the letter being read aloud inside a text field. */
class HighlightTransformation(private val index: Int) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val styled = if (index in text.text.indices) {
            buildAnnotatedString {
                append(text.text.substring(0, index))
                withStyle(SpanStyle(background = HahuColors.Yellow.copy(alpha = 0.45f))) { append(text.text[index].toString()) }
                append(text.text.substring(index + 1))
            }
        } else {
            text
        }
        return TransformedText(styled, OffsetMapping.Identity)
    }
}
