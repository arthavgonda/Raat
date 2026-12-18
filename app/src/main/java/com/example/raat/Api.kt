package com.example.raat

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** The server answered, and said no. Anything else that fails is an IOException. */
class ApiError(val status: Int, val code: String) : Exception("$status $code")

class Api(private val base: String, private val token: () -> String?) {

    suspend fun get(path: String) = call("GET", path, null)

    suspend fun post(path: String, vararg fields: Pair<String, Any?>) =
        call("POST", path, JSONObject(fields.toMap().filterValues { it != null }))

    private suspend fun call(method: String, path: String, body: JSONObject?): JSONObject =
        withContext(Dispatchers.IO) {
            val c = URL(base + path).openConnection() as HttpURLConnection
            try {
                c.requestMethod = method
                c.connectTimeout = 10_000
                c.readTimeout = 25_000
                token()?.let { c.setRequestProperty("Authorization", "Bearer $it") }
                if (body != null) {
                    c.doOutput = true
                    c.setRequestProperty("Content-Type", "application/json")
                    c.outputStream.use { it.write(body.toString().toByteArray()) }
                }
                val status = c.responseCode
                val text = (if (status < 400) c.inputStream else c.errorStream)
                    ?.use { it.readBytes().decodeToString() }.orEmpty()
                val json = runCatching { JSONObject(text) }.getOrNull()
                when {
                    status in 200..299 && json != null -> json
                    // Throttled, overloaded or broken for a moment: worth another try.
                    json?.optString("error").isNullOrEmpty() || status == 500 ->
                        throw IOException("HTTP $status")
                    else -> throw ApiError(status, json.optString("error"))
                }
            } finally {
                c.disconnect()
            }
        }
}
