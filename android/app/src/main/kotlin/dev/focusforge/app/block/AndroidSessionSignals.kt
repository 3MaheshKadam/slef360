package dev.focusforge.app.block

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.focusforge.app.R
import dev.focusforge.app.data.SessionRow
import dev.focusforge.app.data.SessionSignals
import dev.focusforge.app.ui.MainActivity
import dev.focusforge.core.StudyMode
import javax.inject.Inject

/** Without the notification permission Android drops these notifications; blocking still works. */
class AndroidSessionSignals @Inject constructor(
    @ApplicationContext private val context: Context,
) : SessionSignals {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val notifications = context.getSystemService(NotificationManager::class.java)

    override fun running(session: SessionRow, remainingMs: Long) = show(RUNNING, session, remainingMs)

    override fun startedByRoutine(session: SessionRow, remainingMs: Long) = show(ROUTINE, session, remainingMs)

    private fun show(channel: String, session: SessionRow, remainingMs: Long) {
        alarms.setExactAndAllowWhileIdle(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            SystemClock.elapsedRealtime() + remainingMs,
            alarmIntent(),
        )
        notifications.createNotificationChannel(
            if (channel == ROUTINE) {
                NotificationChannel(ROUTINE, "Routine started", NotificationManager.IMPORTANCE_DEFAULT)
            } else {
                NotificationChannel(RUNNING, "Running session", NotificationManager.IMPORTANCE_LOW)
            },
        )
        notifications.notify(
            NOTIFICATION_ID,
            builder(
                channel,
                session.topic,
                when (session.mode) {
                    StudyMode.NORMAL -> "Study timer running"
                    StudyMode.DISCIPLINE -> "Discipline Mode is on"
                    StudyMode.STRICT -> "Selected apps are blocked"
                },
            )
                .setOngoing(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setShowWhen(true)
                .setWhen(System.currentTimeMillis() + remainingMs)
                .setTimeoutAfter(remainingMs)
                .build(),
        )
    }

    override fun completed(session: SessionRow) {
        cleared()
        notifications.createNotificationChannel(
            NotificationChannel(FINISHED, "Session finished", NotificationManager.IMPORTANCE_DEFAULT),
        )
        notifications.notify(
            NOTIFICATION_ID,
            builder(FINISHED, "Session complete", if (session.mode == StudyMode.STRICT) "${session.topic}. Your apps are open again." else session.topic)
                .setAutoCancel(true)
                .build(),
        )
    }

    override fun cleared() {
        alarms.cancel(alarmIntent())
        notifications.cancel(NOTIFICATION_ID)
    }

    private fun builder(channel: String, title: String, text: String) =
        Notification.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(context.getColor(R.color.pine))
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(
                PendingIntent.getActivity(
                    context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
                ),
            )

    private fun alarmIntent(): PendingIntent = PendingIntent.getBroadcast(
        context, 0, Intent(context, SettleReceiver::class.java), PendingIntent.FLAG_IMMUTABLE,
    )

    private companion object {
        const val RUNNING = "running"
        const val ROUTINE = "routine"
        const val FINISHED = "finished"
        const val NOTIFICATION_ID = 1
    }
}
