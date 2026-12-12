package com.eldadkd.mediacenter.util

/**
 * Finds the YouTube video id in a Kodi playlist entry made by osmc-yt-service:
 * `http://127.0.0.1:5000/stream/<id>/<title>` (stream mode) or
 * `.../ytm-<title> [<id>].mp3` (download and party mode).
 */
object YouTubeIds {
    private val STREAM = Regex("""/stream/([0-9A-Za-z_-]{11})(?:/|$)""")
    private val FILE = Regex("""\[([0-9A-Za-z_-]{11})]\.mp3$""")

    fun fromKodiFile(file: String?): String? {
        if (file.isNullOrBlank()) return null
        val decoded = try {
            java.net.URLDecoder.decode(file.replace("+", "%2B"), "UTF-8")
        } catch (_: IllegalArgumentException) {
            file
        }
        return STREAM.find(decoded)?.groupValues?.get(1) ?: FILE.find(decoded)?.groupValues?.get(1)
    }

    fun thumbnail(id: String): String = "https://i.ytimg.com/vi/$id/hqdefault.jpg"

    /** Title from a stream entry's path (Kodi often reports only the file). */
    fun titleFromKodiFile(file: String?): String? {
        if (file.isNullOrBlank()) return null
        val decoded = try {
            java.net.URLDecoder.decode(file.replace("+", "%2B"), "UTF-8")
        } catch (_: IllegalArgumentException) {
            file
        }
        STREAM.find(decoded)?.let { m ->
            val rest = decoded.substring(m.range.last + 1)
            return rest.ifBlank { null }
        }
        Regex("""ytm-(.*) \[[0-9A-Za-z_-]{11}]\.mp3$""").find(decoded)?.let { return it.groupValues[1] }
        return null
    }

    /** True for youtube.com / youtu.be / music.youtube.com links. */
    fun isYouTubeUrl(text: String): Boolean =
        Regex("""https?://(www\.|m\.|music\.)?(youtube\.com|youtu\.be)/\S+""").containsMatchIn(text)

    fun extractUrl(text: String): String? =
        Regex("""https?://(www\.|m\.|music\.)?(youtube\.com|youtu\.be)/\S+""").find(text)?.value
}
