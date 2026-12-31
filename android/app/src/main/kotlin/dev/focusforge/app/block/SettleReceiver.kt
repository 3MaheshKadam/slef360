package dev.focusforge.app.block

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import dev.focusforge.app.data.RoutineRunner
import dev.focusforge.app.data.SessionRepository
import dev.focusforge.app.sync.SyncSchedule
import dev.focusforge.core.StudyMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Runs when a session ends or a routine begins, just after midnight, and after a restart, an app update or a clock change. */
@AndroidEntryPoint
class SettleReceiver : BroadcastReceiver() {
    @Inject lateinit var routines: RoutineRunner
    @Inject lateinit var sessions: SessionRepository
    @Inject lateinit var pause: PaymentPause
    @Inject lateinit var syncing: SyncSchedule
    @Inject lateinit var scope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        scope.launch {
            try {
                val before = sessions.current()?.id
                routines.sync()
                val now = sessions.current()
                val needsBlocker = now != null && now.id != before && now.mode != StudyMode.NORMAL
                if (intent.action == PaymentPause.ACTION_REMIND || needsBlocker) pause.remind()
                else if (intent.action == Intent.ACTION_BOOT_COMPLETED) pause.restore()
                // After the sessions are settled, so that the finished day is complete.
                syncing.resume(isNight = intent.action == SyncSchedule.ACTION_NIGHT)
            } finally {
                pending.finish()
            }
        }
    }
}
