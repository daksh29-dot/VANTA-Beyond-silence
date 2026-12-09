package com.dakshdeep.bravemusic.data.local;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "bookmarks")
public class BookmarkEntity {
    @PrimaryKey(autoGenerate = true)
    public long bookmarkId;

    @NonNull
    public String url;

    @NonNull
    public String title;

    @NonNull
    public String subtitle;

    @NonNull
    public String category;

    public long createdAt;

    public BookmarkEntity(@NonNull String url, @NonNull String title, @NonNull String subtitle,
                          @NonNull String category, long createdAt) {
        this.url = url;
        this.title = title;
        this.subtitle = subtitle;
        this.category = category;
        this.createdAt = createdAt;
    }
}
