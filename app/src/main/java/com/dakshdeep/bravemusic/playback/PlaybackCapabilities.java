package com.dakshdeep.bravemusic.playback;

public class PlaybackCapabilities {
    public final boolean canPlay;
    public final boolean canPause;
    public final boolean canSkipNext;
    public final boolean canSkipPrevious;
    public final boolean canSeek;
    public final boolean canShuffleRepeat;
    public final boolean canManageQueue;

    public PlaybackCapabilities(
            boolean canPlay,
            boolean canPause,
            boolean canSkipNext,
            boolean canSkipPrevious,
            boolean canSeek,
            boolean canShuffleRepeat,
            boolean canManageQueue) {
        this.canPlay = canPlay;
        this.canPause = canPause;
        this.canSkipNext = canSkipNext;
        this.canSkipPrevious = canSkipPrevious;
        this.canSeek = canSeek;
        this.canShuffleRepeat = canShuffleRepeat;
        this.canManageQueue = canManageQueue;
    }

    public static PlaybackCapabilities none() {
        return new PlaybackCapabilities(false, false, false, false, false, false, false);
    }

    public static PlaybackCapabilities nativeFull(boolean seekable, boolean hasQueueNav) {
        return new PlaybackCapabilities(true, true, hasQueueNav, hasQueueNav, seekable, true, true);
    }
}
