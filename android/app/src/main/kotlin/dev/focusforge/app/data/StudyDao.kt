package dev.focusforge.app.data

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "track")
data class TrackRow(
    @PrimaryKey val id: String,
    val name: String,
    val createdAtMs: Long,
)

@Entity(
    tableName = "topic",
    foreignKeys = [
        ForeignKey(
            entity = TrackRow::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("trackId")],
)
data class TopicRow(
    @PrimaryKey val id: String,
    val trackId: String,
    val name: String,
    val notes: String = "",
    /** Learning resources, one per line. */
    val resources: String = "",
    val exercise: String = "",
    /** Something to answer from memory. */
    val recallQuestion: String = "",
)

data class TrackWithTopics(
    @Embedded val track: TrackRow,
    @Relation(parentColumn = "id", entityColumn = "trackId") val topics: List<TopicRow>,
)

@Dao
interface StudyDao {
    @Transaction
    @Query("SELECT * FROM track ORDER BY createdAtMs, name")
    fun observeTracks(): Flow<List<TrackWithTopics>>

    // Upsert, not replace: replacing a track would delete it first, and its topics with it.
    @Upsert
    suspend fun save(track: TrackRow)

    @Upsert
    suspend fun save(topic: TopicRow)

    @Query("DELETE FROM track WHERE id = :id")
    suspend fun deleteTrack(id: String)

    @Query("DELETE FROM topic WHERE id = :id")
    suspend fun deleteTopic(id: String)
}
