package dev.focusforge.app.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.focusforge.core.UsageCalculator
import dev.focusforge.core.UsageEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class UsageReader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val apps: InstalledApps,
) {
    private val stats = context.getSystemService(UsageStatsManager::class.java)

    fun hasAccess(): Boolean =
        context.getSystemService(AppOpsManager::class.java).unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName,
        ) == AppOpsManager.MODE_ALLOWED

    /** Time each app has been in front since midnight. The home screen is left out. */
    suspend fun today(): Map<String, Long> = withContext(Dispatchers.IO) { foregroundToday().withoutHome() }

    /** [today], read again every minute while someone is looking. */
    val todayLive: Flow<Map<String, Long>> = flow {
        while (true) {
            emit(today())
            delay(60_000)
        }
    }

    /**
     * The same for each of these finished [days], as far back as Android still knows. A day is left
     * out when its start is no longer known, because its total would be too low.
     */
    suspend fun wholeDays(days: LongRange): Map<Long, Map<String, Long>> = withContext(Dispatchers.IO) {
        val events = events(startOf(days.first) - DAY_MS, startOf(days.last + 1))
        val knownFrom = events.firstOrNull()?.atMs ?: return@withContext emptyMap()
        days.filter { startOf(it) >= knownFrom }
            .associateWith { day ->
                val from = startOf(day)
                val to = startOf(day + 1)
                val nearby = events.filter { it.atMs in from - LOOKBACK_MS..to }
                UsageCalculator.foregroundMs(nearby, from, to).withoutHome()
            }
            .filterValues { it.isNotEmpty() }
    }

    private fun Map<String, Long>.withoutHome(): Map<String, Long> {
        val ignored = apps.homePackages() + "com.android.systemui"
        return filterKeys { it !in ignored }
    }

    private fun startOf(day: Long): Long =
        LocalDate.ofEpochDay(day).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** Zero without Usage Access, so a limit cannot be enforced then. */
    suspend fun todayMs(packageName: String): Long =
        withContext(Dispatchers.IO) { foregroundToday()[packageName] ?: 0L }

    private fun foregroundToday(): Map<String, Long> {
        val now = System.currentTimeMillis()
        val midnight = startOf(LocalDate.now().toEpochDay())
        return UsageCalculator.foregroundMs(events(midnight - LOOKBACK_MS, now), midnight, now)
    }

    /** The app in front right now, or null when that is unknown. */
    suspend fun currentApp(): String? = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        var current: UsageEvent.Resumed? = null
        for (event in events(now - LOOKBACK_MS, now)) {
            when (event) {
                is UsageEvent.Resumed -> current = event
                is UsageEvent.Paused ->
                    if (event.packageName == current?.packageName && event.activity == current.activity) current = null
                is UsageEvent.AllStopped -> current = null
            }
        }
        current?.packageName
    }

    private fun events(fromMs: Long, toMs: Long): List<UsageEvent> {
        if (!hasAccess()) return emptyList()
        val source = stats.queryEvents(fromMs, toMs) ?: return emptyList()
        val event = UsageEvents.Event()
        return buildList {
            while (source.getNextEvent(event)) {
                val at = event.timeStamp
                when (event.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED ->
                        add(UsageEvent.Resumed(event.packageName, event.className.orEmpty(), at))
                    UsageEvents.Event.ACTIVITY_PAUSED ->
                        add(UsageEvent.Paused(event.packageName, event.className.orEmpty(), at))
                    UsageEvents.Event.SCREEN_NON_INTERACTIVE,
                    UsageEvents.Event.DEVICE_SHUTDOWN -> add(UsageEvent.AllStopped(at))
                }
            }
        }
    }

    private companion object {
        const val LOOKBACK_MS = 6 * 60 * 60 * 1_000L
        const val DAY_MS = 24 * 60 * 60 * 1_000L
    }
}
