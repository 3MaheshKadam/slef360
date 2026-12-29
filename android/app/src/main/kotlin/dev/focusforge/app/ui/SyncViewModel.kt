package dev.focusforge.app.ui

import android.net.Uri
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.focusforge.app.sync.CloudState
import dev.focusforge.app.sync.CloudStore
import dev.focusforge.app.sync.CloudSync
import dev.focusforge.app.sync.SyncProblem
import dev.focusforge.app.sync.SyncSchedule
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SyncUi(val cloud: CloudState = CloudState(), val isBusy: Boolean = false) {
    val isConnected: Boolean get() = cloud.token != null

    val note: String
        get() = when {
            !isConnected -> "Off"
            cloud.lastSyncMs == null -> "Not synced yet"
            else -> "Last sync ${dayAndTime(cloud.lastSyncMs)}"
        }

    val problem: String?
        get() = when (cloud.problem) {
            null -> null
            SyncProblem.UNREACHABLE -> "Could not reach the dashboard"
            SyncProblem.REFUSED -> "The dashboard did not accept the records"
            SyncProblem.DISCONNECTED -> "Disconnected on the web"
            SyncProblem.NOT_CONNECTED -> "Connecting did not work. Try again"
        }
}

@HiltViewModel
class SyncViewModel @Inject constructor(
    store: CloudStore,
    private val sync: CloudSync,
    private val schedule: SyncSchedule,
) : ViewModel() {
    private val busy = MutableStateFlow(false)
    val state: StateFlow<SyncUi> = combine(store.state, busy, ::SyncUi)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SyncUi())

    private val returns = Channel<Unit>(Channel.CONFLATED)

    /** Emits when the browser sends the user back. */
    val returned: Flow<Unit> = returns.receiveAsFlow()

    /** Calls [open] with the page to show, or with null when the address is not one. */
    fun connect(address: String, open: (String?) -> Unit) {
        viewModelScope.launch { open(sync.startConnecting(address, Build.MODEL)) }
    }

    fun onReturn(link: Uri) {
        if (link.scheme != "focusforge" || link.host != "connect") return
        val code = link.getQueryParameter("code") ?: return
        returns.trySend(Unit)
        work {
            if (sync.finishConnecting(code)) {
                schedule.start()
                sync.sync()
            }
        }
    }

    fun syncNow() = work { sync.sync() }

    fun disconnect() = work {
        schedule.stop()
        sync.disconnect()
    }

    private fun work(task: suspend () -> Unit) {
        viewModelScope.launch {
            busy.value = true
            try {
                task()
            } finally {
                busy.value = false
            }
        }
    }
}
