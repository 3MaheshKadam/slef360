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
    background = Color(0xFFEAF0EA),
    onBackground = Color(0xFF17231E),
    surface = Color(0xFFEAF0EA),
    onSurface = Color(0xFF17231E),
    onSurfaceVariant = Color(0xFF50605A),
    surfaceContainerLowest = Color(0xFFFCFDFB),
    surfaceContainer = Color(0xFFEFF3EE),
    surfaceContainerHigh = Color(0xFFFCFDFB),
    outline = Color(0xFF7C8C84),
    outlineVariant = Color(0xFFCBD6CD),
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
    surfaceContainerLowest = Color(0xFF1A241F),
    surfaceContainer = Color(0xFF232F29),
    surfaceContainerHigh = Color(0xFF232F29),
    outline = Color(0xFF7C8C84),
    outlineVariant = Color(0xFF34433C),
    errorContainer = Color(0xFF5A2D18),
    onErrorContainer = Color(0xFFF8DDD0),
)

/** Digits share one width, so the countdown does not wobble. */
val TimerStyle = TextStyle(
    fontSize = 64.sp,
    lineHeight = 72.sp,
    fontWeight = FontWeight.Light,
    fontFeatureSettings = "tnum",
)

/** For an hour or more, which needs more digits in the same ring. */
val LongTimerStyle = TimerStyle.copy(fontSize = 52.sp, lineHeight = 60.sp)

@Composable
fun FocusTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}
