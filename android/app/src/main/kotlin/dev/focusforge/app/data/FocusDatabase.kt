package dev.focusforge.app.data

import androidx.room.AutoMigration
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import dev.focusforge.app.sync.SyncedDao
import dev.focusforge.app.sync.SyncedRow
import dev.focusforge.core.Pomodoro
import dev.focusforge.core.PomodoroPhase
import dev.focusforge.core.SessionTimer
import dev.focusforge.core.StudyMode
import kotlinx.coroutines.flow.Flow

enum class SessionStatus {
    ACTIVE,
    COMPLETED,
    ENDED_EARLY,

    /** A stricter routine took over before the end. */
    REPLACED,
}

/**
 * One study session, running or finished. A session is a single row for its whole life, so it can
 * only ever appear once in the history.
 */
@Entity(tableName = "session", indices = [Index("status")])
data class SessionRow(
    @PrimaryKey val id: String,
    val topic: String,
    val mode: StudyMode,
    val status: SessionStatus,
    val startedAtMs: Long,
    val endedAtMs: Long?,
    @Embedded val timer: SessionTimer,
    /** Fixed at the start, so editing the app list cannot open a hole in a running session. */
    val blockedPackages: Set<String>,
    /** Null for a session started without choosing a topic. The topic may since have been deleted. */
    val topicId: String? = null,
    /** Which run of which routine started this session. Null when the user did. */
    val routineId: String? = null,
    val routineStartMs: Long? = null,
    /** Null for a session without breaks. */
    @Embedded val pomodoro: Pomodoro? = null,
    /** Runs until it is stopped. Its timer only holds the longest it may run. */
    @ColumnInfo(defaultValue = "0") val isStopwatch: Boolean = false,
    /**
     * Recorded before 0.12.0, when all session time counted as study. It still does until the user splits
     * it. The database default is what marks the rows that existed at the upgrade.
     */
    @ColumnInfo(defaultValue = "1") val countsAsStudy: Boolean = false,
) {
    /** Study time without breaks. Zero while the session is running. */
    val durationMs: Long
        get() {
            val lasted = (endedAtMs ?: startedAtMs) - startedAtMs
            return pomodoro?.focusedMs(lasted) ?: lasted
        }

    /** A stopwatch has no end to hold on to, so it runs in Normal Mode and can always be stopped. */
    val canEndInApp: Boolean get() = isStopwatch || mode.canEndInApp

    fun elapsedMs(remainingMs: Long): Long = timer.plannedMs - remainingMs

    /** Null when this is not a Pomodoro session. */
    fun phase(remainingMs: Long): PomodoroPhase? = pomodoro?.phaseAt(elapsedMs(remainingMs))

    /** Nothing is blocked during a break. */
    fun isOnBreak(remainingMs: Long): Boolean = phase(remainingMs)?.isBreak == true
}

@Entity(
    tableName = "attempt",
    foreignKeys = [
        ForeignKey(
            entity = SessionRow::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId")],
)
data class AttemptRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: String,
    val packageName: String,
    val atMs: Long,
)

/**
 * A distraction stopped outside a session. Only version 0.5.0 wrote these, when Discipline Mode could be
 * on without a timer. They still count in the figures.
 */
@Entity(tableName = "block")
data class BlockRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val atMs: Long,
)

/** How well the user knew it. Theory and practice were asked before 0.12.0, and are zero in newer rows. */
@Entity(
    tableName = "session_review",
    foreignKeys = [
        ForeignKey(
            entity = SessionRow::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class SessionReviewRow(
    @PrimaryKey val sessionId: String,
    val theoryMinutes: Int,
    val practiceMinutes: Int,
    /** 1 to 5. */
    val confidence: Int,
)

data class FinishedSession(
    @Embedded val session: SessionRow,
    val attempts: Int,
    /** How long the blocker was off for a payment meanwhile. */
    val pausedMs: Long,
    @Relation(parentColumn = "id", entityColumn = "sessionId") val review: SessionReviewRow?,
    @Relation(parentColumn = "id", entityColumn = "sessionId") val parts: List<SplitRow>,
)

class Converters {
    @TypeConverter
    fun packagesToText(packages: Set<String>): String = packages.sorted().joinToString("\n")

    @TypeConverter
    fun textToPackages(text: String): Set<String> = text.lines().filter { it.isNotEmpty() }.toSet()
}

@Dao
interface SessionDao {
    @Query("SELECT * FROM session WHERE status = 'ACTIVE' LIMIT 1")
    fun observeActive(): Flow<SessionRow?>

    @Query("SELECT * FROM session WHERE status = 'ACTIVE' LIMIT 1")
    suspend fun active(): SessionRow?

    @Transaction
    @Query(
        """
        SELECT session.*, (SELECT COUNT(*) FROM attempt WHERE sessionId = session.id) AS attempts,
            (SELECT COALESCE(SUM(MIN(COALESCE(toMs, endedAtMs), endedAtMs) - MAX(fromMs, startedAtMs)), 0) FROM pause
                WHERE fromMs < endedAtMs AND COALESCE(toMs, endedAtMs) > startedAtMs) AS pausedMs
        FROM session WHERE status != 'ACTIVE' ORDER BY startedAtMs DESC
        """,
    )
    fun observeHistory(): Flow<List<FinishedSession>>

    @Query("SELECT COUNT(*) FROM attempt WHERE sessionId = :sessionId")
    fun observeAttempts(sessionId: String): Flow<Int>

    @Insert
    suspend fun insert(session: SessionRow)

    @Insert
    suspend fun insertAttempt(attempt: AttemptRow)

    /** When each distraction since [fromMs] was stopped. */
    @Query("SELECT atMs FROM attempt WHERE atMs >= :fromMs UNION ALL SELECT atMs FROM block WHERE atMs >= :fromMs")
    fun observeStopped(fromMs: Long): Flow<List<Long>>

    /** Returns false when a session is already running. */
    @Transaction
    suspend fun startIfNoneActive(session: SessionRow): Boolean {
        if (active() != null) return false
        insert(session)
        return true
    }

    /** Whether a routine's run has finished or was ended by the user. */
    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM session
            WHERE routineId = :routineId AND routineStartMs = :startMs AND status IN ('COMPLETED', 'ENDED_EARLY')
        )
        """,
    )
    suspend fun isRoutineRunDone(routineId: String, startMs: Long): Boolean

    /** Returns 1 only for the call that actually ended the session, so repeats are harmless. */
    @Query("UPDATE session SET status = :status, endedAtMs = :endedAtMs WHERE id = :id AND status = 'ACTIVE'")
    suspend fun finish(id: String, status: SessionStatus, endedAtMs: Long): Int

    @Query(
        """
        UPDATE session
        SET endsAtWallMs = :endsAtWallMs, endsAtElapsedMs = :endsAtElapsedMs, bootCount = :bootCount
        WHERE id = :id AND status = 'ACTIVE'
        """,
    )
    suspend fun updateTimer(id: String, endsAtWallMs: Long, endsAtElapsedMs: Long, bootCount: Int)
}

@Database(
    entities = [
        SessionRow::class,
        AttemptRow::class,
        SessionReviewRow::class,
        TrackRow::class,
        TopicRow::class,
        RevisionRow::class,
        RevisionLogRow::class,
        QuestionRow::class,
        InterviewRow::class,
        RoutineRow::class,
        UsageDayRow::class,
        BlockRow::class,
        SyncedRow::class,
        PauseRow::class,
        SplitRow::class,
        ApplicationDayRow::class,
    ],
    version = 10,
    autoMigrations = [
        AutoMigration(1, 2),
        AutoMigration(2, 3),
        AutoMigration(3, 4),
        AutoMigration(4, 5),
        AutoMigration(5, 6),
        AutoMigration(6, 7),
        AutoMigration(7, 8),
        AutoMigration(8, 9),
        AutoMigration(9, 10),
    ],
)
@TypeConverters(Converters::class)
abstract class FocusDatabase : RoomDatabase() {
    abstract fun sessions(): SessionDao
    abstract fun study(): StudyDao
    abstract fun interviews(): InterviewDao
    abstract fun routines(): RoutineDao
    abstract fun usage(): UsageDao
    abstract fun synced(): SyncedDao
    abstract fun pauses(): PauseDao
    abstract fun time(): TimeDao
}
