package com.letobank.companion

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class SyncException(message: String, val retryable: Boolean = false) : Exception(message)

data class PostOutcome(
    val accepted: Set<String>,
    val errors: Map<String, String>,
)

/** Thin HTTP client for the endpoint LetoBank exposes on the LAN. */
class SyncClient(private val baseUrl: String, private val token: String) {

    fun ping(): JSONObject = JSONObject(call("GET", "/api/ping", null))

    fun metaRaw(): String = call("GET", "/api/meta", null)

    fun post(items: List<Pending>): PostOutcome {
        val array = JSONArray()
        for (item in items) {
            array.put(
                JSONObject().apply {
                    put("uuid", item.uuid)
                    put("date", item.date)
                    put("account", item.account)
                    put("payee", item.payee)
                    put("category", item.category)
                    put("amount", item.amount)
                    put("memo", item.memo)
                    put("payment", item.payment)
                    put("number", item.number)
                    put("tags", item.tags)
                    put("status", item.status)
                },
            )
        }
        val payload = JSONObject()
            .put("transactions", array)
            .put("apply_rules", true)
        val root = JSONObject(call("POST", "/api/transactions", payload.toString()))
        val results = root.optJSONArray("results") ?: JSONArray()
        val accepted = linkedSetOf<String>()
        val errors = linkedMapOf<String, String>()
        for (index in 0 until results.length()) {
            val row = results.optJSONObject(index) ?: continue
            val uuid = row.optString("uuid")
            if (uuid.isEmpty()) continue
            when (row.optString("status")) {
                "inserted", "duplicate" -> accepted.add(uuid)
                else -> errors[uuid] = row.optString("error").ifBlank { "rejected" }
            }
        }
        return PostOutcome(accepted, errors)
    }

    private fun call(method: String, path: String, body: String?): String {
        val connection = (URL(baseUrl + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 8_000
            readTimeout = 15_000
            setRequestProperty("X-Sync-Token", token)
            setRequestProperty("Accept", "application/json")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) {
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val message = runCatching {
                    JSONObject(text).optString("error")
                }.getOrNull().orEmpty().ifBlank { "HTTP $code" }
                throw SyncException(message, retryable = code >= 500 || code == 429)
            }
            return text
        } catch (error: SyncException) {
            throw error
        } catch (error: IOException) {
            throw SyncException(error.message ?: "network error", retryable = true)
        } finally {
            connection.disconnect()
        }
    }
}
