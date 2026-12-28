package dev.focusforge.app.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import dev.focusforge.core.RoutineTimes
import dev.focusforge.core.StudyMode
import kotlinx.coroutines.flow.Flow
import java.time.DayOfWeek
import java.time.LocalTime

/** A part of the week that starts a session by itself. */
@Entity(tableName = "routine")
data class RoutineRow(
    @PrimaryKey val id: String,
    val name: String,
    /** Monday is bit 0. */
    val dayBits: Int,
    val startMinute: Int,
    val endMinute: Int,
    val mode: StudyMode,
    val topicId: String? = null,
    val isOn: Boolean = true,
) {
    val days: Set<DayOfWeek> get() = DayOfWeek.entries.filter { dayBits and bit(it) != 0 }.toSet()

    fun withDay(day: DayOfWeek, included: Boolean) =
        copy(dayBits = if (included) dayBits or bit(day) else dayBits and bit(day).inv())

    fun times() = RoutineTimes(
        id, days, LocalTime.ofSecondOfDay(startMinute * 60L), LocalTime.ofSecondOfDay(endMinute * 60L), mode,
    )

    private fun bit(day: DayOfWeek) = 1 shl day.ordinal

    companion object {
        const val EVERY_DAY = 0b1111111
    }
}

@Dao
interface RoutineDao {
    @Query("SELECT * FROM routine ORDER BY startMinute, name")
    fun observe(): Flow<List<RoutineRow>>

    @Query("SELECT * FROM routine WHERE isOn")
    suspend fun switchedOn(): List<RoutineRow>

    @Upsert
    suspend fun save(routine: RoutineRow)

    @Query("DELETE FROM routine WHERE id = :id")
    suspend fun delete(id: String)
}
