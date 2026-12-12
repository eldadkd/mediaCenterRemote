package com.eldadkd.mediacenter.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/** What the server does with a URL (see osmc-yt-service README). */
enum class PlayAction(val wire: String) {
    Play("play"),
    PlayNext("play-next"),
    Add("add"),
    Party("party"),
}

/** Client for osmc-yt-service (yt-listener.py, port 5000). */
class YtServerClient(private val http: OkHttpClient, private val conn: Connection) {

    private val json = Json { ignoreUnknownKeys = true }

    private suspend fun get(path: String, query: Map<String, String> = emptyMap()): String =
        withContext(Dispatchers.IO) {
            val url = "${conn.serverBase}$path".toHttpUrl().newBuilder().apply {
                query.forEach { (k, v) -> addQueryParameter(k, v) }
            }.build()
            http.newCall(Request.Builder().url(url).build()).execute().use { resp ->
                val body = resp.body.string()
                if (!resp.isSuccessful) throw IOException(body.ifBlank { "HTTP ${resp.code}" })
                body
            }
        }

    /** Returns the server's short reply ("Playing on Kodi. Loading..."). */
    suspend fun send(url: String, action: PlayAction): String =
        get("/", mapOf("url" to url, "action" to action.wire))

    suspend fun stopDownloads(): String = get("/stop-yt")
    suspend fun stopAfterCurrent(): String = get("/stop-after")
    suspend fun log(): String = get("/log")

    /** null when the server is older than /status. */
    suspend fun status(): ServerStatus? {
        val text = try {
            get("/status")
        } catch (e: IOException) {
            if (e.message?.contains("url") == true) return null // old server: 400 "No 'url' parameter"
            throw e
        }
        val root = json.parseToJsonElement(text).jsonObject
        val jobs = root["jobs"]?.jsonArray.orEmpty().map { el ->
            val o = el.jsonObject
            ServerJob(
                action = o.str("action").orEmpty(),
                mode = o.str("mode").orEmpty(),
                stage = o.str("stage").orEmpty(),
                done = o.int("done") ?: 0,
                total = o.int("total"),
                currentTitle = (o["current"] as? JsonObject)?.str("title"),
            )
        }
        val err = (root["last_error"] as? JsonObject)?.let {
            ServerError(it.str("message").orEmpty(), (it["time"] as? JsonPrimitive)?.doubleOrNull ?: 0.0)
        }
        return ServerStatus(jobs, err)
    }

    private fun JsonObject.str(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull
    private fun JsonObject.int(k: String) = (this[k] as? JsonPrimitive)?.intOrNull
}
