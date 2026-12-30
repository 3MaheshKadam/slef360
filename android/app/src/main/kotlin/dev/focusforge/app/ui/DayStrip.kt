package dev.focusforge.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import dev.focusforge.app.data.RoutineRow
import java.time.LocalDate
import java.time.LocalTime

private const val DAY = 24 * 60

/** The parts of [date] that routines cover, in minutes. One that passes midnight gives a part to both days. */
fun coveredMinutes(routines: List<RoutineRow>, date: LocalDate): List<IntRange> = routines.filter { it.isOn }.flatMap {
    val passesMidnight = it.endMinute <= it.startMinute
    listOfNotNull(
        (it.startMinute..if (passesMidnight) DAY else it.endMinute).takeIf { _ -> date.dayOfWeek in it.days },
        (0..it.endMinute).takeIf { _ -> passesMidnight && date.minusDays(1).dayOfWeek in it.days },
    )
}

/** Today from midnight to midnight: a mark for each hour, the routines on top, and where the day is now. */
@Composable
fun DayStrip(routines: List<RoutineRow>, modifier: Modifier = Modifier) {
    val covered = coveredMinutes(routines, LocalDate.now())
    val now = LocalTime.now().toSecondOfDay() / 60
    val colors = MaterialTheme.colorScheme
    // The list below says the same in words.
    Column(modifier.fillMaxWidth().clearAndSetSemantics {}, Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.fillMaxWidth().height(56.dp)) {
            fun x(minute: Int) = size.width * minute / DAY
            for (hour in 0..24) {
                val length = if (hour % 6 == 0) 26.dp.toPx() else 16.dp.toPx()
                val at = x(hour * 60).coerceIn(1.dp.toPx(), size.width - 1.dp.toPx())
                drawLine(colors.outlineVariant, Offset(at, size.height - length), Offset(at, size.height), 2.dp.toPx(), StrokeCap.Round)
            }
            covered.forEach {
                drawRoundRect(
                    colors.primary,
                    Offset(x(it.first) + 1.dp.toPx(), size.height - 32.dp.toPx()),
                    Size((x(it.last) - x(it.first) - 2.dp.toPx()).coerceAtLeast(4.dp.toPx()), 32.dp.toPx()),
                    CornerRadius(6.dp.toPx()),
                )
            }
            val at = x(now).coerceIn(2.dp.toPx(), size.width - 2.dp.toPx())
            drawLine(colors.onSurface, Offset(at, 2.dp.toPx()), Offset(at, size.height), 3.dp.toPx(), StrokeCap.Round)
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            listOf("12 AM", "6 AM", "12 PM", "6 PM", "12 AM").forEach {
                Text(it, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }
        }
    }
}
