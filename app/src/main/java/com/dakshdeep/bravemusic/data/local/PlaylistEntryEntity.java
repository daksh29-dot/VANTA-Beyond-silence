package com.dakshdeep.bravemusic.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "playlist_entries")
public class PlaylistEntryEntity {
    @PrimaryKey(autoGenerate = true)
    public long entryId;

    public long playlistId;

    @NonNull
    public String trackId;

    @NonNull
    public String title;

    @NonNull
    public String artist;

    @NonNull
    public String album;

    @NonNull
    public String uri;

    @NonNull
    public String artworkUri;

    public long durationMs;

    @NonNull
    public String sourceType;

    public int position;
    public long addedAt;

    public PlaylistEntryEntity(long playlistId, @NonNull String trackId, @NonNull String title,
                               @NonNull String artist, @NonNull String album, @NonNull String uri,
                               @NonNull String artworkUri, long durationMs, @NonNull String sourceType,
                               int position, long addedAt) {
        this.playlistId = playlistId;
        this.trackId = trackId;
        this.title = title;
        this.artist = artist;
        this.album = album;
        this.uri = uri;
        this.artworkUri = artworkUri;
        this.durationMs = durationMs;
        this.sourceType = sourceType;
        this.position = position;
        this.addedAt = addedAt;
    }
}
