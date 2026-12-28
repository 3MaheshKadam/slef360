package dev.focusforge.app.block

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import dev.focusforge.app.data.SessionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Runs when a session's alarm goes off, after a restart and after an app update. */
@AndroidEntryPoint
class SettleReceiver : BroadcastReceiver() {
    @Inject lateinit var sessions: SessionRepository
    @Inject lateinit var scope: CoroutineScope

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        scope.launch {
            try {
                sessions.settle()
            } finally {
                pending.finish()
            }
        }
    }
}
