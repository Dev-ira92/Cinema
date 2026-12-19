package com.cinema.data.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CineSuClientTest {
    @Test fun buildsMovieManifestUrl() {
        assertEquals("https://cine.su/v1/stream/master/movie/11836.m3u8", CineSuClient.movieUrl("11836"))
    }

    @Test fun buildsTvEpisodeManifestUrl() {
        assertEquals("https://cine.su/v1/stream/master/tv/1399/2/4.m3u8", CineSuClient.tvUrl("1399", 2, 4))
    }

    @Test fun rejectsInvalidIdsAndEpisodeNumbers() {
        assertNull(CineSuClient.movieUrl("abc"))
        assertNull(CineSuClient.tvUrl("1399", 2, 0))
        assertNull(CineSuClient.tvUrl("1399", 100, 2))
    }
}
