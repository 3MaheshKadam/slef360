package dev.focusforge.app.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import dev.focusforge.core.TimeKind
import dev.focusforge.core.TimeLog
import dev.focusforge.core.TimeSplit
import kotlinx.coroutines.flow.Flow

/** A part of a finished session. The parts of one session never add up to more than it lasted. */
@Entity(
    tableName = "session_split",
    primaryKeys = ["sessionId", "kind"],
    foreignKeys = [
        ForeignKey(
            entity = SessionRow::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class SplitRow(val sessionId: String, val kind: TimeKind, val minutes: Int)

/** Job applications sent on one day. A count, not the time they took. */
@Entity(tableName = "application_day")
data class ApplicationDayRow(@PrimaryKey val day: Long, val sent: Int)

@Dao
interface TimeDao {
    @Query("DELETE FROM session_split WHERE sessionId = :sessionId")
    suspend fun clear(sessionId: String)

    @Insert
    suspend fun insert(parts: List<SplitRow>)

    /** Nothing else about the session changes. */
    @Transaction
    suspend fun replace(sessionId: String, parts: List<SplitRow>) {
        clear(sessionId)
        insert(parts)
    }

    @Query("SELECT * FROM application_day")
    fun observeApplications(): Flow<List<ApplicationDayRow>>

    @Query("INSERT INTO application_day (day, sent) VALUES (:day, 1) ON CONFLICT(day) DO UPDATE SET sent = sent + 1")
    suspend fun addApplication(day: Long)

    @Query("UPDATE application_day SET sent = sent - 1 WHERE day = :day AND sent > 0")
    suspend fun removeApplication(day: Long)
}

/** Full minutes, which is what can be split. */
val SessionRow.fullMinutes: Int get() = (durationMs / 60_000).toInt().coerceAtLeast(0)

val FinishedSession.split: TimeSplit
    get() = TimeSplit(session.fullMinutes, parts.associate { it.kind to it.minutes })

/** The session still waits for the user to say where its time went. */
val FinishedSession.isUnsplit: Boolean get() = parts.isEmpty() && !session.countsAsStudy && session.fullMinutes > 0

/** Milliseconds for each kind. Sessions from before splitting existed are all study. */
val FinishedSession.time: Map<TimeKind, Long>
    get() = when {
        parts.isNotEmpty() -> parts.associate { it.kind to it.minutes * 60_000L }
        session.countsAsStudy -> mapOf(TimeKind.STUDY to session.durationMs.coerceAtLeast(0))
        else -> emptyMap()
    }

fun List<FinishedSession>.timeLog(): TimeLog {
    val days = groupBy { StudyRepository.dayOf(it.session.startedAtMs) }
    return TimeLog(
        days.mapValues { (_, sessions) ->
            sessions.flatMap { it.time.toList() }.groupingBy { it.first }.fold(0L) { sum, part -> sum + part.second }
        },
        days.mapValues { (_, sessions) ->
            sessions.filter { it.parts.isNotEmpty() || it.isUnsplit }.sumOf { it.split.leftMinutes * 60_000L }
        },
    )
}
