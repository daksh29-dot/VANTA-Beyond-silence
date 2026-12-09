package com.dakshdeep.bravemusic.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "listening_history")
public class HistoryEntity {
    @PrimaryKey(autoGenerate = true)
    public long historyId;

    @NonNull
    public String trackId;

    public long observedAt;

    public HistoryEntity(@NonNull String trackId, long observedAt) {
        this.trackId = trackId;
        this.observedAt = observedAt;
    }
}
