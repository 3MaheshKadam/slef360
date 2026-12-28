package dev.focusforge.app.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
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
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val model: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { FocusTheme { App(model) } }
    }

    override fun onResume() {
        super.onResume()
        model.refresh()
    }
}

private enum class Tab(val label: String, val mark: String) {
    FOCUS("Focus", "◷"),
    APPS("Apps", "▦"),
    USAGE("Usage", "▤"),
    HISTORY("History", "✓"),
}

@Composable
private fun App(model: MainViewModel) {
    var tab by rememberSaveable { mutableStateOf(Tab.FOCUS) }
    Scaffold(
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach {
                    NavigationBarItem(
                        selected = tab == it,
                        onClick = { tab = it },
                        icon = { Text(it.mark) },
                        label = { Text(it.label) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (tab) {
                Tab.FOCUS -> FocusScreen(model, onChooseApps = { tab = Tab.APPS })
                Tab.APPS -> AppsScreen(model)
                Tab.USAGE -> UsageScreen(model)
                Tab.HISTORY -> HistoryScreen(model)
            }
        }
    }
}
