package dev.focusforge.app.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.annotation.DrawableRes
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.core.view.WindowCompat
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import dev.focusforge.app.R
import dev.focusforge.app.block.PaymentPause
import dev.focusforge.app.voice.VoiceActivity
import dev.focusforge.core.StudyMode

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val model: MainViewModel by viewModels()
    private val study: StudyViewModel by viewModels()
    private val interviews: InterviewViewModel by viewModels()
    private val progress: ProgressViewModel by viewModels()
    private val routines: RoutineViewModel by viewModels()
    private val sync: SyncViewModel by viewModels()

    /** The user came from the notification of a finished session. */
    private var wantsSplit by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) answer(intent)
        setContent {
            FocusTheme {
                App(model, study, interviews, routines, progress, sync)
                if (wantsSplit) SplitLatest(model, study) { wantsSplit = false }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        answer(intent)
    }

    private fun answer(intent: Intent) {
        intent.data?.let(sync::onReturn)
        when (intent.action) {
            PaymentPause.ACTION_TURN_ON -> PaymentPause.openSwitch(this)
            ACTION_SPLIT -> wantsSplit = true
        }
    }

    override fun onResume() {
        super.onResume()
        model.refresh()
        study.refresh()
        progress.refresh()
    }

    companion object {
        const val ACTION_SPLIT = "dev.focusforge.app.SPLIT"
    }
}

@Composable
private fun SplitLatest(model: MainViewModel, study: StudyViewModel, onClose: () -> Unit) {
    val session by model.session.collectAsStateWithLifecycle()
    val today by study.progress.collectAsStateWithLifecycle()
    if (session == null) today?.toSplit?.firstOrNull()?.let { SplitSession(study, it, onClose) }
}

private enum class Page(val label: String, @param:DrawableRes val icon: Int) {
    FOCUS("Focus", R.drawable.ic_tab_focus),
    ROUTINES("Routines", R.drawable.ic_tab_routines),
    PROGRESS("Progress", R.drawable.ic_tab_usage),
    PROFILE("Profile", R.drawable.ic_tab_profile),
}

@Composable
private fun App(
    model: MainViewModel,
    study: StudyViewModel,
    interviews: InterviewViewModel,
    routines: RoutineViewModel,
    progress: ProgressViewModel,
    sync: SyncViewModel,
) {
    val context = LocalContext.current
    val tracks by study.tracks.collectAsStateWithLifecycle()
    var mode by rememberSaveable { mutableStateOf(StudyMode.NORMAL) }
    val permissions by model.permissions.collectAsStateWithLifecycle()
    val settings by model.modeSettings.collectAsStateWithLifecycle()
    val today by study.progress.collectAsStateWithLifecycle()
    var section by rememberSaveable { mutableStateOf<ProfileSection?>(null) }
    val theme by model.theme.collectAsStateWithLifecycle()
    var showSessions by rememberSaveable { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf(Page.FOCUS) }
    val cloud by sync.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        // Back from the browser: show how connecting went.
        sync.returned.collect {
            section = ProfileSection.SYNC
            tab = Page.PROFILE
        }
    }
    val session by model.session.collectAsStateWithLifecycle()
    val isInSession = tab == Page.FOCUS && session != null
    StatusBarIcons(areDark = !isInSession && !isSystemInDarkTheme())
    SessionTheme(isInSession) {
        Scaffold(
            bottomBar = {
                if (!LocalIsFullPage.current.value) NavigationBar(containerColor = MaterialTheme.colorScheme.background) {
                    Page.entries.forEach {
                        NavigationBarItem(
                            selected = tab == it,
                            onClick = {
                                tab = it
                                section = null
                                showSessions = false
                            },
                            icon = {
                                // A dot until setup is finished, visible from every page.
                                BadgedBox(badge = { if (it == Page.FOCUS && !permissions.isSetUp) Badge() }) {
                                    Icon(painterResource(it.icon), contentDescription = null)
                                }
                            },
                            label = { Text(it.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = Color.Transparent,
                            ),
                        )
                    }
                }
            },
        ) { padding ->
            Box(Modifier.padding(padding).consumeWindowInsets(padding)) {
                Crossfade(tab, label = "page") { shown ->
                    when (shown) {
                        Page.FOCUS -> FocusScreen(
                            model, study, routines,
                            mode = mode,
                            onChooseMode = { mode = it },
                            onChooseApps = {
                                section = ProfileSection.APPS
                                tab = Page.PROFILE
                            },
                            onTalk = { context.startActivity(VoiceActivity.intent(context)) },
                        )
                        Page.ROUTINES -> RoutineScreen(routines, tracks.orEmpty(), settings.selected.isNotEmpty())
                        Page.PROGRESS -> if (showSessions) {
                            SubPage("Past sessions", "Back to Progress", onBack = { showSessions = false }) { HistoryScreen(model, study) }
                        } else {
                            ProgressScreen(progress, onOpenSessions = { showSessions = true })
                        }
                        Page.PROFILE -> ProfileScreen(
                            open = section,
                            careerGoal = today?.targets?.careerGoal.orEmpty(),
                            trackCount = tracks.orEmpty().size,
                            blockedCount = settings.selected.size,
                            syncNote = cloud.note,
                            theme = theme,
                            onTheme = model::setTheme,
                            onOpen = { section = it },
                        ) {
                            when (it) {
                                ProfileSection.TIMERS -> TimersScreen(
                                    model, tracks.orEmpty(),
                                    mode = mode,
                                    onChooseMode = { mode = it },
                                    onChooseApps = { section = ProfileSection.APPS },
                                )
                                ProfileSection.STUDY -> TwoTabs(
                                    "Topics", { StudyScreen(study) },
                                    "Questions", { InterviewScreen(interviews, tracks.orEmpty().map { it.track }) },
                                )
                                ProfileSection.APPS -> AppsScreen(model, mode)
                                ProfileSection.SYNC -> SyncScreen(sync)
                            }
                        }
                    }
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
        if (!LocalIsFullPage.current.value) {
            Segments(listOf(false, true), showSecond, { if (it) second else first }, Modifier.padding(horizontal = Edge, vertical = 12.dp)) {
                showSecond = it
            }
        }
        if (showSecond) secondContent() else firstContent()
    }
}

@Composable
private fun StatusBarIcons(areDark: Boolean) {
    val window = LocalActivity.current?.window ?: return
    SideEffect { WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = areDark }
}
