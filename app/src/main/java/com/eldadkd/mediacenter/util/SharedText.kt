package com.eldadkd.mediacenter.util

/** What to do with text another app shared with us. */
sealed interface SharedText {
    /** A YouTube song or playlist: play it. */
    data class Link(val url: String) : SharedText

    /** Anything else: search for it. */
    data class Query(val text: String) : SharedText

    companion object {
        private val URL = Regex(
            """(?<![\w.@/-])(?:https?://)?(?:(?:www\.|m\.|music\.)?youtube\.com|youtu\.be)/\S+""",
            RegexOption.IGNORE_CASE,
        )
        private val VIDEO = Regex("""(?:youtu\.be/|/(?:shorts|live|embed)/|[?&]v=)([0-9A-Za-z_-]{11})(?![0-9A-Za-z_-])""", RegexOption.IGNORE_CASE)
        private val LIST = Regex("""[?&]list=([0-9A-Za-z_-]+)""")

        fun parse(raw: String?): SharedText? {
            val text = raw.orEmpty().trim().replace(Regex("""\s+"""), " ")
            if (text.isEmpty()) return null
            return URL.findAll(text).firstNotNullOfOrNull { playable(it.value) }?.let(::Link) ?: Query(text)
        }

        /** A song opened from inside a playlist carries both ids: the song is what was shared. */
        private fun playable(url: String): String? =
            VIDEO.find(url)?.let { "https://www.youtube.com/watch?v=${it.groupValues[1]}" }
                ?: LIST.find(url)?.let { "https://www.youtube.com/playlist?list=${it.groupValues[1]}" }
    }
}
