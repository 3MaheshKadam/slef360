package dev.focusforge.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.focusforge.core.AppKind
import dev.focusforge.core.DailyUsage

val AppKind.label: String
    get() = when (this) {
        AppKind.DISTRACTING -> "Distracting"
        AppKind.PRODUCTIVE -> "Productive"
        AppKind.OTHER -> "Others"
    }

/** Screen time split by kind, with the total in the middle and the figures beside it. */
@Composable
fun UsageRing(usage: DailyUsage?, caption: String) {
    val total = usage?.totalMs ?: 0L
    Row(horizontalArrangement = Arrangement.spacedBy(20.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(156.dp), contentAlignment = Alignment.Center) {
            val track = MaterialTheme.colorScheme.surfaceContainer
            val shares = AppKind.entries.map { kind ->
                val share by animateFloatAsState(if (total == 0L) 0f else usage!!.of(kind) / total.toFloat(), label = "share")
                kind.color to share
            }
            Canvas(Modifier.fillMaxSize()) {
                val width = 12.dp.toPx()
                val topLeft = Offset(width / 2, width / 2)
                val arc = Size(size.width - width, size.height - width)
                drawArc(track, 0f, 360f, false, topLeft, arc, style = Stroke(width))
                val gap = if (shares.count { it.second > 0.01f } > 1) 3f else 0f
                var start = -90f
                shares.forEach { (color, share) ->
                    val sweep = share * 360f
                    if (sweep > gap) drawArc(color, start + gap / 2, sweep - gap, false, topLeft, arc, style = Stroke(width))
                    start += sweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    if (usage == null) "No data" else shortDuration(total),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
                Muted(caption)
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AppKind.entries.forEach { kind ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.padding(top = 7.dp).size(10.dp).background(kind.color, CircleShape))
                    Column {
                        Text(shortDuration(usage?.of(kind) ?: 0L), style = MaterialTheme.typography.titleMedium)
                        Muted(kind.label)
                    }
                }
            }
        }
    }
}

/** One day in a [DayBars] chart. [parts] are stacked from the bottom. */
data class DayBar(val day: Long, val parts: List<Pair<Color, Long>>, val description: String) {
    val total: Long get() = parts.sumOf { it.second }
}

/** One bar for each day. Tapping a bar selects its day. A dashed line marks the [goal]. */
@Composable
fun DayBars(bars: List<DayBar>, selected: Long?, goal: Long? = null, onSelect: ((Long) -> Unit)? = null) {
    val highest = maxOf(bars.maxOfOrNull { it.total } ?: 0L, goal ?: 0L, 60_000L).toFloat()
    val line = MaterialTheme.colorScheme.outline
    val base = MaterialTheme.colorScheme.outlineVariant
    Row(Modifier.fillMaxWidth()) {
        bars.forEach { bar ->
            val isSelected = bar.day == selected
            Column(
                Modifier
                    .weight(1f)
                    .clip(MaterialTheme.shapes.small)
                    .then(if (onSelect == null) Modifier else Modifier.selectable(isSelected) { onSelect(bar.day) })
                    .semantics { contentDescription = "${day(bar.day)}, ${bar.description}" },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.fillMaxWidth().height(112.dp).drawBehind {
                        drawLine(base, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
                        if (goal != null) {
                            val y = size.height * (1 - goal / highest)
                            drawLine(
                                line, Offset(0f, y), Offset(size.width, y), 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
                            )
                        }
                    },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    val height by animateFloatAsState(bar.total / highest, label = "bar")
                    Column(
                        Modifier.widthIn(max = 20.dp).fillMaxWidth(0.6f).fillMaxHeight(height)
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        bar.parts.filter { it.second > 0 }.asReversed().forEach { (color, ms) ->
                            Box(Modifier.fillMaxWidth().weight(ms.toFloat()).background(color))
                        }
                    }
                }
                Text(
                    weekday(bar.day),
                    Modifier.padding(vertical = 8.dp).clearAndSetSemantics {},
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                    color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Two bars side by side, each with its figure and its name below. */
@Composable
fun CompareBars(first: Pair<String, Long>, second: Pair<String, Long>, color: Color) {
    val highest = maxOf(first.second, second.second, 1L).toFloat()
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.Bottom) {
        listOf(first, second).forEach { (name, ms) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.height(160.dp), Alignment.BottomCenter) {
                    Box(
                        Modifier.size(width = 40.dp, height = (160 * (ms / highest)).dp)
                            .background(color, RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)),
                    )
                }
                Text(shortDuration(ms), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleMedium)
                Muted(name)
            }
        }
    }
}

/** How much of something is used or reached. */
@Composable
fun ShareBar(share: Float, color: Color, modifier: Modifier = Modifier) {
    val shown by animateFloatAsState(share.coerceIn(0f, 1f), label = "share")
    LinearProgressIndicator(
        progress = { shown },
        modifier = modifier.fillMaxWidth().height(6.dp),
        color = color,
        trackColor = MaterialTheme.colorScheme.surfaceContainer,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}
