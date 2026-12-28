package dev.focusforge.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val Corner = 20.dp

/** Groups controls that belong together, on a lighter ground than the page. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(modifier.fillMaxWidth(), RoundedCornerShape(Corner), color) {
        Column(Modifier.padding(20.dp), Arrangement.spacedBy(12.dp), content = content)
    }
}

/** Rows that read as one list: a shared ground, rounded at the ends, with hairlines between. */
fun <T> LazyListScope.groupedItems(items: List<T>, key: (T) -> Any, row: @Composable (T) -> Unit) {
    itemsIndexed(items, key = { _, item -> key(item) }) { index, item ->
        fun corner(rounded: Boolean): Dp = if (rounded) Corner else 0.dp
        val top = corner(index == 0)
        val bottom = corner(index == items.lastIndex)
        Surface(
            Modifier.fillMaxWidth().animateItem(),
            RoundedCornerShape(top, top, bottom, bottom),
            MaterialTheme.colorScheme.surfaceContainerLowest,
        ) {
            Column {
                row(item)
                if (index < items.lastIndex) {
                    HorizontalDivider(
                        Modifier.padding(horizontal = 20.dp),
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
            }
        }
    }
}

/** A text action that lines up with the text above it. */
@Composable
fun InlineAction(label: String, onClick: () -> Unit) {
    TextButton(onClick, contentPadding = PaddingValues(vertical = 8.dp)) { Text(label) }
}
