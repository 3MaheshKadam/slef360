package dev.focusforge.app.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** An interview question in the user's own question bank. */
@Entity(
    tableName = "question",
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
data class QuestionRow(
    @PrimaryKey val id: String,
    val trackId: String,
    val text: String,
    val answer: String = "",
    val isWeak: Boolean = false,
    val lastAskedAtMs: Long? = null,
)

/** A finished mock interview. */
@Entity(tableName = "interview")
data class InterviewRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAtMs: Long,
    val durationMs: Long,
    val asked: Int,
    /** Questions rated 3 or higher. */
    val confident: Int,
)

@Dao
interface InterviewDao {
    @Query("SELECT * FROM question ORDER BY isWeak DESC, text COLLATE NOCASE")
    fun observeQuestions(): Flow<List<QuestionRow>>

    @Query("SELECT * FROM interview ORDER BY startedAtMs DESC")
    fun observeInterviews(): Flow<List<InterviewRow>>

    @Upsert
    suspend fun save(question: QuestionRow)

    @Query("DELETE FROM question WHERE id = :id")
    suspend fun deleteQuestion(id: String)

    @Query("UPDATE question SET isWeak = :isWeak, lastAskedAtMs = :atMs WHERE id = :id")
    suspend fun rate(id: String, isWeak: Boolean, atMs: Long)

    @Insert
    suspend fun insert(interview: InterviewRow)
}
