package app.nightwindow.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Color(0xFFF4E9B8),
    onPrimary = Color(0xFF2B2710),
    tertiary = Color(0xFF6F7BD0),
    onTertiary = Color(0xFF0B0D20),
    primaryContainer = Color(0xFF3A4180),
    onPrimaryContainer = Color(0xFFE3E5FF),
    secondaryContainer = Color(0xFF3A4180),
    onSecondaryContainer = Color(0xFFE3E5FF),
    background = Color(0xFF12142B),
    onBackground = Color(0xFFE5E6F5),
    surface = Color(0xFF12142B),
    onSurface = Color(0xFFE5E6F5),
    onSurfaceVariant = Color(0xFFB9BCD8),
    surfaceContainer = Color(0xFF1A1D3B),
    surfaceContainerHigh = Color(0xFF23274C),
    surfaceContainerHighest = Color(0xFF23274C),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF3A4180),
    onPrimary = Color.White,
    tertiary = Color(0xFF6F7BD0),
    onTertiary = Color(0xFF0B0D20),
    primaryContainer = Color(0xFFDFE1FF),
    onPrimaryContainer = Color(0xFF12142B),
    secondaryContainer = Color(0xFFDFE1FF),
    onSecondaryContainer = Color(0xFF12142B),
    background = Color(0xFFFAFAFF),
    surface = Color(0xFFFAFAFF),
    surfaceContainer = Color(0xFFF0F0FA),
    surfaceContainerHigh = Color(0xFFE8E9F6),
    surfaceContainerHighest = Color(0xFFE8E9F6),
)

@Composable
fun NightwindowTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content,
    )
}
