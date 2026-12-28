package dev.focusforge.app

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.focusforge.app.data.FocusDatabase
import dev.focusforge.app.data.InstalledApps
import dev.focusforge.app.data.UsageDiary
import dev.focusforge.app.data.UsageReader
import dev.focusforge.core.ClockReading
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneId

private const val MINUTE = 60_000L

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class UsageDiaryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val database = Room.inMemoryDatabaseBuilder(context, FocusDatabase::class.java).build()
    private val today = LocalDate.now().toEpochDay()
    private val diary = UsageDiary(database.usage(), UsageReader(context, InstalledApps(context))) {
        ClockReading(startOf(today) + MINUTE, elapsedMs = 1, bootCount = 1)
    }

    private fun startOf(day: Long) =
        LocalDate.ofEpochDay(day).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun open(app: String, atMs: Long, minutes: Int) {
        val stats = shadowOf(context.getSystemService(UsageStatsManager::class.java))
        stats.addEvent(app, atMs, UsageEvents.Event.ACTIVITY_RESUMED)
        stats.addEvent(app, atMs + minutes * MINUTE, UsageEvents.Event.ACTIVITY_PAUSED)
    }

    private fun allowAccess() = shadowOf(context.getSystemService(AppOpsManager::class.java))
        .setMode(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName, AppOpsManager.MODE_ALLOWED)

    @After fun tearDown() = database.close()

    @Test fun `saves whole days once and leaves out a day that is only partly known`() = runBlocking {
        diary.sync()
        assertEquals("nothing without access", emptyMap<Long, Any>(), diary.days.first())

        allowAccess()
        open("reels", startOf(today - 3) + 600 * MINUTE, 30)
        open("reels", startOf(today - 2) + 600 * MINUTE, 20)
        // Across midnight, so each day gets its own part.
        open("reels", startOf(today - 1) - 10 * MINUTE, 25)
        repeat(2) { diary.sync() }
        assertEquals(
            mapOf(today - 2 to mapOf("reels" to 30 * MINUTE), today - 1 to mapOf("reels" to 15 * MINUTE)),
            diary.days.first(),
        )
    }
}
