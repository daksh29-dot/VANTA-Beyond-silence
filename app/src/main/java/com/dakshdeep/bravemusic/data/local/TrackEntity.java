package com.dakshdeep.bravemusic.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

@Entity(tableName = "tracks")
public class TrackEntity {
    @PrimaryKey
    @NonNull
    public String trackId;

    @NonNull
    public String title;

    @NonNull
    public String artist;

    @NonNull
    public String album;

    public long durationMs;

    @NonNull
    public String sourcePackage;

    public long lastObservedAt;

    @NonNull
    public String uri;

    @NonNull
    public String artworkUri;

    @NonNull
    public String sourceType;

    @Ignore
    public TrackEntity(@NonNull String trackId, @NonNull String title, @NonNull String artist,
                       @NonNull String album, long durationMs, @NonNull String sourcePackage,
                       long lastObservedAt) {
        this(trackId, title, artist, album, durationMs, sourcePackage, lastObservedAt, "", "", "EXTERNAL");
    }

    public TrackEntity(@NonNull String trackId, @NonNull String title, @NonNull String artist,
                       @NonNull String album, long durationMs, @NonNull String sourcePackage,
                       long lastObservedAt, @NonNull String uri, @NonNull String artworkUri,
                       @NonNull String sourceType) {
        this.trackId = trackId;
        this.title = title;
        this.artist = artist;
        this.album = album;
        this.durationMs = durationMs;
        this.sourcePackage = sourcePackage;
        this.lastObservedAt = lastObservedAt;
        this.uri = uri;
        this.artworkUri = artworkUri;
        this.sourceType = sourceType;
    }
}
