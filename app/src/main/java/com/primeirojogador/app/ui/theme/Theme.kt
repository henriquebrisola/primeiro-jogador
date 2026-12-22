package com.primeirojogador.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val AppBackground = Color(0xFF0E1117)
val AppSurface = Color(0xFF161B26)
val AppOnBackground = Color(0xFFF8FAFC)
val AppMutedText = Color(0xFF94A3B8)
val AppAccent = Color(0xFF38BDF8)

private val PrimeiroJogadorColorScheme = darkColorScheme(
    primary = AppAccent,
    onPrimary = Color(0xFF082F49),
    background = AppBackground,
    onBackground = AppOnBackground,
    surface = AppSurface,
    onSurface = AppOnBackground,
    onSurfaceVariant = AppMutedText
)

@Composable
fun PrimeiroJogadorTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = PrimeiroJogadorColorScheme,
        content = content
    )
}
