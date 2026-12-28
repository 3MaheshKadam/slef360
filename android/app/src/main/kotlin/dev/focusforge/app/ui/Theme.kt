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
import dev.focusforge.core.AppKind

private val Light = lightColorScheme(
    primary = Color(0xFF1F5C4A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEFE6),
    onPrimaryContainer = Color(0xFF0B2C22),
    secondary = Color(0xFF3B5A4E),
    secondaryContainer = Color(0xFFD3E8DD),
    onSecondaryContainer = Color(0xFF17231E),
    background = Color(0xFFF3F5F3),
    onBackground = Color(0xFF17231E),
    surface = Color(0xFFF3F5F3),
    onSurface = Color(0xFF17231E),
    onSurfaceVariant = Color(0xFF50605A),
    surfaceContainerLowest = Color.White,
    surfaceContainer = Color(0xFFEEF1EF),
    surfaceContainerHigh = Color.White,
    outline = Color(0xFF7C8C84),
    outlineVariant = Color(0xFFDDE2DF),
    errorContainer = Color(0xFFF8DDD0),
    onErrorContainer = Color(0xFF5A2108),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF8FD3B9),
    onPrimary = Color(0xFF0B2C22),
    primaryContainer = Color(0xFF242424),
    onPrimaryContainer = Color(0xFFF2F2F2),
    secondary = Color(0xFFC9C9C9),
    secondaryContainer = Color(0xFF2B4A3E),
    onSecondaryContainer = Color(0xFFF2F2F2),
    background = Color(0xFF0D0D0D),
    onBackground = Color(0xFFF2F2F2),
    surface = Color(0xFF0D0D0D),
    onSurface = Color(0xFFF2F2F2),
    onSurfaceVariant = Color(0xFFA8A8A8),
    surfaceContainerLowest = Color(0xFF1A1A1A),
    surfaceContainer = Color(0xFF272727),
    surfaceContainerHigh = Color(0xFF272727),
    outline = Color(0xFF7D7D7D),
    outlineVariant = Color(0xFF353535),
    errorContainer = Color(0xFF4A2415),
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

/** Fixed colours for app groups, checked for contrast and colour blindness on both panel colours. */
val AppKind.color: Color
    @Composable get() {
        val dark = isSystemInDarkTheme()
        return when (this) {
            AppKind.DISTRACTING -> if (dark) Color(0xFFE07B33) else Color(0xFFD4661A)
            AppKind.PRODUCTIVE -> if (dark) Color(0xFF3FA672) else Color(0xFF2F9160)
            AppKind.OTHER -> if (dark) Color(0xFF858585) else Color(0xFF9AA39E)
        }
    }

@Composable
fun FocusTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}
