package com.dakshdeep.bravemusic.playback;

import androidx.annotation.NonNull;

public class PlaybackSource {

    public enum Type {
        LOCAL,
        DIRECT_STREAM,
        WEB,
        EXTERNAL
    }

    @NonNull public final Type type;
    @NonNull public final String reference;
    @NonNull public final String label;

    public PlaybackSource(@NonNull Type type, @NonNull String reference, @NonNull String label) {
        this.type = type;
        this.reference = reference;
        this.label = label;
    }

    public static PlaybackSource local(@NonNull String uri) {
        return new PlaybackSource(Type.LOCAL, uri, "On Device");
    }

    public static PlaybackSource directStream(@NonNull String url) {
        return new PlaybackSource(Type.DIRECT_STREAM, url, "Direct Stream");
    }

    public static PlaybackSource web(@NonNull String url) {
        return new PlaybackSource(Type.WEB, url, "In-App Web");
    }

    public static PlaybackSource external(@NonNull String packageName) {
        return new PlaybackSource(Type.EXTERNAL, packageName, "External • Brave");
    }
}
