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
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

data class AppUsage(val packageName: String, val label: String, val durationMs: Long)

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

    /** Time each app has been in front since midnight, longest first. The home screen is left out. */
    suspend fun today(): List<AppUsage> = withContext(Dispatchers.IO) {
        val ignored = apps.homePackages() + "com.android.systemui"
        foregroundToday()
            .filterKeys { it !in ignored }
            .map { (packageName, ms) -> AppUsage(packageName, apps.label(packageName), ms) }
            .sortedByDescending { it.durationMs }
    }

    /** Zero without Usage Access, so a limit cannot be enforced then. */
    suspend fun todayMs(packageName: String): Long =
        withContext(Dispatchers.IO) { foregroundToday()[packageName] ?: 0L }

    private fun foregroundToday(): Map<String, Long> {
        val now = System.currentTimeMillis()
        val midnight = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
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
    }
}
