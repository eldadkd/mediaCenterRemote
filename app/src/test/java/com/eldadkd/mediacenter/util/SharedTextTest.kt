package com.eldadkd.mediacenter.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SharedTextTest {
    private val song = SharedText.Link("https://www.youtube.com/watch?v=dQw4w9WgXcQ")

    @Test
    fun songLinks() {
        listOf(
            "https://youtu.be/dQw4w9WgXcQ?si=x",
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            "https://m.youtube.com/watch?app=desktop&v=dQw4w9WgXcQ&t=10",
            "https://music.youtube.com/watch?v=dQw4w9WgXcQ&si=x",
            "https://youtube.com/shorts/dQw4w9WgXcQ?feature=share",
            "https://www.youtube.com/live/dQw4w9WgXcQ",
            "youtu.be/dQw4w9WgXcQ",
            "שיר יפה:\nhttps://youtu.be/dQw4w9WgXcQ. תקשיבו",
        ).forEach { assertEquals(it, song, SharedText.parse(it)) }
    }

    @Test
    fun songInsidePlaylistIsTheSong() {
        assertEquals(song, SharedText.parse("https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=PL123"))
    }

    @Test
    fun playlistLink() {
        assertEquals(
            SharedText.Link("https://www.youtube.com/playlist?list=PL12-_3"),
            SharedText.parse("https://youtube.com/playlist?list=PL12-_3&si=x"),
        )
    }

    @Test
    fun otherTextIsSearched() {
        assertEquals(SharedText.Query("עוף גוזל אריק איינשטיין"), SharedText.parse("  עוף גוזל\nאריק איינשטיין "))
        listOf(
            "https://open.spotify.com/track/1",
            "https://www.youtube.com/@channel",
            "https://notyoutube.com/watch?v=dQw4w9WgXcQ",
        ).forEach { assertEquals(SharedText.Query(it), SharedText.parse(it)) }
    }

    @Test
    fun nothingShared() {
        assertNull(SharedText.parse(null))
        assertNull(SharedText.parse(" \n"))
    }
}
