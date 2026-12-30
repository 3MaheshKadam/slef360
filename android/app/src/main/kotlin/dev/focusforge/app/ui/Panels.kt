package dev.focusforge.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import dev.focusforge.app.R

/** The margin of every page. */
val Edge = 20.dp

/** A box for the few things that must stand out from the page. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(modifier.fillMaxWidth(), RoundedCornerShape(24.dp), color) {
        Column(Modifier.padding(20.dp), Arrangement.spacedBy(12.dp), content = content)
    }
}

/** A part of a page. Room and a heading set it apart, not a box. */
@Composable
fun Section(title: String?, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp)) {
        title?.let { Text(it, style = MaterialTheme.typography.titleLarge) }
        content()
    }
}

/** Rows with hairlines between them. */
fun <T> LazyListScope.lines(items: List<T>, key: (T) -> Any, row: @Composable (T) -> Unit) {
    itemsIndexed(items, key = { _, item -> key(item) }) { index, item ->
        Column(Modifier.animateItem()) {
            row(item)
            if (index < items.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

/** A text action that lines up with the text above it. */
@Composable
fun InlineAction(label: String, onClick: () -> Unit) {
    TextButton(onClick, contentPadding = PaddingValues(vertical = 8.dp)) { Text(label) }
}

/** The one thing to do on a page. Stays at the bottom, in reach of the thumb. */
@Composable
fun MainButton(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Button(onClick, modifier.fillMaxWidth().height(60.dp), enabled) {
        Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 1)
    }
}

@Composable
fun Field(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = false,
    onChange: (String) -> Unit,
) {
    TextField(
        value, onChange, modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = singleLine,
        shape = RoundedCornerShape(16.dp),
        colors = plainField(),
    )
}

@Composable
fun plainField() = TextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
    errorContainerColor = MaterialTheme.colorScheme.surfaceContainer,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
    errorIndicatorColor = Color.Transparent,
    disabledIndicatorColor = Color.Transparent,
)

/** The way back and the name of the page. */
@Composable
fun BackBar(title: String, backLabel: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 8.dp, end = Edge), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), contentDescription = backLabel) }
        Text(title, Modifier.padding(start = 4.dp), style = MaterialTheme.typography.headlineSmall)
    }
}

/** Whether tabs and titles around the page are hidden, because a task has all of it. */
val LocalIsFullPage = compositionLocalOf { mutableStateOf(false) }

/** Keeps everything but [content] off the screen until it is finished or closed. */
@Composable
fun FullPage(onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val isFull = LocalIsFullPage.current
    DisposableEffect(isFull) {
        isFull.value = true
        onDispose { isFull.value = false }
    }
    BackHandler(onBack = onClose)
    Column(Modifier.fillMaxSize().imePadding(), content = content)
}

/** A form that takes the whole page, with Save always in sight. */
@Composable
fun EditorPage(
    title: String,
    saveLabel: String,
    canSave: Boolean,
    onSave: () -> Unit,
    onClose: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    FullPage(onClose) {
        BackBar(title, "Close without saving", onClose)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Edge, vertical = 16.dp),
            Arrangement.spacedBy(16.dp),
            content = content,
        )
        MainButton(saveLabel, Modifier.padding(horizontal = Edge, vertical = 12.dp), canSave, onSave)
    }
}
