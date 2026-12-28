package dev.focusforge.app.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import dev.focusforge.app.R

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val model: MainViewModel by viewModels()
    private val study: StudyViewModel by viewModels()
    private val interviews: InterviewViewModel by viewModels()
    private val routines: RoutineViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { FocusTheme { App(model, study, interviews, routines) } }
    }

    override fun onResume() {
        super.onResume()
        model.refresh()
        study.refresh()
    }
}

private enum class Page(val label: String, @param:DrawableRes val icon: Int) {
    FOCUS("Focus", R.drawable.ic_tab_focus),
    ROUTINES("Routines", R.drawable.ic_tab_routines),
    STUDY("Study", R.drawable.ic_tab_study),
    APPS("Apps", R.drawable.ic_tab_apps),
    PROGRESS("Progress", R.drawable.ic_tab_usage),
}

@Composable
private fun App(
    model: MainViewModel,
    study: StudyViewModel,
    interviews: InterviewViewModel,
    routines: RoutineViewModel,
) {
    val tracks by study.tracks.collectAsStateWithLifecycle()
    var strictChosen by rememberSaveable { mutableStateOf(false) }
    val permissions by model.permissions.collectAsStateWithLifecycle()
    val settings by model.modeSettings.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Page.FOCUS) }
    Scaffold(
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest) {
                Page.entries.forEach {
                    NavigationBarItem(
                        selected = tab == it,
                        onClick = { tab = it },
                        icon = {
                            // A dot until setup is finished, visible from every page.
                            BadgedBox(badge = { if (it == Page.FOCUS && !permissions.isSetUp) Badge() }) {
                                Icon(painterResource(it.icon), contentDescription = null)
                            }
                        },
                        label = { Text(it.label) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            Crossfade(tab, label = "page") { shown ->
                when (shown) {
                    Page.FOCUS -> FocusScreen(
                        model, study, routines,
                        strictChosen = strictChosen,
                        onChooseStrict = { strictChosen = it },
                        onChooseApps = { tab = Page.APPS },
                    )
                    Page.ROUTINES -> RoutineScreen(routines, tracks.orEmpty(), settings.selected.isNotEmpty())
                    Page.STUDY -> TwoTabs(
                        "Topics", { StudyScreen(study) },
                        "Questions", { InterviewScreen(interviews, tracks.orEmpty().map { it.track }) },
                    )
                    Page.APPS -> AppsScreen(model, onGoToStrict = { strictChosen = true; tab = Page.FOCUS })
                    Page.PROGRESS -> TwoTabs("Screen time", { UsageScreen(model) }, "Sessions", { HistoryScreen(model, study) })
                }
            }
        }
    }
}

@Composable
private fun TwoTabs(
    first: String,
    firstContent: @Composable () -> Unit,
    second: String,
    secondContent: @Composable () -> Unit,
) {
    // Keyed by name, so that each page remembers its own choice.
    var showSecond by rememberSaveable(first) { mutableStateOf(false) }
    Column {
        SecondaryTabRow(selectedTabIndex = if (showSecond) 1 else 0) {
            Tab(selected = !showSecond, onClick = { showSecond = false }, text = { Text(first) })
            Tab(selected = showSecond, onClick = { showSecond = true }, text = { Text(second) })
        }
        if (showSecond) secondContent() else firstContent()
    }
}
