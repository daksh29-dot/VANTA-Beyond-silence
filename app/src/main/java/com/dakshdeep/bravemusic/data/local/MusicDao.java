package com.dakshdeep.bravemusic.data.local;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;

import java.util.List;

@Dao
public interface MusicDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void upsertTrack(TrackEntity track);

    @Insert
    void insertHistory(HistoryEntity history);

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    void addFavourite(FavouriteEntity favourite);

    @Query("DELETE FROM favourites WHERE trackId = :trackId")
    void removeFavourite(String trackId);

    @Query("SELECT EXISTS(SELECT 1 FROM favourites WHERE trackId = :trackId)")
    LiveData<Boolean> isFavourite(String trackId);

    @Query("SELECT t.* FROM tracks t INNER JOIN listening_history h ON t.trackId = h.trackId GROUP BY t.trackId ORDER BY MAX(h.observedAt) DESC LIMIT 50")
    LiveData<List<TrackEntity>> getRecentHistory();

    @Query("SELECT t.* FROM tracks t INNER JOIN favourites f ON t.trackId = f.trackId ORDER BY f.createdAt DESC")
    LiveData<List<TrackEntity>> getFavourites();

    @Query("SELECT * FROM tracks WHERE title LIKE '%' || :query || '%' OR artist LIKE '%' || :query || '%' OR album LIKE '%' || :query || '%' ORDER BY lastObservedAt DESC LIMIT 40")
    LiveData<List<TrackEntity>> searchTracks(String query);

    @Query("SELECT t.* FROM tracks t INNER JOIN favourites f ON t.trackId = f.trackId WHERE t.title LIKE '%' || :query || '%' OR t.artist LIKE '%' || :query || '%' OR t.album LIKE '%' || :query || '%' ORDER BY f.createdAt DESC LIMIT 40")
    LiveData<List<TrackEntity>> searchFavourites(String query);

    @Query("SELECT t.* FROM tracks t INNER JOIN listening_history h ON t.trackId = h.trackId WHERE t.title LIKE '%' || :query || '%' OR t.artist LIKE '%' || :query || '%' OR t.album LIKE '%' || :query || '%' GROUP BY t.trackId ORDER BY MAX(h.observedAt) DESC LIMIT 40")
    LiveData<List<TrackEntity>> searchHistory(String query);

    @Query("DELETE FROM listening_history")
    void clearHistory();

    @Query("DELETE FROM favourites")
    void clearFavourites();

    @Query("DELETE FROM tracks")
    void clearTracks();

    // Playlists (M7)
    @Insert
    long insertPlaylist(PlaylistEntity playlist);

    @Query("UPDATE playlists SET name = :name, updatedAt = :updatedAt WHERE playlistId = :playlistId")
    void renamePlaylist(long playlistId, String name, long updatedAt);

    @Query("UPDATE playlists SET updatedAt = :updatedAt WHERE playlistId = :playlistId")
    void touchPlaylist(long playlistId, long updatedAt);

    @Query("DELETE FROM playlists WHERE playlistId = :playlistId")
    void deletePlaylist(long playlistId);

    @Query("DELETE FROM playlist_entries WHERE playlistId = :playlistId")
    void deletePlaylistEntries(long playlistId);

    @Query("SELECT * FROM playlists ORDER BY updatedAt DESC")
    LiveData<List<PlaylistEntity>> getAllPlaylists();

    @Query("SELECT * FROM playlists WHERE name LIKE '%' || :query || '%' ORDER BY updatedAt DESC LIMIT 20")
    LiveData<List<PlaylistEntity>> searchPlaylists(String query);

    @Insert
    void insertPlaylistEntry(PlaylistEntryEntity entry);

    @Query("DELETE FROM playlist_entries WHERE entryId = :entryId")
    void deletePlaylistEntry(long entryId);

    @Query("SELECT * FROM playlist_entries WHERE playlistId = :playlistId ORDER BY position ASC, addedAt ASC")
    LiveData<List<PlaylistEntryEntity>> getEntriesForPlaylist(long playlistId);

    @Query("SELECT COUNT(*) FROM playlist_entries WHERE playlistId = :playlistId")
    int getPlaylistEntryCountSync(long playlistId);

    @Query("SELECT * FROM playlist_entries WHERE playlistId = :playlistId ORDER BY position ASC, addedAt ASC")
    List<PlaylistEntryEntity> getEntriesForPlaylistSync(long playlistId);

    // Bookmarks & Browser History (M5)
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insertBookmark(BookmarkEntity bookmark);

    @Query("DELETE FROM bookmarks WHERE bookmarkId = :bookmarkId")
    void deleteBookmark(long bookmarkId);

    @Query("DELETE FROM bookmarks WHERE url = :url")
    void deleteBookmarkByUrl(String url);

    @Query("SELECT * FROM bookmarks ORDER BY createdAt DESC")
    LiveData<List<BookmarkEntity>> getAllBookmarks();

    @Query("SELECT EXISTS(SELECT 1 FROM bookmarks WHERE url = :url)")
    LiveData<Boolean> isBookmarked(String url);

    @Query("SELECT * FROM bookmarks WHERE title LIKE '%' || :query || '%' OR url LIKE '%' || :query || '%' OR category LIKE '%' || :query || '%' ORDER BY createdAt DESC LIMIT 25")
    LiveData<List<BookmarkEntity>> searchBookmarks(String query);

    @Query("SELECT COUNT(*) FROM bookmarks")
    int getBookmarkCountSync();

    @Insert
    void insertBrowserHistory(BrowserHistoryEntity entry);

    @Query("SELECT * FROM browser_history ORDER BY visitedAt DESC LIMIT 60")
    LiveData<List<BrowserHistoryEntity>> getBrowserHistory();

    @Query("DELETE FROM browser_history")
    void clearBrowserHistory();
}
