package com.dakshdeep.bravemusic.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "browser_history")
public class BrowserHistoryEntity {
    @PrimaryKey(autoGenerate = true)
    public long historyId;

    @NonNull
    public String url;

    @NonNull
    public String title;

    public long visitedAt;

    public BrowserHistoryEntity(@NonNull String url, @NonNull String title, long visitedAt) {
        this.url = url;
        this.title = title;
        this.visitedAt = visitedAt;
    }
}
