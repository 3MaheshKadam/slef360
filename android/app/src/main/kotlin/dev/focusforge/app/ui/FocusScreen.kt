package dev.focusforge.app.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.focusforge.app.R
import dev.focusforge.app.data.SessionRepository
import dev.focusforge.app.data.SessionRow
import dev.focusforge.app.data.TrackWithTopics
import dev.focusforge.core.DisciplineRule
import dev.focusforge.core.ShortVideos
import dev.focusforge.core.StudyMode
import kotlin.math.ceil

/** Choose a length, a mode and a topic, then start. Opens on what the user did last. */
@Composable
fun FocusScreen(
    model: MainViewModel,
    study: StudyViewModel,
    routines: RoutineViewModel,
    mode: StudyMode,
    onChooseMode: (StudyMode) -> Unit,
    onChooseApps: () -> Unit,
    onTalk: () -> Unit,
) {
    val session by model.session.collectAsStateWithLifecycle()
    val permissions by model.permissions.collectAsStateWithLifecycle()
    val tracks by study.tracks.collectAsStateWithLifecycle()

    Crossfade(session, label = "session") { running ->
        if (running != null) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = Edge, vertical = 12.dp)) {
                TopActions(permissions, model::pauseForPayment, onTalk) {}
                SetupPanel(permissions, shouldBlock = running.mode != StudyMode.NORMAL)
                SessionNow(model, running, tracks.orEmpty(), onChooseApps)
            }
        } else {
            NextSession(model, study, routines, permissions, tracks.orEmpty(), mode, onChooseMode, onChooseApps, onTalk)
        }
    }
}

@Composable
private fun NextSession(
    model: MainViewModel,
    study: StudyViewModel,
    routines: RoutineViewModel,
    permissions: Permissions,
    tracks: List<TrackWithTopics>,
    mode: StudyMode,
    onChooseMode: (StudyMode) -> Unit,
    onChooseApps: () -> Unit,
    onTalk: () -> Unit,
) {
    val selected by model.selected.collectAsStateWithLifecycle()
    val history by model.history.collectAsStateWithLifecycle()
    val allRoutines by routines.routines.collectAsStateWithLifecycle()
    var minutes by rememberSaveable { mutableIntStateOf(25) }
    var topic by rememberSaveable { mutableStateOf("") }
    var topicId by rememberSaveable { mutableStateOf<String?>(null) }
    var isPrepared by rememberSaveable { mutableStateOf(false) }
    var choosingTopic by rememberSaveable { mutableStateOf(false) }

    val last = history.firstOrNull { it.session.routineId == null && it.session.pomodoro == null && !it.session.isStopwatch }
    LaunchedEffect(last) {
        if (isPrepared || last == null) return@LaunchedEffect
        isPrepared = true
        minutes = tapeMinutes((last.session.timer.plannedMs / 60_000).toInt())
        onChooseMode(last.session.mode)
        if (last.session.topic != SessionRepository.NO_TOPIC) {
            topic = last.session.topic
            topicId = last.session.topicId
        }
    }

    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = Edge, vertical = 12.dp),
        ) {
            TopActions(permissions, model::pauseForPayment, onTalk) { TodayFigure(study) }
            Column(Modifier.padding(top = 12.dp)) {
                SetupPanel(permissions, shouldBlock = false)
            }
            Row(
                Modifier.fillMaxWidth().padding(top = 24.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                Text("$minutes", Modifier.alignByBaseline(), style = TimerStyle)
                Text("min", Modifier.alignByBaseline().padding(start = 6.dp), style = MaterialTheme.typography.titleLarge)
            }
            TimeTape(minutes, { minutes = it; isPrepared = true }, Modifier.padding(top = 4.dp))

            ModeTabs(mode, Modifier.padding(top = 20.dp)) { onChooseMode(it); isPrepared = true }
            BlockedApps(model, mode, onChooseApps)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SettingRow(onClick = { choosingTopic = true }) {
                Column(Modifier.weight(1f)) {
                    if (topic.isNotBlank()) Muted("Topic")
                    Text(
                        topic.ifBlank { "Choose a topic" },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            NextUp(study, routines.nextLabel(allRoutines.orEmpty()))
        }
        val blockerReady = permissions.accessibilityOn && permissions.blockerRunning
        Button(
            onClick = { model.start(mode, topic, topicId, minutes) },
            enabled = when (mode) {
                StudyMode.NORMAL -> true
                StudyMode.DISCIPLINE -> blockerReady
                StudyMode.STRICT -> blockerReady && !selected.isNullOrEmpty()
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = Edge, vertical = 12.dp).height(60.dp),
        ) { Text("Start, ends ${clockTime(System.currentTimeMillis() + minutes * 60_000L)}", style = MaterialTheme.typography.titleMedium) }
    }

    if (choosingTopic) {
        TopicSheet(
            topic,
            recent = history.map { it.session }.filter { it.topic != SessionRepository.NO_TOPIC }.distinctBy { it.topic }.take(4),
            tracks = tracks,
            onPick = { name, id ->
                topic = name
                topicId = id
                isPrepared = true
                choosingTopic = false
            },
            onDismiss = { choosingTopic = false },
        )
    }
}

@Composable
private fun TopActions(permissions: Permissions, onPause: () -> Unit, onTalk: () -> Unit, start: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Box(Modifier.weight(1f)) { start() }
        PayAction(permissions, onPause)
        IconButton(onTalk) { Icon(painterResource(R.drawable.ic_mic), stringResource(R.string.voice_label)) }
    }
}

/** The apps that the chosen mode acts on, as the user knows them: by their icons. */
@Composable
private fun BlockedApps(model: MainViewModel, mode: StudyMode, onChooseApps: () -> Unit) {
    val settings by model.modeSettings.collectAsStateWithLifecycle()
    val apps by model.apps.collectAsStateWithLifecycle()
    val affected = apps.orEmpty().filter {
        when (mode) {
            StudyMode.NORMAL -> false
            StudyMode.DISCIPLINE -> settings.rule(it.packageName, it.isGame) != DisciplineRule.Allow
            StudyMode.STRICT -> it.packageName in settings.selected
        }
    }.sortedByDescending { it.packageName in ShortVideos.PLAYER_VIEWS }
    SettingRow(onClick = onChooseApps.takeIf { mode != StudyMode.NORMAL }) {
        Text(
            when (mode) {
                StudyMode.NORMAL -> "Only a timer, all apps stay open"
                StudyMode.DISCIPLINE -> "Reels, Shorts and games limited"
                StudyMode.STRICT -> if (apps != null && affected.isEmpty()) "Choose apps to block" else "${count(affected.size, "app")} blocked"
            },
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            color = if (mode == StudyMode.NORMAL) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
        AppIcons(affected.map { it.icon })
    }
}

/** Overlapping, so that a few icons take little room. */
@Composable
fun AppIcons(icons: List<ImageBitmap>) {
    Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
        icons.take(4).forEach {
            Image(
                it, contentDescription = null,
                Modifier.size(32.dp).background(MaterialTheme.colorScheme.background, CircleShape).padding(2.dp).clip(CircleShape),
            )
        }
    }
}

/** A full-width line of the page that opens something. */
@Composable
fun SettingRow(onClick: (() -> Unit)?, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)).heightIn(min = 60.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        content()
        if (onClick != null) {
            Icon(painterResource(R.drawable.ic_open), contentDescription = null, Modifier.size(20.dp), MaterialTheme.colorScheme.outline)
        }
    }
}

/** The running session, on whichever page the user looks for it. */
@Composable
fun SessionNow(
    model: MainViewModel,
    session: SessionRow,
    tracks: List<TrackWithTopics>,
    onChooseApps: () -> Unit,
) {
    val remaining by model.remainingMs.collectAsStateWithLifecycle()
    val attempts by model.attempts.collectAsStateWithLifecycle()
    val apps by model.apps.collectAsStateWithLifecycle()
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        RunningSession(session, remaining ?: 0, onEnd = model::endEarly)
        if (session.mode != StudyMode.NORMAL) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (session.mode == StudyMode.STRICT) {
                    AppIcons(apps.orEmpty().filter { it.packageName in session.blockedPackages }.map { it.icon })
                }
                Text(
                    if (attempts == 0) "${count(session.blockedPackages.size, "app")} blocked".takeIf { session.mode == StudyMode.STRICT } ?: "No distractions yet"
                    else "${count(attempts, "distraction")} stopped",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
        if (session.mode == StudyMode.DISCIPLINE) Panel { DailyLimits(model, onChooseApps) }
        tracks.flatMap { it.topics }.find { it.id == session.topicId }?.let {
            if (it.hasDetails) Panel { TopicDetails(it) }
        }
    }
}

@Composable
private fun RunningSession(session: SessionRow, remainingMs: Long, onEnd: () -> Unit) {
    val phase = session.phase(remainingMs)
    val elapsed = session.elapsedMs(remainingMs)
    val shown = if (session.isStopwatch) elapsed else phase?.leftMs ?: remainingMs
    Column(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(session.topic, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Text(
            when {
                session.isStopwatch -> "Stopwatch"
                phase != null -> "${session.mode.label}, round ${phase.round} of " +
                    "${session.pomodoro?.rounds(session.timer.plannedMs)}"
                session.routineId != null -> "${session.mode.label}, from your routine"
                else -> session.mode.label
            },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(
            Modifier.padding(vertical = 20.dp).widthIn(max = 312.dp).fillMaxWidth().aspectRatio(1f),
            contentAlignment = Alignment.Center,
        ) {
            TickRing(
                when {
                    // Goes round once an hour.
                    session.isStopwatch -> elapsed % HOUR_MS / HOUR_MS.toFloat()
                    phase != null -> phase.leftMs / phase.lengthMs.toFloat()
                    else -> remainingMs / session.timer.plannedMs.toFloat()
                },
                Modifier.fillMaxSize(),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (phase != null) {
                    Text(if (phase.isBreak) "Break" else "Focus", style = MaterialTheme.typography.titleLarge)
                }
                Text(
                    if (session.isStopwatch) stopwatch(elapsed) else countdown(shown),
                    style = if (shown > HOUR_MS - 1_000) LongTimerStyle else TimerStyle,
                    maxLines = 1,
                )
                Text(
                    when {
                        session.isStopwatch -> "Started ${clockTime(session.startedAtMs)}"
                        // Not the end of this round, which is what the countdown shows.
                        phase != null -> "All rounds end ${clockTime(System.currentTimeMillis() + remainingMs)}"
                        else -> "Ends ${clockTime(System.currentTimeMillis() + remainingMs)}"
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (session.canEndInApp) {
            FilledTonalButton(onClick = onEnd, Modifier.height(48.dp)) { Text(if (session.isStopwatch) "Stop" else "End session") }
        }
    }
}

/** Sixty marks, like a watch. They go out one by one, clockwise. */
@Composable
private fun TickRing(share: Float, modifier: Modifier) {
    val lit = MaterialTheme.colorScheme.primary
    val out = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier) {
        val length = 22.dp.toPx()
        val width = 5.dp.toPx()
        val gone = 60 - ceil(share.coerceIn(0f, 1f) * 60).toInt()
        repeat(60) { tick ->
            rotate(tick * 6f + 3f) {
                drawLine(
                    if (tick < gone) out else lit,
                    Offset(center.x, width / 2), Offset(center.x, length), width, StrokeCap.Round,
                )
            }
        }
    }
}

/** Asks for the topic and, through [length], for the time. */
@Composable
fun NewSession(
    startLabel: String,
    mode: StudyMode,
    blockerReady: Boolean,
    selectedCount: Int?,
    tracks: List<TrackWithTopics>,
    onChooseApps: () -> Unit,
    onStart: (topic: String, topicId: String?) -> Unit,
    length: @Composable () -> Unit,
) {
    var topic by rememberSaveable { mutableStateOf("") }
    var topicId by rememberSaveable { mutableStateOf<String?>(null) }
    var choosing by rememberSaveable { mutableStateOf(false) }

    if (mode != StudyMode.NORMAL) {
        InlineAction(
            when {
                mode == StudyMode.DISCIPLINE -> "Change apps and limits"
                selectedCount == null -> "Loading apps"
                selectedCount == 0 -> "Choose apps to block"
                else -> "Blocks ${count(selectedCount, "app")}. Change"
            },
            onChooseApps,
        )
    }
    OutlinedTextField(
        value = topic,
        onValueChange = {
            topic = it.take(80)
            topicId = null
        },
        label = { Text("What will you study?") },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth(),
    )
    if (tracks.any { it.topics.isNotEmpty() }) {
        InlineAction("Choose from your topics") { choosing = true }
    }
    length()
    Button(
        onClick = { onStart(topic, topicId) },
        enabled = when (mode) {
            StudyMode.NORMAL -> true
            StudyMode.DISCIPLINE -> blockerReady
            StudyMode.STRICT -> blockerReady && (selectedCount ?: 0) > 0
        },
        modifier = Modifier.fillMaxWidth().height(56.dp),
    ) {
        Text(startLabel)
    }

    if (choosing) {
        TopicPicker(
            tracks = tracks,
            onPick = {
                topic = it.name
                topicId = it.id
                choosing = false
            },
            onDismiss = { choosing = false },
        )
    }
}

private val Edge = 20.dp
private const val HOUR_MS = 3_600_000L
