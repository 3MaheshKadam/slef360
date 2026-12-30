package dev.focusforge.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.focusforge.app.R
import dev.focusforge.core.AppKind

private val Light = lightColorScheme(
    primary = Color(0xFF14503E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEFE6),
    onPrimaryContainer = Color(0xFF0B2C22),
    secondary = Color(0xFF3B5A4E),
    secondaryContainer = Color(0xFFD3E8DD),
    onSecondaryContainer = Color(0xFF17231E),
    background = Color.White,
    onBackground = Color(0xFF17231E),
    surface = Color.White,
    onSurface = Color(0xFF17231E),
    onSurfaceVariant = Color(0xFF50605A),
    surfaceContainerLowest = Color(0xFFF6F7F6),
    surfaceContainer = Color(0xFFF1F3F1),
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFE6EAE7),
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
    surfaceContainerHighest = Color(0xFF353535),
    outline = Color(0xFF7D7D7D),
    outlineVariant = Color(0xFF353535),
    errorContainer = Color(0xFF4A2415),
    onErrorContainer = Color(0xFFF8DDD0),
)

/** A running session has a place of its own: deep green by day, plain black at night. */
private val SessionByDay = darkColorScheme(
    primary = Color(0xFFF4F7F5),
    onPrimary = Color(0xFF0F3B2E),
    secondaryContainer = Color(0xFF2B5C4C),
    onSecondaryContainer = Color(0xFFF4F7F5),
    background = Color(0xFF0F3B2E),
    onBackground = Color(0xFFF4F7F5),
    surface = Color(0xFF0F3B2E),
    onSurface = Color(0xFFF4F7F5),
    onSurfaceVariant = Color(0xFFABC6BB),
    surfaceContainerLowest = Color(0xFF184A3B),
    surfaceContainer = Color(0xFF2B5C4C),
    surfaceContainerHigh = Color(0xFF184A3B),
    surfaceContainerHighest = Color(0xFF2B5C4C),
    outline = Color(0xFF7FA294),
    outlineVariant = Color(0xFF2B5C4C),
    errorContainer = Color(0xFFF8DDD0),
    onErrorContainer = Color(0xFF5A2108),
)

/** Part of the app, because phones replace the default typeface with their own. */
@OptIn(ExperimentalTextApi::class)
private fun sans(width: Float) = FontFamily(
    listOf(400, 500, 600, 700).map {
        Font(
            R.font.instrument_sans,
            FontWeight(it),
            variationSettings = FontVariation.Settings(FontVariation.weight(it), FontVariation.width(width)),
        )
    },
)

private val Sans = sans(100f)
private val Narrow = sans(75f)

private fun text(size: Int, line: Int, weight: Int, tracking: Double = 0.0) = TextStyle(
    fontFamily = Sans, fontSize = size.sp, lineHeight = line.sp, fontWeight = FontWeight(weight), letterSpacing = tracking.em,
)

private val Type = Typography(
    displayLarge = text(56, 60, 700, -0.02),
    displayMedium = text(48, 52, 700, -0.02),
    displaySmall = text(36, 40, 700, -0.02),
    headlineLarge = text(32, 38, 700, -0.02),
    headlineMedium = text(28, 34, 700, -0.02),
    headlineSmall = text(24, 30, 700, -0.015),
    titleLarge = text(20, 26, 600, -0.01),
    titleMedium = text(16, 22, 600),
    titleSmall = text(14, 20, 600),
    bodyLarge = text(16, 24, 400),
    bodyMedium = text(14, 20, 400),
    bodySmall = text(12, 16, 400),
    labelLarge = text(15, 20, 600),
    labelMedium = text(12, 16, 500),
    labelSmall = text(11, 16, 500),
)

/** Digits share one width, so the countdown does not wobble. */
val TimerStyle = TextStyle(
    fontFamily = Narrow,
    fontSize = 88.sp,
    lineHeight = 88.sp,
    letterSpacing = (-0.02).em,
    fontWeight = FontWeight.SemiBold,
    fontFeatureSettings = "tnum",
)

/** For an hour or more, which needs more digits in the same ring. */
val LongTimerStyle = TimerStyle.copy(fontSize = 64.sp, lineHeight = 88.sp)

/** Times of day and other figures that lead a row. */
val FigureStyle = TimerStyle.copy(fontSize = 40.sp, lineHeight = 44.sp)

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
    MaterialTheme(if (isSystemInDarkTheme()) Dark else Light, typography = Type, content = content)
}

/** Always wrap the same content, so that its state survives the start of a session. */
@Composable
fun SessionTheme(isInSession: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        when {
            isSystemInDarkTheme() -> Dark
            isInSession -> SessionByDay
            else -> Light
        },
        typography = Type,
        content = content,
    )
}
