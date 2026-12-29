package dev.focusforge.app.sync

import dev.focusforge.app.data.PhoneClock
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.ZoneId
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps the optional dashboard up to date. Nothing is sent before the user connects it. It sends only what
 * changed, and each record under its own id, so a call that is repeated changes nothing.
 */
@Singleton
class CloudSync(
    private val store: CloudStore,
    private val synced: SyncedDao,
    private val records: Records,
    private val cloud: Cloud,
    private val clock: PhoneClock,
) {
    @Inject constructor(store: CloudStore, synced: SyncedDao, records: PhoneRecords, cloud: Cloud, clock: PhoneClock) :
        this(store, synced, records as Records, cloud, clock)

    private val lock = Mutex()

    /** Returns the page to open in the browser, or null when [typed] is not an address. */
    suspend fun startConnecting(typed: String, phoneName: String): String? {
        val address = addressOf(typed) ?: return null
        val verifier = encode(ByteArray(32).also(SecureRandom()::nextBytes))
        store.update { it.copy(address = address, verifier = verifier, problem = null) }
        return "$address/connect?challenge=${encode(sha256(verifier))}&phone=${java.net.URLEncoder.encode(phoneName, "UTF-8")}"
    }

    /** Exchanges the code that came back from the browser. */
    suspend fun finishConnecting(code: String): Boolean = lock.withLock {
        val state = store.read()
        // Without a verifier nobody asked for this, for example when a web page opens the link by itself.
        val verifier = state.verifier ?: return@withLock false
        val body = JSONObject().put("code", code).put("verifier", verifier)
        val answer = reach { cloud.send("POST", "${state.address}/api/v1/phone", null, body) }
        val token = answer?.takeIf { it.status == 200 }?.body?.optString("token")?.ifEmpty { null }
        if (token == null) {
            store.update {
                it.copy(problem = if (answer == null) SyncProblem.UNREACHABLE else SyncProblem.NOT_CONNECTED)
            }
            return@withLock false
        }
        withContext(NonCancellable) {
            // This account may be a new one, so it gets everything.
            synced.forgetAll()
            store.update { it.copy(token = token, verifier = null, lastSyncMs = null, problem = null) }
        }
        true
    }

    /** Works offline too: the phone forgets its token either way. */
    suspend fun disconnect() = lock.withLock {
        val state = store.read()
        store.update { it.copy(token = null, verifier = null, lastSyncMs = null, problem = null) }
        synced.forgetAll()
        if (state.token != null) reach { cloud.send("DELETE", "${state.address}/api/v1/phone", state.token, null) }
    }

    /** Returns false when it is worth trying again later. */
    suspend fun sync(): Boolean = lock.withLock {
        val state = store.read()
        val token = state.token ?: return@withLock true
        var results = emptyList<Pair<String, Boolean>>()
        repeat(MOST_CALLS) {
            val known = synced.all().associate { it.key to it.fingerprint }
            val all = records.all()
            val changed = all.filter { known[it.key] != fingerprint(it) }
            val now = changed.groupBy { it.kind }.values.flatMap { it.take(LIST_LENGTH) }
            val present = all.map { it.key }.toSet()
            val deleted = known.keys.filter { it !in present && kindOf(it) in DELETABLE }.take(LIST_LENGTH)

            val body = requestOf(now, deleted, results)
            val answer = reach { cloud.send("POST", "${state.address}/api/v1/sync", token, body) }
            if (answer?.status != 200) return@withLock fail(answer)
            synced.update(now.map { SyncedRow(it.key, fingerprint(it)) }, deleted)

            val edits = editsIn(answer.body)
            results = edits.map { it.id to records.apply(it) }
            if (edits.isEmpty() && now.size == changed.size) {
                store.update { it.copy(lastSyncMs = clock.read().wallMs, problem = null) }
                return@withLock true
            }
        }
        false
    }

    private suspend fun fail(answer: CloudAnswer?): Boolean {
        val problem = when (answer?.status) {
            null, in 500..599 -> SyncProblem.UNREACHABLE
            401 -> SyncProblem.DISCONNECTED
            else -> SyncProblem.REFUSED
        }
        store.update { it.copy(problem = problem, token = it.token.takeIf { problem != SyncProblem.DISCONNECTED }) }
        return problem != SyncProblem.UNREACHABLE
    }

    private fun requestOf(changed: List<Record>, deleted: List<String>, results: List<Pair<String, Boolean>>) =
        JSONObject().apply {
            put("timeZone", ZoneId.systemDefault().id)
            changed.groupBy { it.kind }.forEach { (kind, records) ->
                val value: Any = if (kind == RecordKind.SETTINGS) records.single().json else JSONArray(records.map { it.json })
                put(kind.list, value)
            }
            put("deleted", JSONObject().apply {
                deleted.groupBy(::kindOf).forEach { (kind, keys) ->
                    put(kind!!.list, JSONArray(keys.map { it.substringAfter('/') }))
                }
            })
            put("editResults", JSONArray(results.map { (id, applied) -> JSONObject().put("id", id).put("applied", applied) }))
        }

    private fun editsIn(body: JSONObject): List<WebEdit> {
        val edits = body.optJSONArray("edits") ?: return emptyList()
        return (0..<edits.length()).mapNotNull { index ->
            try {
                val edit = edits.getJSONObject(index)
                WebEdit(
                    edit.getString("id"), edit.getString("target"), edit.getString("targetId"),
                    edit.getString("field"), edit.get("before"), edit.get("after"),
                )
            } catch (_: JSONException) {
                null
            }
        }
    }

    private suspend fun reach(call: suspend () -> CloudAnswer): CloudAnswer? =
        try {
            call()
        } catch (_: IOException) {
            null
        }

    private fun kindOf(key: String) = RecordKind.entries.find { it.name == key.substringBefore('/') }
    private fun fingerprint(record: Record) = encode(sha256(record.json.toString()))
    private fun sha256(text: String) = MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
    private fun encode(bytes: ByteArray) = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

    companion object {
        /** Below the most that the contract allows, so that long notes fit too. */
        private const val LIST_LENGTH = 200

        /** Enough for thousands of sessions at the first sync. */
        private const val MOST_CALLS = 30
        private val DELETABLE = setOf(RecordKind.TRACK, RecordKind.TOPIC, RecordKind.ROUTINE)

        /** Accepts what people type: with or without https, and with a page after it. Always uses https. */
        fun addressOf(typed: String): String? {
            val host = typed.trim().lowercase().substringAfter("://").substringBefore('/')
            return if (Regex("[a-z0-9-]+(\\.[a-z0-9-]+)+(:\\d+)?").matches(host)) "https://$host" else null
        }
    }
}
