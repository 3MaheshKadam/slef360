package dev.focusforge.app.sync

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.focusforge.app.data.preferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class SyncProblem { UNREACHABLE, REFUSED, DISCONNECTED, NOT_CONNECTED }

data class CloudState(
    /** "https://example.vercel.app", or empty. */
    val address: String = "",
    /** The phone's key to the dashboard. Null while it is not connected. */
    val token: String? = null,
    /** The secret half of a connection that is being made in the browser. */
    val verifier: String? = null,
    val lastSyncMs: Long? = null,
    val problem: SyncProblem? = null,
)

/** Private to the app, and left out of Android's backups like all its data. */
@Singleton
class CloudStore @Inject constructor(@ApplicationContext private val context: Context) {
    val state: Flow<CloudState> = context.preferences.data.map { saved ->
        CloudState(
            address = saved[ADDRESS].orEmpty(),
            token = saved[TOKEN],
            verifier = saved[VERIFIER],
            lastSyncMs = saved[LAST_SYNC],
            problem = SyncProblem.entries.find { it.name == saved[PROBLEM] },
        )
    }

    suspend fun read(): CloudState = state.first()

    suspend fun update(change: (CloudState) -> CloudState) {
        val next = change(read())
        context.preferences.edit {
            fun <T> set(key: androidx.datastore.preferences.core.Preferences.Key<T>, value: T?) {
                if (value == null) it.remove(key) else it[key] = value
            }
            set(ADDRESS, next.address)
            set(TOKEN, next.token)
            set(VERIFIER, next.verifier)
            set(LAST_SYNC, next.lastSyncMs)
            set(PROBLEM, next.problem?.name)
        }
    }

    private companion object {
        val ADDRESS = stringPreferencesKey("cloud_address")
        val TOKEN = stringPreferencesKey("cloud_token")
        val VERIFIER = stringPreferencesKey("cloud_verifier")
        val LAST_SYNC = longPreferencesKey("cloud_last_sync")
        val PROBLEM = stringPreferencesKey("cloud_problem")
    }
}
