package com.dakshdeep.bravemusic.models;

import androidx.annotation.NonNull;

public class VideoItem {
    @NonNull public final String id;
    @NonNull public final String uri;
    @NonNull public final String title;
    public final long durationMs;
    public final long sizeBytes;

    public VideoItem(@NonNull String id, @NonNull String uri, @NonNull String title,
                     long durationMs, long sizeBytes) {
        this.id = id;
        this.uri = uri;
        this.title = title;
        this.durationMs = durationMs;
        this.sizeBytes = sizeBytes;
    }
}
