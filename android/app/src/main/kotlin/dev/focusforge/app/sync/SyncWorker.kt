package dev.focusforge.app.sync

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.focusforge.app.block.SettleReceiver
import dev.focusforge.app.data.PhoneClock
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import javax.inject.Inject

class SyncWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Parts {
        fun sync(): CloudSync
    }

    override suspend fun doWork(): Result {
        val sync = EntryPointAccessors.fromApplication(applicationContext, Parts::class.java).sync()
        return if (sync.sync()) Result.success() else Result.retry()
    }
}

/**
 * Syncs about every 30 minutes, when it suits the battery, and once just after midnight, so that the finished day
 * is online in the morning. The alarm for that is exact, because Android puts normal work off at night.
 */
class SyncSchedule @Inject constructor(
    @ApplicationContext private val context: Context,
    private val store: CloudStore,
    private val clock: PhoneClock,
) {
    private val work get() = WorkManager.getInstance(context)
    private val alarms get() = context.getSystemService(AlarmManager::class.java)

    fun start() {
        val request = PeriodicWorkRequestBuilder<SyncWorker>(30, TimeUnit.MINUTES)
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).setRequiresBatteryNotLow(true).build(),
            )
            .build()
        work.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
        setAlarm()
    }

    /** Alarms are gone after a restart or an update, and each one rings only once. */
    suspend fun resume(isNight: Boolean) {
        if (store.read().token == null) return
        setAlarm()
        if (!isNight) return
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()
        // Without a network it waits for one.
        work.enqueueUniqueWork(NIGHT, ExistingWorkPolicy.REPLACE, request)
    }

    fun stop() {
        work.cancelUniqueWork(NAME)
        work.cancelUniqueWork(NIGHT)
        alarms.cancel(alarmIntent())
    }

    private fun setAlarm() = alarms.setExactAndAllowWhileIdle(
        AlarmManager.RTC_WAKEUP, nextNight(clock.read().wallMs, ZoneId.systemDefault()), alarmIntent(),
    )

    private fun alarmIntent(): PendingIntent = PendingIntent.getBroadcast(
        context, 0, Intent(context, SettleReceiver::class.java).setAction(ACTION_NIGHT), PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        const val ACTION_NIGHT = "dev.focusforge.NIGHT_SYNC"
        private const val NAME = "sync"
        private const val NIGHT = "night_sync"

        /** The next 12:01 AM. */
        fun nextNight(nowMs: Long, zone: ZoneId): Long {
            val now = Instant.ofEpochMilli(nowMs).atZone(zone)
            val tonight = now.toLocalDate().atTime(0, 1).atZone(zone)
            val next = if (tonight > now) tonight else now.toLocalDate().plusDays(1).atTime(0, 1).atZone(zone)
            return next.toInstant().toEpochMilli()
        }
    }
}
