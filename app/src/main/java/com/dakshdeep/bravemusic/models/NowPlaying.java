package com.dakshdeep.bravemusic.models;

import android.graphics.Bitmap;
import android.media.session.PlaybackState;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.dakshdeep.bravemusic.playback.PlaybackSource;

public class NowPlaying {
    public final boolean isActive;
    @NonNull public final PlaybackSource.Type sourceType;
    @NonNull public final String sourceLabel;
    @NonNull public final String sourcePackage;
    @NonNull public final String mediaUri;
    @NonNull public final String title;
    @NonNull public final String artist;
    @NonNull public final String album;
    @Nullable public final Bitmap artwork;
    @NonNull public final String artworkUri;
    public final int playbackState;
    public final long positionMs;
    public final long durationMs;
    public final long lastPositionUpdateTime;
    public final float playbackSpeed;

    public final boolean canPlay;
    public final boolean canPause;
    public final boolean canSkipNext;
    public final boolean canSkipPrevious;
    public final boolean canSeek;
    public final boolean canShuffleRepeat;
    @Nullable public final String errorMessage;

    // Constructor preserved for External MediaSessionRepository compatibility
    public NowPlaying(
            boolean isActive,
            @Nullable String sourcePackage,
            @Nullable String title,
            @Nullable String artist,
            @Nullable String album,
            @Nullable Bitmap artwork,
            int playbackState,
            long positionMs,
            long durationMs,
            long lastPositionUpdateTime,
            float playbackSpeed,
            long supportedActions) {
        this(
                isActive,
                PlaybackSource.Type.EXTERNAL,
                sourcePackage != null && !sourcePackage.isEmpty() ? "External • Brave" : "Standby",
                sourcePackage,
                "",
                title,
                artist,
                album,
                artwork,
                "",
                playbackState,
                positionMs,
                durationMs,
                lastPositionUpdateTime,
                playbackSpeed,
                (supportedActions & PlaybackState.ACTION_PLAY) != 0
                        || (supportedActions & PlaybackState.ACTION_PLAY_PAUSE) != 0,
                (supportedActions & PlaybackState.ACTION_PAUSE) != 0
                        || (supportedActions & PlaybackState.ACTION_PLAY_PAUSE) != 0,
                (supportedActions & PlaybackState.ACTION_SKIP_TO_NEXT) != 0,
                (supportedActions & PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0,
                (supportedActions & PlaybackState.ACTION_SEEK_TO) != 0 && durationMs > 0,
                false,
                null
        );
    }

    public NowPlaying(
            boolean isActive,
            @NonNull PlaybackSource.Type sourceType,
            @Nullable String sourceLabel,
            @Nullable String sourcePackage,
            @Nullable String mediaUri,
            @Nullable String title,
            @Nullable String artist,
            @Nullable String album,
            @Nullable Bitmap artwork,
            @Nullable String artworkUri,
            int playbackState,
            long positionMs,
            long durationMs,
            long lastPositionUpdateTime,
            float playbackSpeed,
            boolean canPlay,
            boolean canPause,
            boolean canSkipNext,
            boolean canSkipPrevious,
            boolean canSeek,
            boolean canShuffleRepeat,
            @Nullable String errorMessage) {
        this.isActive = isActive;
        this.sourceType = sourceType;
        this.sourceLabel = sanitize(sourceLabel, "Standby");
        this.sourcePackage = sanitize(sourcePackage, "");
        this.mediaUri = sanitize(mediaUri, "");
        this.title = sanitize(title, "Unknown Title");
        this.artist = sanitize(artist, "Unknown Artist");
        this.album = sanitize(album, "");
        this.artwork = artwork;
        this.artworkUri = sanitize(artworkUri, "");
        this.playbackState = playbackState;
        this.positionMs = Math.max(0L, positionMs);
        this.durationMs = Math.max(0L, durationMs);
        this.lastPositionUpdateTime = lastPositionUpdateTime;
        this.playbackSpeed = playbackSpeed;
        this.canPlay = canPlay;
        this.canPause = canPause;
        this.canSkipNext = canSkipNext;
        this.canSkipPrevious = canSkipPrevious;
        this.canSeek = canSeek && this.durationMs > 0;
        this.canShuffleRepeat = canShuffleRepeat;
        this.errorMessage = errorMessage;
    }

    public static NowPlaying empty() {
        return new NowPlaying(
                false,
                PlaybackSource.Type.LOCAL,
                "Standby",
                "",
                "",
                "Ready to Play",
                "Play local tracks, direct streams, or open the in-app web player",
                "",
                null,
                "",
                PlaybackState.STATE_NONE,
                0L,
                0L,
                0L,
                0f,
                false,
                false,
                false,
                false,
                false,
                false,
                null
        );
    }

    public boolean isPlaying() {
        return playbackState == PlaybackState.STATE_PLAYING
                || playbackState == PlaybackState.STATE_BUFFERING;
    }

    @NonNull
    public String getTrackKey() {
        if (!mediaUri.isEmpty()) {
            return mediaUri;
        }
        return (title + "|" + artist).toLowerCase().trim();
    }

    @NonNull
    private static String sanitize(@Nullable String input, @NonNull String fallback) {
        if (input == null) return fallback;
        String trimmed = input.trim();
        return trimmed.isEmpty() ? fallback : trimmed;
    }
}
