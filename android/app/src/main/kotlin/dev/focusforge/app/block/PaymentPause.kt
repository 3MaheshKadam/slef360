package dev.focusforge.app.block

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.focusforge.app.R
import dev.focusforge.app.data.PauseDao
import dev.focusforge.app.data.PauseRow
import dev.focusforge.app.data.PhoneClock
import dev.focusforge.app.data.SessionRepository
import dev.focusforge.app.ui.MainActivity
import dev.focusforge.core.StudyMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Payment apps refuse to work while an app from outside the Play Store has Accessibility. This switches it
 * off for real. Android lets only the user switch it on again, so a reminder leads back to the setting.
 */
@Singleton
class PaymentPause @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: PauseDao,
    private val sessions: SessionRepository,
    private val clock: PhoneClock,
) {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val lock = Mutex()

    /** The pause that is going on, or null. */
    val open: Flow<PauseRow?> = dao.observeOpen()

    /** A running session goes on, and its history shows the pause. */
    suspend fun start() = lock.withLock {
        // Saved first: switching off may end this process.
        if (dao.open() == null) dao.insert(PauseRow(fromMs = clock.read().wallMs))
        if (!FocusAccessibilityService.switchOff()) {
            dao.close(clock.read().wallMs)
            return@withLock
        }
        notify(isLoud = false)
        remindLater()
    }

    /** The blocker is on again. */
    suspend fun end() = lock.withLock {
        if (dao.open() == null) return@withLock
        dao.close(clock.read().wallMs)
        alarms.cancel(alarmIntent())
        notifications.cancel(NOTIFICATION_ID)
    }

    /** Rings once after five minutes. It goes on only while a session that blocks apps is running. */
    suspend fun remind() = lock.withLock {
        if (dao.open() == null) return@withLock
        notify(isLoud = true)
        if ((sessions.current()?.mode ?: StudyMode.NORMAL) != StudyMode.NORMAL) remindLater()
    }

    /** Android drops notifications when the phone restarts. */
    suspend fun restore() = lock.withLock {
        if (dao.open() != null) notify(isLoud = false)
    }

    private fun remindLater() = alarms.setExactAndAllowWhileIdle(
        AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + REMIND_AFTER_MS, alarmIntent(),
    )

    private fun notify(isLoud: Boolean) {
        val channel = if (isLoud) REMINDER else PAUSED
        notifications.createNotificationChannel(
            if (isLoud) NotificationChannel(REMINDER, "Turn the blocker back on", NotificationManager.IMPORTANCE_HIGH)
            else NotificationChannel(PAUSED, "Blocker is off", NotificationManager.IMPORTANCE_LOW),
        )
        // A notification keeps its first channel, so the quiet one has to go before the loud one can ring.
        notifications.cancel(NOTIFICATION_ID)
        notifications.notify(
            NOTIFICATION_ID,
            Notification.Builder(context, channel)
                .setSmallIcon(R.drawable.ic_notification)
                .setColor(context.getColor(R.color.pine))
                .setContentTitle("Blocker is off")
                .setContentText("Tap to turn it back on")
                .setOngoing(true)
                .setContentIntent(
                    PendingIntent.getActivity(
                        context, 1,
                        Intent(context, MainActivity::class.java).setAction(ACTION_TURN_ON),
                        PendingIntent.FLAG_IMMUTABLE,
                    ),
                )
                .build(),
        )
    }

    private fun alarmIntent(): PendingIntent = PendingIntent.getBroadcast(
        context, 0, Intent(context, SettleReceiver::class.java).setAction(ACTION_REMIND), PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        const val ACTION_REMIND = "dev.focusforge.PAUSE_REMINDER"
        const val ACTION_TURN_ON = "dev.focusforge.TURN_BLOCKER_ON"
        const val REMIND_AFTER_MS = 5 * 60_000L
        private const val PAUSED = "paused"
        private const val REMINDER = "pause_reminder"
        private const val NOTIFICATION_ID = 4

        /** Samsung keeps the switch one page deeper. Other phones do not have that page. */
        fun openSwitch(context: Context) {
            val pages = listOf("com.samsung.accessibility.installed_service", Settings.ACTION_ACCESSIBILITY_SETTINGS)
            for (page in pages) {
                try {
                    return context.startActivity(Intent(page))
                } catch (_: ActivityNotFoundException) {
                    continue
                } catch (_: SecurityException) {
                    continue
                }
            }
            context.startActivity(Intent(Settings.ACTION_SETTINGS))
        }
    }
}
