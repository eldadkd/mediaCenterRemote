package com.eldadkd.mediacenter.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YouTubeIdsTest {
    @Test
    fun streamEntry() {
        val f = "http://127.0.0.1:5000/stream/dQw4w9WgXcQ/%D7%A2%D7%95%D7%A3%20%D7%92%D7%95%D7%96%D7%9C"
        assertEquals("dQw4w9WgXcQ", YouTubeIds.fromKodiFile(f))
        assertEquals("עוף גוזל", YouTubeIds.titleFromKodiFile(f))
    }

    @Test
    fun downloadedFile() {
        val f = "/tmp/ytm-Song name [a_b-c1234XY].mp3"
        assertEquals("a_b-c1234XY", YouTubeIds.fromKodiFile(f))
        assertEquals("Song name", YouTubeIds.titleFromKodiFile(f))
    }

    @Test
    fun otherFile() {
        assertNull(YouTubeIds.fromKodiFile("smb://nas/music/song.mp3"))
        assertNull(YouTubeIds.fromKodiFile(""))
    }

    @Test
    fun sharedText() {
        assertEquals(
            "https://youtu.be/dQw4w9WgXcQ?si=x",
            YouTubeIds.extractUrl("Check this https://youtu.be/dQw4w9WgXcQ?si=x out"),
        )
    }
}
