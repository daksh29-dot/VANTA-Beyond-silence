package com.dakshdeep.bravemusic.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "favourites")
public class FavouriteEntity {
    @PrimaryKey
    @NonNull
    public String trackId;

    public long createdAt;

    public FavouriteEntity(@NonNull String trackId, long createdAt) {
        this.trackId = trackId;
        this.createdAt = createdAt;
    }
}
