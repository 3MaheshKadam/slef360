package dev.focusforge.app.sync

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject

/** An answer from the dashboard. [body] is empty when it was not JSON. */
data class CloudAnswer(val status: Int, val body: JSONObject)

/** The dashboard's API, as described in contracts/openapi.yaml. Throws IOException when it is not reachable. */
interface Cloud {
    suspend fun send(method: String, url: String, token: String?, body: JSONObject?): CloudAnswer
}

class HttpCloud @Inject constructor() : Cloud {
    override suspend fun send(method: String, url: String, token: String?, body: JSONObject?): CloudAnswer =
        withContext(Dispatchers.IO) {
            val connection = URL(url).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = method
                connection.connectTimeout = TIMEOUT_MS
                connection.readTimeout = TIMEOUT_MS
                // A redirect would send the token somewhere else.
                connection.instanceFollowRedirects = false
                connection.setRequestProperty("Accept", "application/json")
                if (token != null) connection.setRequestProperty("Authorization", "Bearer $token")
                if (body != null) {
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", "application/json")
                    connection.outputStream.use { it.write(body.toString().toByteArray()) }
                }
                val status = connection.responseCode
                val stream = if (status < 400) connection.inputStream else connection.errorStream
                val text = stream?.use { it.readBytes().decodeToString() }.orEmpty()
                CloudAnswer(status, parse(text))
            } catch (error: SecurityException) {
                throw IOException(error)
            } finally {
                connection.disconnect()
            }
        }

    private fun parse(text: String): JSONObject =
        try {
            JSONObject(text)
        } catch (_: JSONException) {
            JSONObject()
        }

    private companion object {
        const val TIMEOUT_MS = 20_000
    }
}
