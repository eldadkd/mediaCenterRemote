package com.eldadkd.mediacenter.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.InfoItem
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.Page
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.playlist.PlaylistInfoItem
import org.schabi.newpipe.extractor.search.SearchExtractor
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.StreamInfoItem

enum class SearchFilter(val label: String, val contentFilter: String) {
    All("הכל", YoutubeSearchQueryHandlerFactory.ALL),
    Songs("שירים", YoutubeSearchQueryHandlerFactory.MUSIC_SONGS),
    Playlists("פלייליסטים", YoutubeSearchQueryHandlerFactory.PLAYLISTS),
}

/** YouTube search with NewPipeExtractor: no API key, no account. */
class YouTubeSearch(http: OkHttpClient) {

    init {
        NewPipe.init(OkHttpDownloader(http), Localization("he", "IL"), ContentCountry("IL"))
    }

    data class ResultPage(val items: List<YtResult>, val next: Page?, val suggestion: String?)

    private var extractor: SearchExtractor? = null

    suspend fun search(query: String, filter: SearchFilter): ResultPage = withContext(Dispatchers.IO) {
        val ex = ServiceList.YouTube.getSearchExtractor(query, listOf(filter.contentFilter), "")
        ex.fetchPage()
        extractor = ex
        val page = ex.initialPage
        val suggestion = runCatching { ex.searchSuggestion.takeIf { it.isNotBlank() } }.getOrNull()
        ResultPage(page.items.mapNotNull(::toResult), page.nextPage, suggestion)
    }

    suspend fun more(next: Page): ResultPage = withContext(Dispatchers.IO) {
        val ex = extractor ?: return@withContext ResultPage(emptyList(), null, null)
        val page = ex.getPage(next)
        ResultPage(page.items.mapNotNull(::toResult), page.nextPage, null)
    }

    suspend fun suggestions(query: String): List<String> = withContext(Dispatchers.IO) {
        runCatching { ServiceList.YouTube.suggestionExtractor.suggestionList(query) }.getOrDefault(emptyList())
    }

    private fun toResult(item: InfoItem): YtResult? {
        val thumb = item.thumbnails.maxByOrNull { it.width }?.url
        return when (item) {
            is StreamInfoItem -> YtResult(
                url = item.url,
                title = item.name,
                subtitle = item.uploaderName.orEmpty(),
                thumbnail = thumb,
                durationSec = item.duration,
                isPlaylist = false,
                songCount = 0,
            )
            is PlaylistInfoItem -> YtResult(
                url = item.url,
                title = item.name,
                subtitle = item.uploaderName.orEmpty(),
                thumbnail = thumb,
                durationSec = 0,
                isPlaylist = true,
                songCount = item.streamCount,
            )
            else -> null // channels
        }
    }
}

/** NewPipeExtractor's HTTP hook, on OkHttp. */
private class OkHttpDownloader(private val client: OkHttpClient) : Downloader() {
    override fun execute(request: Request): Response {
        val body = request.dataToSend()?.toRequestBody()
        val builder = okhttp3.Request.Builder()
            .url(request.url())
            .method(request.httpMethod(), body)
            .header("User-Agent", USER_AGENT)
        request.headers().forEach { (name, values) ->
            builder.removeHeader(name)
            values.forEach { builder.addHeader(name, it) }
        }
        client.newCall(builder.build()).execute().use { resp ->
            if (resp.code == 429) throw ReCaptchaException("YouTube asked for a captcha", request.url())
            return Response(
                resp.code,
                resp.message,
                resp.headers.toMultimap(),
                resp.body.string(),
                resp.request.url.toString(),
            )
        }
    }

    companion object {
        const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0"
    }
}
