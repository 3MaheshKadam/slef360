package dev.focusforge.app.sync

import dev.focusforge.app.data.AppKinds
import dev.focusforge.app.data.FinishedSession
import dev.focusforge.app.data.RoutineRow
import dev.focusforge.app.data.RoutineRunner
import dev.focusforge.app.data.SessionRepository
import dev.focusforge.app.data.StudyRepository
import dev.focusforge.app.data.StudySettings
import dev.focusforge.app.data.TopicRow
import dev.focusforge.app.data.UsageDiary
import dev.focusforge.app.data.UsageReader
import dev.focusforge.app.data.time
import dev.focusforge.core.AppKind
import dev.focusforge.core.UsageLog
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import javax.inject.Inject

/** The lists of a request. The names are those in the contract. */
enum class RecordKind(val list: String) {
    TRACK("tracks"), TOPIC("topics"), SESSION("sessions"), ROUTINE("routines"), DAY("days"), APPLICATION("applications"),
    SETTINGS("settings")
}

data class Record(val kind: RecordKind, val id: String, val json: JSONObject) {
    val key: String get() = "${kind.name}/$id"
}

/** One field that was changed on the web. */
data class WebEdit(
    val id: String,
    val target: String,
    val targetId: String,
    val field: String,
    /** What the web showed when it was changed. */
    val before: Any,
    val after: Any,
)

/** Everything the dashboard may see, and the few things it may change. */
interface Records {
    suspend fun all(): List<Record>

    /** False when the field changed here too, or cannot be changed from the web. */
    suspend fun apply(edit: WebEdit): Boolean
}

class PhoneRecords @Inject constructor(
    private val sessions: SessionRepository,
    private val study: StudyRepository,
    private val settings: StudySettings,
    private val routines: RoutineRunner,
    private val diary: UsageDiary,
    private val usage: UsageReader,
    private val kinds: AppKinds,
) : Records {
    override suspend fun all(): List<Record> {
        val tracks = study.tracks.first()
        val due = study.revisions.first().associate { it.topic.id to it.revision.state.dueDay }
        val targets = settings.current.first()
        return tracks.map {
            Record(RecordKind.TRACK, it.track.id, json("id" to it.track.id, "name" to it.track.name, "createdAt" to it.track.createdAtMs))
        } + tracks.flatMap { it.topics }.map { topic(it, due[it.id]) } +
            // Only finished sessions. The running one stays on the phone until it ends.
            sessions.history.first().map(::session) +
            routines.routines.first().map(::routine) +
            days() +
            study.applications.first().map { (day, sent) ->
                Record(RecordKind.APPLICATION, day.toString(), json("day" to day, "sent" to sent))
            } +
            Record(
                RecordKind.SETTINGS, "",
                json("dailyMinutes" to targets.dailyMinutes, "careerGoal" to targets.careerGoal),
            )
    }

    /** Totals only. The names of apps stay here. */
    private suspend fun days(): List<Record> {
        diary.sync()
        val today = if (usage.hasAccess()) usage.today() else emptyMap()
        val known = diary.days.first() + if (today.isEmpty()) emptyMap() else mapOf(study.today() to today)
        val log = UsageLog(known, kinds.current.first())
        return known.keys.mapNotNull { day ->
            val used = log.on(day) ?: return@mapNotNull null
            fun minutes(kind: AppKind) = used.of(kind) / 60_000
            Record(
                RecordKind.DAY, day.toString(),
                json(
                    "day" to day,
                    "productiveMinutes" to minutes(AppKind.PRODUCTIVE),
                    "distractingMinutes" to minutes(AppKind.DISTRACTING),
                    "otherMinutes" to minutes(AppKind.OTHER),
                ),
            )
        }
    }

    private fun topic(topic: TopicRow, dueDay: Long?) = Record(
        RecordKind.TOPIC, topic.id,
        json(
            "id" to topic.id, "trackId" to topic.trackId, "name" to topic.name, "notes" to topic.notes,
            "resources" to topic.resources, "exercise" to topic.exercise, "recallQuestion" to topic.recallQuestion,
            "isWeak" to topic.isWeak, "dueDay" to dueDay,
        ),
    )

    private fun session(finished: FinishedSession): Record {
        val session = finished.session
        val review = finished.review?.let {
            json("theoryMinutes" to it.theoryMinutes, "practiceMinutes" to it.practiceMinutes, "confidence" to it.confidence)
        }
        return Record(
            RecordKind.SESSION, session.id,
            json(
                "id" to session.id, "topic" to session.topic, "topicId" to session.topicId,
                "mode" to session.mode.name, "status" to session.status.name,
                "startedAt" to session.startedAtMs, "endedAt" to (session.endedAtMs ?: session.startedAtMs),
                "day" to StudyRepository.dayOf(session.startedAtMs),
                // A clock that was set back during a session can make old ones negative.
                "focusSeconds" to (session.durationMs / 1_000).coerceAtLeast(0),
                "attempts" to finished.attempts, "review" to review, "time" to time(finished),
            ),
        )
    }

    /** Seconds for each kind. Empty while the user has not split the session yet. */
    private fun time(finished: FinishedSession) = JSONObject().apply {
        finished.time.toSortedMap().forEach { (kind, ms) -> put(kind.name, ms / 1_000) }
    }

    private fun routine(routine: RoutineRow) = Record(
        RecordKind.ROUTINE, routine.id,
        json(
            "id" to routine.id, "name" to routine.name, "dayBits" to routine.dayBits,
            "startMinute" to routine.startMinute, "endMinute" to routine.endMinute,
            "mode" to routine.mode.name, "isOn" to routine.isOn,
        ),
    )

    override suspend fun apply(edit: WebEdit): Boolean = when (edit.target) {
        "settings" -> {
            val now = settings.current.first()
            when (edit.field) {
                "dailyMinutes" -> edit.on(now.dailyMinutes) { settings.save(now.copy(dailyMinutes = it)) }
                "careerGoal" -> edit.on(now.careerGoal) { settings.save(now.copy(careerGoal = it)) }
                else -> false
            }
        }
        "topic" -> study.tracks.first().flatMap { it.topics }.find { it.id == edit.targetId }?.let { now ->
            when (edit.field) {
                "name" -> edit.on(now.name) { study.save(now.copy(name = it)) }
                "notes" -> edit.on(now.notes) { study.save(now.copy(notes = it)) }
                "resources" -> edit.on(now.resources) { study.save(now.copy(resources = it)) }
                "exercise" -> edit.on(now.exercise) { study.save(now.copy(exercise = it)) }
                "recallQuestion" -> edit.on(now.recallQuestion) { study.save(now.copy(recallQuestion = it)) }
                else -> false
            }
        } ?: false
        // A routine only starts sessions. One that is already running keeps its own end.
        "routine" -> routines.routines.first().find { it.id == edit.targetId }?.let { now ->
            if (edit.field == "isOn") edit.on(now.isOn) { routines.save(now.copy(isOn = it)) } else false
        } ?: false
        else -> false
    }

    /** Changes the field only if it still is what the web showed. Doing it twice is harmless. */
    private suspend inline fun <reified T : Any> WebEdit.on(now: T, change: (T) -> Unit): Boolean {
        val wanted = after as? T ?: return false
        if (now == wanted) return true
        if (now != before) return false
        change(wanted)
        return true
    }

    private fun json(vararg fields: Pair<String, Any?>) = JSONObject().apply {
        fields.forEach { (name, value) -> put(name, value ?: JSONObject.NULL) }
    }
}
