package dev.focusforge.app

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.focusforge.app.data.FocusDatabase
import dev.focusforge.app.data.isUnsplit
import dev.focusforge.app.data.timeLog
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Installing a new build over the first one must keep the history. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class UpgradeTest {
    @Test fun `history from every older version survives the upgrade`() = (1..9).forEach(::upgradeFrom)

    private fun upgradeFrom(version: Int) = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = context.getDatabasePath("upgrade$version.db").also { it.parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { old ->
            val schema = JSONObject(File("schemas/${FocusDatabase::class.java.name}/$version.json").readText())
                .getJSONObject("database")
            val entities = schema.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val table = entity.getString("tableName")
                old.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                val indices = entity.optJSONArray("indices") ?: continue
                for (j in 0 until indices.length()) {
                    old.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
                }
            }
            val setup = schema.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) old.execSQL(setup.getString(i))
            old.execSQL(
                "INSERT INTO session (id, topic, mode, status, startedAtMs, endedAtMs, blockedPackages, " +
                    "plannedMs, endsAtWallMs, endsAtElapsedMs, bootCount) " +
                    "VALUES ('s1', 'RAG', 'STRICT', 'COMPLETED', 1000, 901000, 'a', 900000, 901000, 5, 1)",
            )
            old.execSQL("INSERT INTO attempt (sessionId, packageName, atMs) VALUES ('s1', 'a', 2000)")
            old.version = version
        }

        val database = Room.databaseBuilder(context, FocusDatabase::class.java, file.path).build()
        val kept = database.sessions().observeHistory().first().single()
        assertEquals("RAG", kept.session.topic)
        assertEquals(1, kept.attempts)
        assertEquals(900_000, kept.session.durationMs)
        assertFalse("nobody is asked to split old sessions", kept.isUnsplit)
        val log = listOf(kept).timeLog()
        assertEquals("old sessions still count as study", 900_000, log.productiveByDay.values.single())
        database.close()
    }
}
