package com.dakshdeep.bravemusic.playback;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SourceRouterTest {

    @Test
    public void classifyInput_routesLocalDirectStreamAndWebCorrectly() {
        assertEquals(PlaybackSource.Type.LOCAL,
                SourceRouter.classifyInput("content://media/external/audio/media/42"));
        assertEquals(PlaybackSource.Type.DIRECT_STREAM,
                SourceRouter.classifyInput("https://cdn.example.com/track.mp3"));
        assertEquals(PlaybackSource.Type.DIRECT_STREAM,
                SourceRouter.classifyInput("https://stream.example.com/live.m3u8"));
        assertEquals(PlaybackSource.Type.WEB,
                SourceRouter.classifyInput("https://music.youtube.com/"));
    }

    @Test
    public void isDirectVideoUrl_detectsVideoExtensionsOnly() {
        assertTrue(SourceRouter.isDirectVideoUrl("https://example.com/video.mp4"));
        assertTrue(SourceRouter.isDirectVideoUrl("file:///storage/emulated/0/movie.mkv"));
        assertFalse(SourceRouter.isDirectVideoUrl("https://example.com/audio.mp3"));
    }

    @Test
    public void normalizeUrlOrSearch_upgradesHttpAndFormatsQueries() {
        assertEquals("https://music.youtube.com/",
                SourceRouter.normalizeUrlOrSearch(""));
        assertEquals("https://example.com/radio",
                SourceRouter.normalizeUrlOrSearch("http://example.com/radio"));
        assertEquals("https://soundcloud.com/discover",
                SourceRouter.normalizeUrlOrSearch("soundcloud.com/discover"));
        assertEquals("https://duckduckgo.com/?q=lofi+beats",
                SourceRouter.normalizeUrlOrSearch("lofi beats"));
    }
}
