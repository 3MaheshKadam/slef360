package dev.focusforge.app.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Upsert
import dev.focusforge.core.RevisionPlan
import dev.focusforge.core.RevisionState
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
    /** The recall question could not be answered last time. */
    @ColumnInfo(defaultValue = "0") val isWeak: Boolean = false,
)

/** The next review of a topic. The row goes away when the plan is finished. */
@Entity(
    tableName = "revision",
    foreignKeys = [
        ForeignKey(
            entity = TopicRow::class,
            parentColumns = ["id"],
            childColumns = ["topicId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class RevisionRow(
    @PrimaryKey val topicId: String,
    @Embedded val state: RevisionState,
)

/** One review that was done. */
@Entity(
    tableName = "revision_log",
    foreignKeys = [
        ForeignKey(
            entity = TopicRow::class,
            parentColumns = ["id"],
            childColumns = ["topicId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("topicId")],
)
data class RevisionLogRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val topicId: String,
    val atMs: Long,
    val confidence: Int,
)

data class UpcomingRevision(
    @Embedded val revision: RevisionRow,
    @Relation(parentColumn = "topicId", entityColumn = "id") val topic: TopicRow,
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

    @Transaction
    @Query("SELECT * FROM revision ORDER BY dueDay")
    fun observeRevisions(): Flow<List<UpcomingRevision>>

    @Query("SELECT * FROM revision WHERE topicId = :topicId")
    suspend fun revision(topicId: String): RevisionRow?

    @Query("SELECT COUNT(*) FROM topic WHERE id = :topicId")
    suspend fun topicCount(topicId: String): Int

    @Query("UPDATE topic SET isWeak = :isWeak WHERE id = :topicId")
    suspend fun setWeak(topicId: String, isWeak: Boolean)

    @Upsert
    suspend fun save(revision: RevisionRow)

    @Query("DELETE FROM revision WHERE topicId = :topicId")
    suspend fun deleteRevision(topicId: String)

    @Insert
    suspend fun insert(log: RevisionLogRow)

    @Upsert
    suspend fun save(review: SessionReviewRow)

    /** Saves a session's review and, if it had a topic that still exists, plans the revisions. */
    @Transaction
    suspend fun reviewSession(review: SessionReviewRow, topicId: String?, isWeak: Boolean?, start: RevisionState) {
        save(review)
        if (topicId == null || topicCount(topicId) == 0) return
        if (isWeak != null) setWeak(topicId, isWeak)
        if (revision(topicId) == null || isWeak == true || RevisionPlan.isWeak(review.confidence)) {
            save(RevisionRow(topicId, start))
        }
    }

    @Transaction
    suspend fun reviseTopic(log: RevisionLogRow, next: RevisionState?) {
        insert(log)
        setWeak(log.topicId, RevisionPlan.isWeak(log.confidence))
        if (next == null) deleteRevision(log.topicId) else save(RevisionRow(log.topicId, next))
    }

    @Query("DELETE FROM track WHERE id = :id")
    suspend fun deleteTrack(id: String)

    @Query("DELETE FROM topic WHERE id = :id")
    suspend fun deleteTopic(id: String)
}
