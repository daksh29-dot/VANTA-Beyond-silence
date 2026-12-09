package com.dakshdeep.bravemusic.data.repository;

import android.Manifest;
import android.content.ContentUris;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.provider.MediaStore;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.dakshdeep.bravemusic.data.local.TrackEntity;
import com.dakshdeep.bravemusic.models.VideoItem;
import com.dakshdeep.bravemusic.playback.PlaybackSource;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LocalMediaScanner {

    private static volatile LocalMediaScanner instance;
    private final Context appContext;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private final MutableLiveData<List<TrackEntity>> localAudioTracks = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<List<VideoItem>> localVideos = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Boolean> hasAudioPermission = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> isScanning = new MutableLiveData<>(false);

    private LocalMediaScanner(@NonNull Context context) {
        this.appContext = context.getApplicationContext();
    }

    public static LocalMediaScanner getInstance(@NonNull Context context) {
        if (instance == null) {
            synchronized (LocalMediaScanner.class) {
                if (instance == null) {
                    instance = new LocalMediaScanner(context);
                }
            }
        }
        return instance;
    }

    @NonNull
    public static String getRequiredAudioPermission() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ? Manifest.permission.READ_MEDIA_AUDIO
                : Manifest.permission.READ_EXTERNAL_STORAGE;
    }

    @NonNull
    public static String getRequiredVideoPermission() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ? Manifest.permission.READ_MEDIA_VIDEO
                : Manifest.permission.READ_EXTERNAL_STORAGE;
    }

    public boolean isAudioPermissionGranted() {
        return ContextCompat.checkSelfPermission(appContext, getRequiredAudioPermission())
                == PackageManager.PERMISSION_GRANTED;
    }

    public boolean isVideoPermissionGranted() {
        return ContextCompat.checkSelfPermission(appContext, getRequiredVideoPermission())
                == PackageManager.PERMISSION_GRANTED;
    }

    public LiveData<List<TrackEntity>> getLocalAudioTracks() {
        return localAudioTracks;
    }

    public LiveData<List<VideoItem>> getLocalVideos() {
        return localVideos;
    }

    public LiveData<Boolean> getHasAudioPermission() {
        return hasAudioPermission;
    }

    public LiveData<Boolean> getIsScanning() {
        return isScanning;
    }

    public void refreshAll() {
        boolean audioGranted = isAudioPermissionGranted();
        hasAudioPermission.postValue(audioGranted);
        boolean videoGranted = isVideoPermissionGranted();

        if (!audioGranted && !videoGranted) {
            localAudioTracks.postValue(new ArrayList<>());
            localVideos.postValue(new ArrayList<>());
            return;
        }

        isScanning.postValue(true);
        executor.execute(() -> {
            try {
                if (audioGranted) {
                    localAudioTracks.postValue(scanAudio());
                } else {
                    localAudioTracks.postValue(new ArrayList<>());
                }
                if (videoGranted) {
                    localVideos.postValue(scanVideos());
                } else {
                    localVideos.postValue(new ArrayList<>());
                }
            } finally {
                isScanning.postValue(false);
            }
        });
    }

    private List<TrackEntity> scanAudio() {
        List<TrackEntity> results = new ArrayList<>();
        Uri collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
        String[] projection = {
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.DURATION,
                MediaStore.Audio.Media.IS_MUSIC
        };
        String selection = MediaStore.Audio.Media.DURATION + " >= 5000";
        String sortOrder = MediaStore.Audio.Media.DATE_ADDED + " DESC";

        try (Cursor cursor = appContext.getContentResolver().query(
                collection, projection, selection, null, sortOrder)) {
            if (cursor == null) return results;

            int idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID);
            int titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE);
            int artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST);
            int albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM);
            int albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID);
            int durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION);
            int isMusicCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.IS_MUSIC);

            Uri albumArtBase = Uri.parse("content://media/external/audio/albumart");
            long now = System.currentTimeMillis();

            while (cursor.moveToNext()) {
                int isMusic = cursor.getInt(isMusicCol);
                long duration = cursor.getLong(durationCol);
                if (isMusic == 0 && duration < 30_000L) continue;

                long id = cursor.getLong(idCol);
                String title = safe(cursor.getString(titleCol), "Unknown Track");
                String artist = safe(cursor.getString(artistCol), "Unknown Artist");
                if ("<unknown>".equalsIgnoreCase(artist)) artist = "Unknown Artist";
                String album = safe(cursor.getString(albumCol), "");
                long albumId = cursor.getLong(albumIdCol);

                Uri contentUri = ContentUris.withAppendedId(collection, id);
                String artworkUri = albumId > 0
                        ? ContentUris.withAppendedId(albumArtBase, albumId).toString()
                        : "";

                results.add(new TrackEntity(
                        contentUri.toString(),
                        title,
                        artist,
                        album,
                        duration,
                        appContext.getPackageName(),
                        now,
                        contentUri.toString(),
                        artworkUri,
                        PlaybackSource.Type.LOCAL.name()
                ));
            }
        } catch (Exception ignored) {
        }
        return results;
    }

    private List<VideoItem> scanVideos() {
        List<VideoItem> results = new ArrayList<>();
        Uri collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI;
        String[] projection = {
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.TITLE,
                MediaStore.Video.Media.DURATION,
                MediaStore.Video.Media.SIZE
        };
        String sortOrder = MediaStore.Video.Media.DATE_ADDED + " DESC";

        try (Cursor cursor = appContext.getContentResolver().query(
                collection, projection, null, null, sortOrder)) {
            if (cursor == null) return results;

            int idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID);
            int titleCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE);
            int durationCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION);
            int sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE);

            while (cursor.moveToNext()) {
                long id = cursor.getLong(idCol);
                String title = safe(cursor.getString(titleCol), "Video");
                long duration = cursor.getLong(durationCol);
                long size = cursor.getLong(sizeCol);
                Uri contentUri = ContentUris.withAppendedId(collection, id);
                results.add(new VideoItem(
                        String.valueOf(id),
                        contentUri.toString(),
                        title,
                        duration,
                        size
                ));
            }
        } catch (Exception ignored) {
        }
        return results;
    }

    @NonNull
    private static String safe(String val, @NonNull String fallback) {
        if (val == null) return fallback;
        String trimmed = val.trim();
        return trimmed.isEmpty() ? fallback : trimmed;
    }
}
