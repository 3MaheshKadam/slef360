package dev.focusforge.app.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** A time when the user switched the blocker off to pay. [toMs] is null until it is on again. */
@Entity(tableName = "pause")
data class PauseRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fromMs: Long,
    val toMs: Long? = null,
)

@Dao
interface PauseDao {
    @Query("SELECT * FROM pause WHERE toMs IS NULL LIMIT 1")
    fun observeOpen(): Flow<PauseRow?>

    @Query("SELECT * FROM pause WHERE toMs IS NULL LIMIT 1")
    suspend fun open(): PauseRow?

    @Insert
    suspend fun insert(pause: PauseRow)

    @Query("UPDATE pause SET toMs = :atMs WHERE toMs IS NULL")
    suspend fun close(atMs: Long)
}
