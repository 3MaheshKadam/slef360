package dev.focusforge.app.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/** Screen time of one app on one finished day. */
@Entity(tableName = "usage_day", primaryKeys = ["day", "packageName"])
data class UsageDayRow(val day: Long, val packageName: String, val durationMs: Long)

@Dao
interface UsageDao {
    @Query("SELECT * FROM usage_day")
    fun observe(): Flow<List<UsageDayRow>>

    @Query("SELECT DISTINCT day FROM usage_day WHERE day >= :from")
    suspend fun daysSince(from: Long): List<Long>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(rows: List<UsageDayRow>)
}

/** Keeps screen time for good. Android itself forgets the details after some days. */
@Singleton
class UsageDiary @Inject constructor(
    private val dao: UsageDao,
    private val reader: UsageReader,
    private val clock: PhoneClock,
) {
    private val lock = Mutex()

    /** Finished days that were recorded, each with its apps. */
    val days: Flow<Map<Long, Map<String, Long>>> = dao.observe().map { rows ->
        rows.groupBy { it.day }.mapValues { (_, apps) -> apps.associate { it.packageName to it.durationMs } }
    }

    /** Saves the finished days that are still missing. Safe to call at any time. */
    suspend fun sync() = lock.withLock {
        val today = StudyRepository.dayOf(clock.read().wallMs)
        val known = dao.daysSince(today - REACH_DAYS).toSet()
        val missing = (today - REACH_DAYS..<today).filter { it !in known }
        if (missing.isEmpty()) return@withLock
        val found = reader.wholeDays(missing.first()..<today).filterKeys { it in missing }
        dao.insert(found.flatMap { (day, apps) -> apps.map { (name, ms) -> UsageDayRow(day, name, ms) } })
    }

    private companion object {
        /** Longer than Android keeps the details, so nothing that is still there is missed. */
        const val REACH_DAYS = 14
    }
}
