package com.dakshdeep.bravemusic.data.repository;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.lifecycle.LiveData;

import com.dakshdeep.bravemusic.data.local.AppDatabase;
import com.dakshdeep.bravemusic.data.local.BookmarkEntity;
import com.dakshdeep.bravemusic.data.local.BrowserHistoryEntity;
import com.dakshdeep.bravemusic.data.local.FavouriteEntity;
import com.dakshdeep.bravemusic.data.local.HistoryEntity;
import com.dakshdeep.bravemusic.data.local.MusicDao;
import com.dakshdeep.bravemusic.data.local.PlaylistEntity;
import com.dakshdeep.bravemusic.data.local.PlaylistEntryEntity;
import com.dakshdeep.bravemusic.data.local.TrackEntity;
import com.dakshdeep.bravemusic.models.NowPlaying;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LibraryRepository {

    private static volatile LibraryRepository instance;
    private final MusicDao musicDao;
    private final PreferenceManager preferenceManager;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private LibraryRepository(@NonNull Context context) {
        Context app = context.getApplicationContext();
        this.musicDao = AppDatabase.getInstance(app).musicDao();
        this.preferenceManager = new PreferenceManager(app);
        seedDefaultsIfNeeded();
    }

    public static LibraryRepository getInstance(@NonNull Context context) {
        if (instance == null) {
            synchronized (LibraryRepository.class) {
                if (instance == null) {
                    instance = new LibraryRepository(context);
                }
            }
        }
        return instance;
    }

    private void seedDefaultsIfNeeded() {
        if (preferenceManager.isDefaultsSeeded()) return;
        executor.execute(() -> {
            if (preferenceManager.isDefaultsSeeded()) return;
            long now = System.currentTimeMillis();
            if (musicDao.getBookmarkCountSync() == 0) {
                musicDao.insertBookmark(new BookmarkEntity(
                        "https://music.youtube.com/",
                        "YouTube Music",
                        "Stream music & mixes inside the app",
                        "Streaming",
                        now
                ));
                musicDao.insertBookmark(new BookmarkEntity(
                        "https://soundcloud.com/",
                        "SoundCloud",
                        "Independent artists, DJ sets & remixes",
                        "Discovery",
                        now - 1000
                ));
                musicDao.insertBookmark(new BookmarkEntity(
                        "https://www.jamendo.com/start",
                        "Jamendo Music",
                        "Free independent tracks & curated stations",
                        "Free Music",
                        now - 2000
                ));
                musicDao.insertBookmark(new BookmarkEntity(
                        "https://radioparadise.com/",
                        "Radio Paradise",
                        "Listener-supported eclectic radio",
                        "Live Radio",
                        now - 3000
                ));
                musicDao.insertBookmark(new BookmarkEntity(
                        "https://archive.org/details/audio",
                        "Internet Archive Audio",
                        "Live concerts, podcasts & public domain audio",
                        "Archive",
                        now - 4000
                ));
                musicDao.insertBookmark(new BookmarkEntity(
                        "https://bandcamp.com/",
                        "Bandcamp",
                        "Explore albums & independent labels",
                        "Indie",
                        now - 5000
                ));
            }
            preferenceManager.setDefaultsSeeded(true);
        });
    }

    public void recordTrackPlay(@NonNull NowPlaying snapshot) {
        executor.execute(() -> {
            long now = System.currentTimeMillis();
            String id = snapshot.getTrackKey();
            TrackEntity track = new TrackEntity(
                    id,
                    snapshot.title,
                    snapshot.artist,
                    snapshot.album,
                    snapshot.durationMs,
                    snapshot.sourcePackage,
                    now,
                    snapshot.mediaUri,
                    snapshot.artworkUri,
                    snapshot.sourceType.name()
            );
            musicDao.upsertTrack(track);
            musicDao.insertHistory(new HistoryEntity(id, now));
        });
    }

    public void toggleFavourite(@NonNull NowPlaying snapshot, boolean currentlyFav) {
        executor.execute(() -> {
            String id = snapshot.getTrackKey();
            long now = System.currentTimeMillis();
            musicDao.upsertTrack(new TrackEntity(
                    id, snapshot.title, snapshot.artist, snapshot.album,
                    snapshot.durationMs, snapshot.sourcePackage, now,
                    snapshot.mediaUri, snapshot.artworkUri, snapshot.sourceType.name()
            ));
            if (currentlyFav) {
                musicDao.removeFavourite(id);
            } else {
                musicDao.addFavourite(new FavouriteEntity(id, now));
            }
        });
    }

    public void toggleFavouriteTrack(@NonNull TrackEntity track, boolean add) {
        executor.execute(() -> {
            musicDao.upsertTrack(track);
            if (add) {
                musicDao.addFavourite(new FavouriteEntity(track.trackId, System.currentTimeMillis()));
            } else {
                musicDao.removeFavourite(track.trackId);
            }
        });
    }

    public void removeFavourite(@NonNull String trackId) {
        executor.execute(() -> musicDao.removeFavourite(trackId));
    }

    public LiveData<Boolean> isFavourite(@NonNull String trackId) {
        return musicDao.isFavourite(trackId);
    }

    public LiveData<List<TrackEntity>> getRecentHistory() {
        return musicDao.getRecentHistory();
    }

    public LiveData<List<TrackEntity>> getFavourites() {
        return musicDao.getFavourites();
    }

    public LiveData<List<TrackEntity>> searchTracks(@NonNull String query) {
        return musicDao.searchTracks(query);
    }

    public LiveData<List<TrackEntity>> searchFavourites(@NonNull String query) {
        return musicDao.searchFavourites(query);
    }

    public LiveData<List<TrackEntity>> searchHistory(@NonNull String query) {
        return musicDao.searchHistory(query);
    }

    // Playlists
    public LiveData<List<PlaylistEntity>> getAllPlaylists() {
        return musicDao.getAllPlaylists();
    }

    public LiveData<List<PlaylistEntity>> searchPlaylists(@NonNull String query) {
        return musicDao.searchPlaylists(query);
    }

    public LiveData<List<PlaylistEntryEntity>> getPlaylistEntries(long playlistId) {
        return musicDao.getEntriesForPlaylist(playlistId);
    }

    public void createPlaylist(@NonNull String name) {
        executor.execute(() -> {
            long now = System.currentTimeMillis();
            musicDao.insertPlaylist(new PlaylistEntity(name.trim(), now, now));
        });
    }

    public void renamePlaylist(long playlistId, @NonNull String name) {
        executor.execute(() -> musicDao.renamePlaylist(playlistId, name.trim(), System.currentTimeMillis()));
    }

    public void deletePlaylist(long playlistId) {
        executor.execute(() -> {
            musicDao.deletePlaylistEntries(playlistId);
            musicDao.deletePlaylist(playlistId);
        });
    }

    public void addTrackToPlaylist(long playlistId, @NonNull TrackEntity track) {
        executor.execute(() -> {
            int pos = musicDao.getPlaylistEntryCountSync(playlistId);
            musicDao.insertPlaylistEntry(new PlaylistEntryEntity(
                    playlistId,
                    track.trackId,
                    track.title,
                    track.artist,
                    track.album,
                    track.uri,
                    track.artworkUri,
                    track.durationMs,
                    track.sourceType,
                    pos,
                    System.currentTimeMillis()
            ));
            musicDao.touchPlaylist(playlistId, System.currentTimeMillis());
        });
    }

    public void addNowPlayingToPlaylist(long playlistId, @NonNull NowPlaying np) {
        executor.execute(() -> {
            int pos = musicDao.getPlaylistEntryCountSync(playlistId);
            musicDao.insertPlaylistEntry(new PlaylistEntryEntity(
                    playlistId,
                    np.getTrackKey(),
                    np.title,
                    np.artist,
                    np.album,
                    np.mediaUri,
                    np.artworkUri,
                    np.durationMs,
                    np.sourceType.name(),
                    pos,
                    System.currentTimeMillis()
            ));
            musicDao.touchPlaylist(playlistId, System.currentTimeMillis());
        });
    }

    public void removePlaylistEntry(long entryId) {
        executor.execute(() -> musicDao.deletePlaylistEntry(entryId));
    }

    // Bookmarks & Browser History
    public LiveData<List<BookmarkEntity>> getAllBookmarks() {
        return musicDao.getAllBookmarks();
    }

    public LiveData<Boolean> isBookmarked(@NonNull String url) {
        return musicDao.isBookmarked(url);
    }

    public LiveData<List<BookmarkEntity>> searchBookmarks(@NonNull String query) {
        return musicDao.searchBookmarks(query);
    }

    public void addBookmark(@NonNull String url, @NonNull String title, @NonNull String subtitle, @NonNull String category) {
        executor.execute(() -> musicDao.insertBookmark(
                new BookmarkEntity(url, title, subtitle, category, System.currentTimeMillis())
        ));
    }

    public void removeBookmarkByUrl(@NonNull String url) {
        executor.execute(() -> musicDao.deleteBookmarkByUrl(url));
    }

    public void removeBookmark(long bookmarkId) {
        executor.execute(() -> musicDao.deleteBookmark(bookmarkId));
    }

    public void recordBrowserVisit(@NonNull String url, @NonNull String title) {
        if (!preferenceManager.isBrowserHistoryEnabled()) return;
        executor.execute(() -> musicDao.insertBrowserHistory(
                new BrowserHistoryEntity(url, title, System.currentTimeMillis())
        ));
    }

    public LiveData<List<BrowserHistoryEntity>> getBrowserHistory() {
        return musicDao.getBrowserHistory();
    }

    public void clearBrowserHistory() {
        executor.execute(musicDao::clearBrowserHistory);
    }

    public void clearHistoryOnly() {
        executor.execute(musicDao::clearHistory);
    }

    public void clearAllLocalData() {
        executor.execute(() -> {
            musicDao.clearHistory();
            musicDao.clearFavourites();
            musicDao.clearTracks();
            musicDao.clearBrowserHistory();
        });
    }
}
