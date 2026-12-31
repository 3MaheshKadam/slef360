package dev.focusforge.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.focusforge.app.report.ReportPdf
import dev.focusforge.core.Periods
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Picks a week or month, makes its PDF and opens Android's share menu. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportSheet(focus: FocusTime, today: Long, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isMonth by rememberSaveable { mutableStateOf(false) }
    ModalBottomSheet(onClose, containerColor = MaterialTheme.colorScheme.surface) {
        ReportChoices(focus, today, isMonth, onChoose = { isMonth = it }) { days ->
            scope.launch {
                val report = ReportPdf(context, focus, today)
                val file = withContext(Dispatchers.IO) { report.write(days) }
                context.startActivity(report.shareIntent(file))
                onClose()
            }
        }
    }
}

@Composable
fun ReportChoices(focus: FocusTime, today: Long, isMonth: Boolean, onChoose: (Boolean) -> Unit, onPick: (LongRange) -> Unit) {
    val periods = Periods.back(today, focus.log.firstDay ?: today, if (isMonth) Periods::month else Periods::week)
    Column(Modifier.padding(horizontal = Edge), Arrangement.spacedBy(12.dp)) {
        Text("Share a report", style = MaterialTheme.typography.headlineSmall)
        Muted("App names, topics, wasted and office time are left out.")
        Segments(listOf(false, true), isMonth, { if (it) "Month" else "Week" }, onChoose = onChoose)
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
            lines(periods, key = { it.first }) { days ->
                OpenRow(ReportPdf.title(days), "${shortDuration(focus.log.productive(days))} productive") { onPick(days) }
            }
        }
    }
}
