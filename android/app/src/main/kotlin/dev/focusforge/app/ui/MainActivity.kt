package dev.focusforge.app.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import dagger.hilt.android.AndroidEntryPoint
import dev.focusforge.app.R

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val model: MainViewModel by viewModels()
    private val study: StudyViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { FocusTheme { App(model, study) } }
    }

    override fun onResume() {
        super.onResume()
        model.refresh()
        study.refresh()
    }
}

private enum class Tab(val label: String, @param:DrawableRes val icon: Int) {
    FOCUS("Focus", R.drawable.ic_tab_focus),
    STUDY("Study", R.drawable.ic_tab_study),
    APPS("Apps", R.drawable.ic_tab_apps),
    USAGE("Usage", R.drawable.ic_tab_usage),
    HISTORY("History", R.drawable.ic_tab_history),
}

@Composable
private fun App(model: MainViewModel, study: StudyViewModel) {
    var tab by rememberSaveable { mutableStateOf(Tab.FOCUS) }
    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach {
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
                Tab.FOCUS -> FocusScreen(model, study, onChooseApps = { tab = Tab.APPS })
                Tab.STUDY -> StudyScreen(study)
                Tab.APPS -> AppsScreen(model)
                Tab.USAGE -> UsageScreen(model)
                Tab.HISTORY -> HistoryScreen(model, study)
            }
        }
    }
}
