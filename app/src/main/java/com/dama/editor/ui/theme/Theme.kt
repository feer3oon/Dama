package com.dama.editor.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// DAMA palette: near-black surfaces with champagne gold as the only accent.
val Accent = Color(0xFFD4AF37)
val Accent2 = Color(0xFF2A2418)
val Surface0 = Color(0xFF07070A)
val Surface1 = Color(0xFF101014)
val Surface2 = Color(0xFF1A1A20)
val TextMain = Color(0xFFF5F2EA)
val TextDim = Color(0xFF8E8B84)

private val DarkColors = darkColorScheme(
    primary = Accent,
    onPrimary = Color(0xFF0B0B0D),
    secondary = Color(0xFFB99A4E),
    onSecondary = Color(0xFF0B0B0D),
    background = Surface0,
    onBackground = TextMain,
    surface = Surface1,
    onSurface = TextMain,
    surfaceVariant = Surface2,
    onSurfaceVariant = TextDim,
    outline = Color(0xFF2E2E36)
)

private val LightColors = lightColorScheme(
    primary = Accent,
    onPrimary = Color.White
)

@Composable
fun VideoEditorTheme(darkTheme: Boolean = true, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme || isSystemInDarkTheme()) DarkColors else LightColors,
        content = content
    )
}
