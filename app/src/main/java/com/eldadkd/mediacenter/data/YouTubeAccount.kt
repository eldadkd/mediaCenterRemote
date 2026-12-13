package com.eldadkd.mediacenter.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.security.MessageDigest

/**
 * The user's YouTube account, signed in through a WebView (see YouTubeLoginScreen).
 * Keeps the youtube.com cookies and calls YouTube's own web API (InnerTube) with them,
 * the way youtube.com does. Unofficial: YouTube can change it at any time.
 */
class YouTubeAccount(context: Context, private val http: OkHttpClient) {
    private val prefs = context.getSharedPreferences("youtube", Context.MODE_PRIVATE)
    private val _cookies = MutableStateFlow(prefs.getString("cookies", null))
    val loggedIn: Boolean get() = sapisid(_cookies.value) != null
    val cookies: StateFlow<String?> = _cookies.asStateFlow()

    fun saveCookies(cookies: String) {
        prefs.edit().putString("cookies", cookies).apply()
        _cookies.value = cookies
    }

    fun logout() {
        prefs.edit().remove("cookies").apply()
        _cookies.value = null
    }

    /** Music suggestions: the YouTube Music home page (songs, albums and playlists only). */
    suspend fun home(): List<YtResult> = YouTubeMusicParser.items(browse("FEmusic_home", music = true))

    /** The account's playlists (own and saved), Liked videos and Watch later first when present. */
    suspend fun playlists(): List<YtResult> = YouTubeBrowseParser.items(browse("FEplaylist_aggregation"))
        .filter { it.isPlaylist }

    private suspend fun browse(browseId: String, music: Boolean = false): JsonElement = withContext(Dispatchers.IO) {
        val origin = if (music) MUSIC_ORIGIN else ORIGIN
        val clientName = if (music) "WEB_REMIX" else "WEB"
        val clientVersion = if (music) MUSIC_CLIENT_VERSION else CLIENT_VERSION
        val cookies = _cookies.value ?: throw IllegalStateException("not logged in")
        val sapisid = sapisid(cookies) ?: throw IllegalStateException("not logged in")
        val body = buildJsonObject {
            putJsonObject("context") {
                putJsonObject("client") {
                    put("clientName", clientName)
                    put("clientVersion", clientVersion)
                    put("hl", "he")
                    put("gl", "IL")
                }
            }
            put("browseId", browseId)
        }.toString()
        val req = Request.Builder()
            .url("$origin/youtubei/v1/browse?prettyPrint=false")
            .post(body.toRequestBody("application/json".toMediaType()))
            .header("User-Agent", USER_AGENT)
            .header("Cookie", cookies)
            .header("Authorization", authHeader(sapisid, origin = origin))
            .header("Origin", origin)
            .header("X-Origin", origin)
            .header("X-Goog-AuthUser", "0")
            .header("X-Youtube-Client-Name", if (music) "67" else "1")
            .header("X-Youtube-Client-Version", clientVersion)
            .build()
        http.newCall(req).execute().use { resp ->
            if (resp.code == 401 || resp.code == 403) throw SignedOutException()
            if (!resp.isSuccessful) throw IllegalStateException("YouTube ${resp.code}")
            Json.parseToJsonElement(resp.body.string())
        }
    }

    class SignedOutException : Exception("signed out")

    companion object {
        const val ORIGIN = "https://www.youtube.com"
        const val CLIENT_VERSION = "2.20251201.01.00"
        const val MUSIC_ORIGIN = "https://music.youtube.com"
        const val MUSIC_CLIENT_VERSION = "1.20251201.01.00"
        const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0"

        fun sapisid(cookies: String?): String? = cookies?.split(";")
            ?.map { it.trim() }
            ?.firstOrNull { it.startsWith("SAPISID=") || it.startsWith("__Secure-3PAPISID=") }
            ?.substringAfter("=")
            ?.takeIf { it.isNotBlank() }

        /** youtube.com's own auth header: SHA-1 of "<time> <SAPISID> <origin>". */
        fun authHeader(sapisid: String, nowSec: Long = System.currentTimeMillis() / 1000, origin: String = ORIGIN): String {
            val hash = MessageDigest.getInstance("SHA-1").digest("$nowSec $sapisid $origin".toByteArray())
                .joinToString("") { "%02x".format(it) }
            return "SAPISIDHASH ${nowSec}_$hash"
        }
    }
}

/**
 * Pulls videos and playlists out of a YouTube browse response, wherever they sit in the tree.
 * Handles the old renderers (videoRenderer, gridPlaylistRenderer…) and the newer lockupViewModel.
 */
object YouTubeBrowseParser {

    fun items(root: JsonElement): List<YtResult> {
        val out = LinkedHashMap<String, YtResult>()
        walk(root) { key, o ->
            val r = when (key) {
                "videoRenderer", "gridVideoRenderer", "compactVideoRenderer" -> video(o)
                "playlistRenderer", "gridPlaylistRenderer", "compactPlaylistRenderer" -> playlist(o)
                "lockupViewModel" -> lockup(o)
                else -> null
            }
            if (r != null) out.putIfAbsent(r.url, r)
            r != null // don't look inside an item we already took
        }
        return out.values.toList()
    }

    internal fun walk(e: JsonElement, visit: (String, JsonObject) -> Boolean) {
        when (e) {
            is JsonObject -> for ((k, v) in e) {
                if (v is JsonObject && visit(k, v)) continue
                walk(v, visit)
            }
            is JsonArray -> e.forEach { walk(it, visit) }
            else -> Unit
        }
    }

    private fun video(o: JsonObject): YtResult? {
        val id = o.str("videoId") ?: return null
        return YtResult(
            url = "https://www.youtube.com/watch?v=$id",
            title = text(o["title"]) ?: return null,
            subtitle = text(o["ownerText"]) ?: text(o["shortBylineText"]) ?: text(o["longBylineText"]).orEmpty(),
            thumbnail = thumb(o["thumbnail"]),
            durationSec = parseDuration(text(o["lengthText"])),
            isPlaylist = false,
            songCount = 0,
        )
    }

    private fun playlist(o: JsonObject): YtResult? {
        val id = o.str("playlistId") ?: return null
        val thumbs = o["thumbnails"]?.let { (it as? JsonArray)?.firstOrNull() } ?: o["thumbnail"]
        return YtResult(
            url = "https://www.youtube.com/playlist?list=$id",
            title = text(o["title"]) ?: return null,
            subtitle = text(o["shortBylineText"]) ?: text(o["longBylineText"]).orEmpty(),
            thumbnail = thumb(thumbs),
            durationSec = 0,
            isPlaylist = true,
            songCount = parseCount(text(o["videoCountText"]) ?: text(o["videoCountShortText"]) ?: o.str("videoCount")),
        )
    }

    private fun lockup(o: JsonObject): YtResult? {
        val id = o.str("contentId") ?: return null
        val type = o.str("contentType").orEmpty()
        val meta = o.obj("metadata")?.obj("lockupMetadataViewModel") ?: return null
        val title = meta.obj("title")?.str("content") ?: return null
        val parts = mutableListOf<String>()
        walk(meta.obj("metadata") ?: JsonObject(emptyMap())) { key, v ->
            if (key == "text") v.str("content")?.let(parts::add)
            false
        }
        val badges = mutableListOf<String>()
        var image: String? = null
        walk(o["contentImage"] ?: JsonObject(emptyMap())) { key, v ->
            if (key == "thumbnailBadgeViewModel") v.str("text")?.let(badges::add)
            if (key == "image" && image == null) {
                image = (v["sources"] as? JsonArray)?.lastOrNull()?.let { (it as? JsonObject)?.str("url") }
            }
            false
        }
        return when {
            type.contains("PLAYLIST") || type.contains("PODCAST") -> YtResult(
                url = "https://www.youtube.com/playlist?list=$id",
                title = title,
                subtitle = parts.firstOrNull().orEmpty(),
                thumbnail = image,
                durationSec = 0,
                isPlaylist = true,
                songCount = parseCount(badges.firstOrNull()),
            )
            type.contains("VIDEO") -> YtResult(
                url = "https://www.youtube.com/watch?v=$id",
                title = title,
                subtitle = parts.firstOrNull().orEmpty(),
                thumbnail = image,
                durationSec = parseDuration(badges.firstOrNull()),
                isPlaylist = false,
                songCount = 0,
            )
            else -> null
        }
    }

    /** "3:45" / "1:02:03" → seconds; anything else → 0. */
    fun parseDuration(s: String?): Long {
        val parts = s?.trim()?.split(":") ?: return 0
        if (parts.size !in 2..3) return 0
        return parts.fold(0L) { acc, p -> acc * 60 + (p.trim().toLongOrNull() ?: return 0) }
    }

    /** "25 סרטונים" / "1,204 videos" → 25 / 1204. */
    fun parseCount(s: String?): Long = s?.filter { it.isDigit() }?.toLongOrNull() ?: 0

    internal fun text(e: JsonElement?): String? {
        val o = e as? JsonObject ?: return null
        o.str("simpleText")?.let { return it }
        o.str("content")?.let { return it }
        val runs = o["runs"] as? JsonArray ?: return null
        return runs.joinToString("") { (it as? JsonObject)?.str("text").orEmpty() }.ifBlank { null }
    }

    internal fun thumb(e: JsonElement?): String? {
        val list = (e as? JsonObject)?.get("thumbnails") as? JsonArray ?: return null
        val url = (list.lastOrNull() as? JsonObject)?.str("url") ?: return null
        return if (url.startsWith("//")) "https:$url" else url
    }

    internal fun JsonObject.obj(key: String) = this[key] as? JsonObject
    internal fun JsonObject.str(key: String) = (this[key] as? JsonPrimitive)?.contentOrNull
}

/** Pulls songs, albums and playlists out of a YouTube Music (WEB_REMIX) browse response. */
object YouTubeMusicParser {
    private val p = YouTubeBrowseParser

    fun items(root: JsonElement): List<YtResult> {
        val out = LinkedHashMap<String, YtResult>()
        p.walk(root) { key, o ->
            val r = when (key) {
                "musicTwoRowItemRenderer" -> twoRow(o)
                "musicResponsiveListItemRenderer" -> listItem(o)
                else -> null
            }
            if (r != null) out.putIfAbsent(r.url, r)
            key == "musicTwoRowItemRenderer" || key == "musicResponsiveListItemRenderer"
        }
        return out.values.toList()
    }

    /** A card: a song (watchEndpoint), a playlist (browseId VL…) or an album (its play button's playlist). */
    private fun twoRow(o: JsonObject): YtResult? = with(p) {
        val title = text(o["title"]) ?: return null
        val subtitle = text(o["subtitle"]).orEmpty()
        val thumb = thumb(o.obj("thumbnailRenderer")?.obj("musicThumbnailRenderer")?.get("thumbnail"))
        val nav = o.obj("navigationEndpoint")
        nav?.obj("watchEndpoint")?.str("videoId")?.let { id ->
            return song(id, title, subtitle, thumb)
        }
        val browseId = nav?.obj("browseEndpoint")?.str("browseId") ?: return null
        val playlistId = when {
            browseId.startsWith("VL") -> browseId.removePrefix("VL")
            browseId.startsWith("MPRE") -> firstString(o["thumbnailOverlay"], "playlistId")
            else -> null // artists, podcasts…
        } ?: return null
        if (playlistId.startsWith("RD") && !playlistId.startsWith("RDCLAK")) return null // personal radios
        YtResult(
            url = "https://www.youtube.com/playlist?list=$playlistId",
            title = title,
            subtitle = subtitle,
            thumbnail = thumb,
            durationSec = 0,
            isPlaylist = true,
            songCount = 0,
        )
    }

    /** A song row in a shelf ("Quick picks"). */
    private fun listItem(o: JsonObject): YtResult? = with(p) {
        val id = o.obj("playlistItemData")?.str("videoId") ?: return null
        val columns = (o["flexColumns"] as? JsonArray)?.map {
            text((it as? JsonObject)?.obj("musicResponsiveListItemFlexColumnRenderer")?.get("text"))
        }.orEmpty()
        val title = columns.firstOrNull() ?: return null
        val thumb = thumb(o.obj("thumbnail")?.obj("musicThumbnailRenderer")?.get("thumbnail"))
        song(id, title, columns.getOrNull(1).orEmpty(), thumb)
    }

    private fun song(id: String, title: String, subtitle: String, thumb: String?) = YtResult(
        url = "https://www.youtube.com/watch?v=$id",
        title = title,
        subtitle = subtitle,
        thumbnail = thumb,
        durationSec = 0,
        isPlaylist = false,
        songCount = 0,
    )

    private fun firstString(e: JsonElement?, key: String): String? {
        var found: String? = null
        p.walk(e ?: return null) { _, o ->
            if (found == null) found = with(p) { o.str(key) }
            found != null
        }
        return found
    }
}
