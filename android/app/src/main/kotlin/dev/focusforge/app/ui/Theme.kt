package dev.focusforge.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Light = lightColorScheme(
    primary = Color(0xFF1F5C4A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFE6DB),
    onPrimaryContainer = Color(0xFF0B2C22),
    secondary = Color(0xFF3B5A4E),
    secondaryContainer = Color(0xFFCFE0D5),
    onSecondaryContainer = Color(0xFF17231E),
    background = Color(0xFFF5F7F2),
    onBackground = Color(0xFF17231E),
    surface = Color(0xFFF5F7F2),
    onSurface = Color(0xFF17231E),
    onSurfaceVariant = Color(0xFF50605A),
    surfaceContainer = Color(0xFFE9EEE7),
    errorContainer = Color(0xFFF8DDD0),
    onErrorContainer = Color(0xFF5A2108),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF8FD3B9),
    onPrimary = Color(0xFF0B2C22),
    primaryContainer = Color(0xFF1F4B3D),
    onPrimaryContainer = Color(0xFFCFE6DB),
    secondary = Color(0xFFB4CCBF),
    secondaryContainer = Color(0xFF26362F),
    onSecondaryContainer = Color(0xFFE3EBE5),
    background = Color(0xFF101814),
    onBackground = Color(0xFFE3EBE5),
    surface = Color(0xFF101814),
    onSurface = Color(0xFFE3EBE5),
    onSurfaceVariant = Color(0xFFA5B5AD),
    surfaceContainer = Color(0xFF1A241F),
    errorContainer = Color(0xFF5A2D18),
    onErrorContainer = Color(0xFFF8DDD0),
)

/** Digits share one width, so the countdown does not wobble. */
val TimerStyle = TextStyle(
    fontSize = 72.sp,
    lineHeight = 80.sp,
    fontWeight = FontWeight.Light,
    fontFeatureSettings = "tnum",
)

@Composable
fun FocusTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}
