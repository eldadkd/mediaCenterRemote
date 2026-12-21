package com.eldadkd.mediacenter.data

import com.eldadkd.mediacenter.util.KodiLabels
import com.eldadkd.mediacenter.util.YouTubeIds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.add
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.atomic.AtomicInteger

class KodiException(message: String) : IOException(message)

/** Kodi JSON-RPC over HTTP (Settings → Services → Control → Allow remote control via HTTP). */
class KodiClient(private val http: OkHttpClient, private val conn: Connection) {

    private val json = Json { ignoreUnknownKeys = true }
    private val ids = AtomicInteger()
    private val mediaJson = "application/json".toMediaType()

    suspend fun call(method: String, params: JsonObject = JsonObject(emptyMap())): JsonElement =
        withContext(Dispatchers.IO) {
            val body = buildJsonObject {
                put("jsonrpc", "2.0")
                put("id", ids.incrementAndGet())
                put("method", method)
                put("params", params)
            }.toString().toRequestBody(mediaJson)
            val req = Request.Builder()
                .url("${conn.kodiBase}/jsonrpc")
                .header("Authorization", Credentials.basic(conn.user, conn.password))
                .post(body)
                .build()
            http.newCall(req).execute().use { resp ->
                if (resp.code == 401) throw KodiException("שם משתמש או סיסמה שגויים")
                if (!resp.isSuccessful) throw KodiException("Kodi HTTP ${resp.code}")
                val obj = json.parseToJsonElement(resp.body.string()).jsonObject
                obj["error"]?.let { throw KodiException("Kodi: $it") }
                obj["result"] ?: JsonNull
            }
        }

    private suspend fun call(method: String, build: JsonObjectBuilder.() -> Unit) =
        call(method, buildJsonObject(build))

    suspend fun ping(): Boolean = call("JSONRPC.Ping").jsonPrimitive.contentOrNull == "pong"

    // ---- Player

    /** The active player, preferring audio (music queue) over video. */
    suspend fun activePlayer(): Pair<Int, String>? {
        val players = call("Player.GetActivePlayers").jsonArray.map { it.jsonObject }
        val p = players.firstOrNull { it.str("type") == "audio" } ?: players.firstOrNull() ?: return null
        return p.int("playerid")!! to (p.str("type") ?: "audio")
    }

    suspend fun playerState(): PlayerState? {
        val (pid, type) = activePlayer() ?: return null
        val props = call("Player.GetProperties") {
            put("playerid", pid)
            putJsonArray("properties") {
                listOf("speed", "time", "totaltime", "position", "repeat", "shuffled").forEach { add(it) }
            }
        }.jsonObject
        val item = call("Player.GetItem") {
            put("playerid", pid)
            putJsonArray("properties") {
                listOf("title", "artist", "album", "thumbnail", "file", "showtitle", "channel").forEach { add(it) }
            }
        }.jsonObject["item"]?.jsonObject ?: JsonObject(emptyMap())

        val file = item.str("file")
        val ytId = YouTubeIds.fromKodiFile(file)
        val title = KodiLabels.clean(
            item.str("title").orEmpty().ifBlank { YouTubeIds.titleFromKodiFile(file) ?: item.str("label").orEmpty() },
        )
        val subtitle = listOfNotNull(
            item["artist"]?.let { a -> (a as? JsonArray)?.joinToString { it.jsonPrimitive.content } },
            item.str("showtitle"),
            item.str("channel"),
        ).firstOrNull { it.isNotBlank() }.orEmpty()
        return PlayerState(
            playerId = pid,
            type = type,
            playing = (props.int("speed") ?: 0) != 0,
            title = title,
            subtitle = subtitle,
            artUrl = ytId?.let(YouTubeIds::thumbnail) ?: imageUrl(item.str("thumbnail")),
            timeMs = props["time"]?.jsonObject?.toMs() ?: 0,
            totalMs = props["totaltime"]?.jsonObject?.toMs() ?: 0,
            position = props.int("position") ?: -1,
            repeat = props.str("repeat") ?: "off",
            shuffled = props["shuffled"]?.jsonPrimitive?.booleanOrNull ?: false,
            readAtMs = System.currentTimeMillis(),
        )
    }

    suspend fun playPause(pid: Int) = call("Player.PlayPause") { put("playerid", pid) }
    suspend fun stop(pid: Int) = call("Player.Stop") { put("playerid", pid) }
    suspend fun next(pid: Int) = call("Player.GoTo") { put("playerid", pid); put("to", "next") }
    suspend fun previous(pid: Int) = call("Player.GoTo") { put("playerid", pid); put("to", "previous") }
    suspend fun goTo(pid: Int, index: Int) = call("Player.GoTo") { put("playerid", pid); put("to", index) }
    suspend fun seekPercent(pid: Int, percent: Double) = call("Player.Seek") {
        put("playerid", pid)
        putJsonObject("value") { put("percentage", percent) }
    }
    suspend fun cycleRepeat(pid: Int) = call("Player.SetRepeat") { put("playerid", pid); put("repeat", "cycle") }
    suspend fun toggleShuffle(pid: Int) = call("Player.SetShuffle") { put("playerid", pid); put("shuffle", "toggle") }

    // ---- Volume

    suspend fun volume(): Volume {
        val r = call("Application.GetProperties") {
            putJsonArray("properties") { add("volume"); add("muted") }
        }.jsonObject
        return Volume(r.int("volume") ?: 0, r["muted"]?.jsonPrimitive?.booleanOrNull ?: false)
    }

    suspend fun setVolume(level: Int): Int =
        call("Application.SetVolume") { put("volume", level.coerceIn(0, 100)) }.jsonPrimitive.intOrNull ?: level

    suspend fun toggleMute() = call("Application.SetMute") { put("mute", "toggle") }

    // ---- Queue (the playlist the active player plays: 0 music, 1 video)

    suspend fun queue(type: String): List<QueueItem> {
        val playlistId = if (type == "video") 1 else 0
        val items = call("Playlist.GetItems") {
            put("playlistid", playlistId)
            putJsonArray("properties") {
                listOf("title", "artist", "thumbnail", "file", "duration").forEach { add(it) }
            }
        }.jsonObject["items"]?.jsonArray ?: return emptyList()
        val seen = mutableMapOf<String, Int>()
        return items.mapIndexed { i, el ->
            val o = el.jsonObject
            val file = o.str("file")
            val ytId = YouTubeIds.fromKodiFile(file)
            QueueItem(
                index = i,
                title = KodiLabels.clean(
                    o.str("title").orEmpty().ifBlank { YouTubeIds.titleFromKodiFile(file) ?: o.str("label").orEmpty() },
                ),
                subtitle = (o["artist"] as? JsonArray)?.joinToString { it.jsonPrimitive.content }.orEmpty(),
                artUrl = ytId?.let(YouTubeIds::thumbnail) ?: imageUrl(o.str("thumbnail")),
                durationSec = o["duration"]?.jsonPrimitive?.longOrNull ?: 0,
                file = file.orEmpty(),
                key = file.orEmpty() + "#" + seen.merge(file.orEmpty(), 1, Int::plus),
            )
        }
    }

    suspend fun removeFromQueue(type: String, index: Int) = call("Playlist.Remove") {
        put("playlistid", if (type == "video") 1 else 0)
        put("position", index)
    }

    /**
     * Move [file] (seen at [from]) by [to] - [from] places. The server may have added or removed
     * items since the phone last looked, so find the file again first.
     * Kodi has no Playlist.Move, so walk the item step by step with adjacent swaps.
     */
    suspend fun moveInQueue(type: String, file: String, from: Int, to: Int) {
        val files = queue(type).map { it.file }
        val actual = files.indices.filter { files[it] == file }.minByOrNull { kotlin.math.abs(it - from) } ?: return
        val target = (to + actual - from).coerceIn(0, files.lastIndex)
        val step = if (target > actual) 1 else -1
        var i = actual
        while (i != target) {
            call("Playlist.Swap") {
                put("playlistid", if (type == "video") 1 else 0)
                put("position1", i)
                put("position2", i + step)
            }
            i += step
        }
    }

    // ---- Favourites and browsing

    suspend fun favourites(): List<Favourite> {
        val favs = call("Favourites.GetFavourites") {
            putJsonArray("properties") {
                listOf("window", "windowparameter", "thumbnail", "path").forEach { add(it) }
            }
        }.jsonObject["favourites"]
        if (favs == null || favs is JsonNull) return emptyList()
        return favs.jsonArray.map { el ->
            val o = el.jsonObject
            Favourite(
                title = KodiLabels.clean(o.str("title")),
                kind = when (o.str("type")) {
                    "media" -> FavouriteKind.Media
                    "window" -> FavouriteKind.Window
                    "script" -> FavouriteKind.Script
                    else -> FavouriteKind.Other
                },
                path = o.str("path"),
                window = o.str("window"),
                windowParameter = o.str("windowparameter"),
                thumbnail = imageUrl(o.str("thumbnail")),
            )
        }
    }

    suspend fun directory(path: String): List<DirEntry> {
        val files = call("Files.GetDirectory") {
            put("directory", path)
            put("media", "files")
            putJsonArray("properties") { add("title"); add("thumbnail"); add("file") }
        }.jsonObject["files"]
        if (files == null || files is JsonNull) return emptyList()
        return files.jsonArray.map { el ->
            val o = el.jsonObject
            DirEntry(
                label = KodiLabels.clean(o.str("title").orEmpty().ifBlank { o.str("label").orEmpty() }),
                file = o.str("file").orEmpty(),
                isDirectory = o.str("filetype") == "directory",
                thumbnail = imageUrl(o.str("thumbnail")),
            )
        }
    }

    suspend fun openFile(file: String) = call("Player.Open") { putJsonObject("item") { put("file", file) } }

    suspend fun activateWindow(window: String, parameter: String?) = call("GUI.ActivateWindow") {
        put("window", window)
        if (!parameter.isNullOrBlank()) putJsonArray("parameters") { add(parameter) }
    }

    suspend fun executeAddon(addonId: String) = call("Addons.ExecuteAddon") { put("addonid", addonId) }

    // ---- Remote

    suspend fun input(action: String) = call("Input.$action")
    suspend fun sendText(text: String) = call("Input.SendText") { put("text", text); put("done", true) }

    /** Kodi `image://…` artwork → an URL Kodi's web server serves (needs the same login). */
    fun imageUrl(kodiImage: String?): String? {
        if (kodiImage.isNullOrBlank()) return null
        return "${conn.kodiBase}/image/" + URLEncoder.encode(kodiImage, "UTF-8")
    }

    private fun JsonObject.str(key: String): String? =
        (this[key] as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull

    private fun JsonObject.int(key: String): Int? =
        (this[key] as? kotlinx.serialization.json.JsonPrimitive)?.intOrNull

    private fun JsonObject.toMs(): Long =
        ((int("hours") ?: 0) * 3600L + (int("minutes") ?: 0) * 60L + (int("seconds") ?: 0)) * 1000L +
            (int("milliseconds") ?: 0)
}
