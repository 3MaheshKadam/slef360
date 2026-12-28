package dev.focusforge.app.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { FocusTheme { App(model, study, interviews) } }
    }

    override fun onResume() {
        super.onResume()
        model.refresh()
        study.refresh()
    }
}

private enum class Page(val label: String, @param:DrawableRes val icon: Int) {
    FOCUS("Focus", R.drawable.ic_tab_focus),
    STUDY("Study", R.drawable.ic_tab_study),
    APPS("Apps", R.drawable.ic_tab_apps),
    USAGE("Usage", R.drawable.ic_tab_usage),
    HISTORY("History", R.drawable.ic_tab_history),
}

@Composable
private fun App(model: MainViewModel, study: StudyViewModel, interviews: InterviewViewModel) {
    var tab by rememberSaveable { mutableStateOf(Page.FOCUS) }
    Scaffold(
        bottomBar = {
            NavigationBar {
                Page.entries.forEach {
                    NavigationBarItem(
                        selected = tab == it,
                        onClick = { tab = it },
                        icon = { Icon(painterResource(it.icon), contentDescription = null) },
                        label = { Text(it.label) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (tab) {
                Page.FOCUS -> FocusScreen(model, study, onChooseApps = { tab = Page.APPS })
                Page.STUDY -> StudyTab(study, interviews)
                Page.APPS -> AppsScreen(model)
                Page.USAGE -> UsageScreen(model)
                Page.HISTORY -> HistoryScreen(model, study)
            }
        }
    }
}

@Composable
private fun StudyTab(study: StudyViewModel, interviews: InterviewViewModel) {
    val tracks by study.tracks.collectAsStateWithLifecycle()
    var showQuestions by rememberSaveable { mutableStateOf(false) }
    Column {
        SecondaryTabRow(selectedTabIndex = if (showQuestions) 1 else 0) {
            Tab(selected = !showQuestions, onClick = { showQuestions = false }, text = { Text("Topics") })
            Tab(selected = showQuestions, onClick = { showQuestions = true }, text = { Text("Questions") })
        }
        if (showQuestions) InterviewScreen(interviews, tracks.orEmpty().map { it.track }) else StudyScreen(study)
    }
}
