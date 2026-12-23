package it.pino.barbiere.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import it.pino.barbiere.data.Repository

val LocalRepository = staticCompositionLocalOf<Repository> { error("Repository non fornito") }

// Verde bottiglia delle poltrone in pelle e ottone delle rifiniture da bottega.
private val Chiaro = lightColorScheme(
    primary = Color(0xFF2E4A3F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFE3D8),
    onPrimaryContainer = Color(0xFF0E2219),
    secondary = Color(0xFF8A6A2F),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF0E0BE),
    onSecondaryContainer = Color(0xFF2B1F05),
    background = Color(0xFFFAFAF7),
    surface = Color(0xFFFAFAF7),
)

private val Scuro = darkColorScheme(
    primary = Color(0xFF9FCBB5),
    onPrimary = Color(0xFF0E2219),
    primaryContainer = Color(0xFF2E4A3F),
    onPrimaryContainer = Color(0xFFCFE3D8),
    secondary = Color(0xFFDDC08A),
    onSecondary = Color(0xFF2B1F05),
    secondaryContainer = Color(0xFF5E4A1E),
    onSecondaryContainer = Color(0xFFF0E0BE),
)

@Composable
fun TemaBarbiere(contenuto: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Scuro else Chiaro, content = contenuto)
}
