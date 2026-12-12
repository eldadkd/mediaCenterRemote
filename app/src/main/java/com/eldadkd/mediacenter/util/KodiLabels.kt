package com.eldadkd.mediacenter.util

/** Kodi labels carry skin formatting like `[COLOR yellow]…[/COLOR]` and `[B]…[/B]`. The phone shows plain text. */
object KodiLabels {
    private val TAGS = Regex("""\[/?(?:B|I|UPPERCASE|LOWERCASE|CAPITALIZE|LIGHT|COLOR[^\]]*)]""", RegexOption.IGNORE_CASE)
    private val BREAK = Regex("""\[CR]""", RegexOption.IGNORE_CASE)

    fun clean(label: String?): String =
        label.orEmpty().replace(BREAK, " ").replace(TAGS, "").replace(Regex("""\s+"""), " ").trim()
}
