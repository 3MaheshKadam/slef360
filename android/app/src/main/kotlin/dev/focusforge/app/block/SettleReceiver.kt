package dev.focusforge.app.block

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import dev.focusforge.app.data.RoutineRunner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Runs when a session ends or a routine begins, and after a restart, an app update or a clock change. */
@AndroidEntryPoint
class SettleReceiver : BroadcastReceiver() {
    @Inject lateinit var routines: RoutineRunner
    @Inject lateinit var scope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        scope.launch {
            try {
                routines.sync()
            } finally {
                pending.finish()
            }
        }
    }
}
