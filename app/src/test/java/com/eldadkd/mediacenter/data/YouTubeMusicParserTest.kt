package com.eldadkd.mediacenter.data

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class YouTubeMusicParserTest {
    private val json = """
    {"contents":[
      {"musicResponsiveListItemRenderer":{
        "playlistItemData":{"videoId":"song1"},
        "flexColumns":[
          {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Song"}]}}},
          {"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Artist"}]}}}]}},
      {"musicTwoRowItemRenderer":{"title":{"runs":[{"text":"Chill"}]},
        "navigationEndpoint":{"browseEndpoint":{"browseId":"VLRDCLAK5uy_abc"}}}},
      {"musicTwoRowItemRenderer":{"title":{"runs":[{"text":"Album"}]},
        "navigationEndpoint":{"browseEndpoint":{"browseId":"MPREb_x"}},
        "thumbnailOverlay":{"a":{"watchPlaylistEndpoint":{"playlistId":"OLAK5uy_album"}}}}},
      {"musicTwoRowItemRenderer":{"title":{"runs":[{"text":"Artist"}]},
        "navigationEndpoint":{"browseEndpoint":{"browseId":"UCartist"}}}},
      {"musicTwoRowItemRenderer":{"title":{"runs":[{"text":"My mix"}]},
        "navigationEndpoint":{"browseEndpoint":{"browseId":"VLRDTMAK5uy_mix"}}}}
    ]}
    """.trimIndent()

    @Test
    fun keepsSongsAlbumsAndPlaylistsOnly() {
        val items = YouTubeMusicParser.items(Json.parseToJsonElement(json))
        assertEquals(
            listOf(
                "https://www.youtube.com/watch?v=song1",
                "https://www.youtube.com/playlist?list=RDCLAK5uy_abc",
                "https://www.youtube.com/playlist?list=OLAK5uy_album",
            ),
            items.map { it.url },
        )
        assertEquals("Artist", items[0].subtitle)
    }
}
