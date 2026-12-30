package dev.focusforge.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlin.math.roundToInt

private const val STEP = 5
private const val LONGEST = 180
private val Spacing = 20.dp

/** The nearest length that the tape can show. */
fun tapeMinutes(minutes: Int): Int = ((minutes + STEP / 2) / STEP * STEP).coerceIn(STEP, LONGEST)

/** Sets the length of a session by pulling a measuring tape under a fixed pointer. */
@Composable
fun TimeTape(minutes: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val list = rememberLazyListState(initialFirstVisibleItemIndex = minutes / STEP - 1)
    val haptics = LocalHapticFeedback.current
    val chosen by rememberUpdatedState(minutes)
    val change by rememberUpdatedState(onChange)

    LaunchedEffect(list) {
        snapshotFlow { list.firstVisibleItemIndex + if (list.firstVisibleItemScrollOffset > list.layoutInfo.visibleItemsInfo.firstOrNull()?.size?.div(2) ?: 0) 1 else 0 }
            .drop(1)
            .filter { list.isScrollInProgress }
            .collect { index ->
                val next = ((index + 1) * STEP).coerceAtMost(LONGEST)
                if (next == chosen) return@collect
                haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                change(next)
            }
    }
    // Chosen elsewhere, for example taken over from the last session.
    LaunchedEffect(minutes) { if (!list.isScrollInProgress) list.scrollToItem(minutes / STEP - 1) }

    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(
        modifier.fillMaxWidth().height(64.dp).clearAndSetSemantics {
            contentDescription = "Session length"
            stateDescription = "$minutes minutes"
            progressBarRangeInfo =
                ProgressBarRangeInfo(minutes.toFloat(), STEP.toFloat()..LONGEST.toFloat(), LONGEST / STEP - 2)
            setProgress { change(tapeMinutes(it.roundToInt())); true }
        },
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyRow(
            state = list,
            flingBehavior = rememberSnapFlingBehavior(list, SnapPosition.Start),
            contentPadding = PaddingValues(horizontal = (maxWidth - Spacing) / 2),
            modifier = Modifier.fillMaxWidth()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    // Fades out at both ends, so that it reads as something to pull.
                    drawRect(
                        Brush.horizontalGradient(0f to Color.Transparent, 0.25f to Color.Black, 0.75f to Color.Black, 1f to Color.Transparent),
                        blendMode = BlendMode.DstIn,
                    )
                },
        ) {
            items(LONGEST / STEP) { index ->
                val value = (index + 1) * STEP
                val isMajor = value % 15 == 0
                Column(
                    Modifier.width(Spacing),
                    Arrangement.spacedBy(6.dp),
                    Alignment.CenterHorizontally,
                ) {
                    Canvas(Modifier.width(2.dp).height(36.dp)) {
                        val length = if (isMajor) 26.dp.toPx() else 16.dp.toPx()
                        drawLine(colors.outline, Offset(size.width / 2, size.height - length), Offset(size.width / 2, size.height), 2.dp.toPx(), StrokeCap.Round)
                    }
                    if (isMajor) {
                        Text(
                            "$value",
                            Modifier.wrapContentWidth(unbounded = true),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                            softWrap = false,
                        )
                    }
                }
            }
        }
        Canvas(Modifier.width(4.dp).height(36.dp)) {
            drawLine(colors.primary, Offset(size.width / 2, 2.dp.toPx()), Offset(size.width / 2, size.height), 4.dp.toPx(), StrokeCap.Round)
        }
    }
}
