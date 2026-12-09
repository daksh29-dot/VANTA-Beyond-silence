package com.dakshdeep.bravemusic.models;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class NowPlayingTest {

    @Test
    public void empty_returnsInactiveStandbySnapshot() {
        NowPlaying np = NowPlaying.empty();
        assertFalse(np.isActive);
        assertFalse(np.isPlaying());
        assertFalse(np.canSeek);
        assertEquals("Standby", np.sourceLabel);
    }

    @Test
    public void getTrackKey_prefersMediaUriWhenPresent() {
        NowPlaying np = new NowPlaying(
                true,
                com.dakshdeep.bravemusic.playback.PlaybackSource.Type.LOCAL,
                "Native • On Device",
                "com.dakshdeep.bravemusic",
                "content://media/external/audio/media/99",
                "Midnight",
                "Artist",
                "Album",
                null,
                "",
                android.media.session.PlaybackState.STATE_PLAYING,
                1000L,
                120000L,
                0L,
                1.0f,
                true, true, true, true, true, true, null
        );
        assertEquals("content://media/external/audio/media/99", np.getTrackKey());
        assertTrue(np.canSeek);
    }
}
