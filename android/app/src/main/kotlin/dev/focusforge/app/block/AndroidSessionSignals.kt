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
import dev.focusforge.core.PomodoroPhase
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
        val phase = session.phase(remainingMs)
        if (phase != null) return showPomodoro(session, phase, remainingMs)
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
                    StudyMode.NORMAL -> if (session.isStopwatch) "Stopwatch running" else "Study timer running"
                    StudyMode.DISCIPLINE -> "Discipline Mode is on"
                    StudyMode.STRICT -> "Selected apps are blocked"
                },
            )
                .setOngoing(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(!session.isStopwatch)
                .setShowWhen(true)
                .setWhen(
                    System.currentTimeMillis() +
                        if (session.isStopwatch) -session.elapsedMs(remainingMs) else remainingMs,
                )
                .setTimeoutAfter(remainingMs)
                .build(),
        )
    }

    /**
     * Rings once when a round or a break begins. Each has its own notification that alerts only when it
     * is new, so showing it again stays silent.
     */
    private fun showPomodoro(session: SessionRow, phase: PomodoroPhase, remainingMs: Long) {
        // A phone at rest delays ordinary alarms that come only minutes apart, but not this kind.
        alarms.setAlarmClock(
            AlarmManager.AlarmClockInfo(System.currentTimeMillis() + phase.leftMs, openApp()),
            alarmIntent(),
        )
        notifications.createNotificationChannel(
            NotificationChannel(POMODORO, "Pomodoro rounds and breaks", NotificationManager.IMPORTANCE_DEFAULT),
        )
        notifications.cancel(NOTIFICATION_ID)
        notifications.cancel(if (phase.isBreak) ROUND_ID else BREAK_ID)
        val rounds = session.pomodoro?.rounds(session.timer.plannedMs)
        notifications.notify(
            if (phase.isBreak) BREAK_ID else ROUND_ID,
            builder(
                POMODORO,
                if (phase.isBreak) "Break" else session.topic,
                "Round ${phase.round} of $rounds" + if (phase.isBreak) " done" else "",
            )
                .setOnlyAlertOnce(true)
                .setOngoing(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setShowWhen(true)
                .setWhen(System.currentTimeMillis() + phase.leftMs)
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
            builder(FINISHED, "Session complete", "${session.topic}. Tap to split your time")
                .setContentIntent(openApp(MainActivity.ACTION_SPLIT))
                .setAutoCancel(true)
                .build(),
        )
    }

    override fun cleared() {
        alarms.cancel(alarmIntent())
        listOf(NOTIFICATION_ID, ROUND_ID, BREAK_ID).forEach(notifications::cancel)
    }

    private fun builder(channel: String, title: String, text: String) =
        Notification.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(context.getColor(R.color.pine))
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openApp())

    private fun openApp(action: String? = null): PendingIntent = PendingIntent.getActivity(
        context, 0, Intent(context, MainActivity::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE,
    )

    private fun alarmIntent(): PendingIntent = PendingIntent.getBroadcast(
        context, 0, Intent(context, SettleReceiver::class.java), PendingIntent.FLAG_IMMUTABLE,
    )

    private companion object {
        const val RUNNING = "running"
        const val ROUTINE = "routine"
        const val POMODORO = "pomodoro"
        const val FINISHED = "finished"
        const val NOTIFICATION_ID = 1
        const val ROUND_ID = 2
        const val BREAK_ID = 3
    }
}
