package dev.focusforge.app.sync

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert

/** What the dashboard already has: a fingerprint of each record as it was last sent. */
@Entity(tableName = "synced")
data class SyncedRow(@PrimaryKey val key: String, val fingerprint: String)

@Dao
interface SyncedDao {
    @Query("SELECT * FROM synced")
    suspend fun all(): List<SyncedRow>

    @Upsert
    suspend fun save(rows: List<SyncedRow>)

    @Query("DELETE FROM synced WHERE `key` IN (:keys)")
    suspend fun forget(keys: List<String>)

    @Query("DELETE FROM synced")
    suspend fun forgetAll()

    @Transaction
    suspend fun update(sent: List<SyncedRow>, deleted: List<String>) {
        save(sent)
        forget(deleted)
    }
}
