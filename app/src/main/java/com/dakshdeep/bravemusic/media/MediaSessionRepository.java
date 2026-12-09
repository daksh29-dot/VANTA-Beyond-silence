package com.dakshdeep.bravemusic.media;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.dakshdeep.bravemusic.data.repository.LibraryRepository;
import com.dakshdeep.bravemusic.models.NowPlaying;

import java.util.ArrayList;
import java.util.List;

public class MediaSessionRepository {

    private static final String TAG = "MediaSessionRepo";
    private static volatile MediaSessionRepository instance;

    private final Context appContext;
    private final MediaSessionManager sessionManager;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final LibraryRepository libraryRepository;

    private final MutableLiveData<NowPlaying> nowPlayingLiveData = new MutableLiveData<>(NowPlaying.empty());
    private final MutableLiveData<Boolean> permissionGrantedLiveData = new MutableLiveData<>(false);
    private final MutableLiveData<List<MediaController>> ambiguousSessionsLiveData = new MutableLiveData<>(new ArrayList<>());

    @Nullable private MediaController activeController;
    private boolean isListenerRegistered = false;
    private String lastLoggedTrackKey = "";

    private final MediaSessionManager.OnActiveSessionsChangedListener sessionsChangedListener =
            this::onActiveSessionsChanged;

    private final MediaController.Callback controllerCallback = new MediaController.Callback() {
        @Override
        public void onPlaybackStateChanged(@Nullable PlaybackState state) {
            publishCurrentState();
        }

        @Override
        public void onMetadataChanged(@Nullable MediaMetadata metadata) {
            publishCurrentState();
        }

        @Override
        public void onSessionDestroyed() {
            clearActiveController();
            refreshSessions();
        }
    };

    private MediaSessionRepository(@NonNull Context context) {
        this.appContext = context.getApplicationContext();
        this.sessionManager = (MediaSessionManager) appContext.getSystemService(Context.MEDIA_SESSION_SERVICE);
        this.libraryRepository = LibraryRepository.getInstance(appContext);
    }

    public static MediaSessionRepository getInstance(@NonNull Context context) {
        if (instance == null) {
            synchronized (MediaSessionRepository.class) {
                if (instance == null) {
                    instance = new MediaSessionRepository(context);
                }
            }
        }
        return instance;
    }

    public LiveData<NowPlaying> getNowPlaying() {
        return nowPlayingLiveData;
    }

    public LiveData<Boolean> getPermissionGranted() {
        return permissionGrantedLiveData;
    }

    public LiveData<List<MediaController>> getAmbiguousSessions() {
        return ambiguousSessionsLiveData;
    }

    public void checkPermissionAndRefresh() {
        boolean granted = MediaAccessService.isNotificationAccessEnabled(appContext);
        permissionGrantedLiveData.postValue(granted);

        if (!granted) {
            onPermissionRevoked();
            return;
        }

        registerSessionListenerIfNeeded();
        refreshSessions();
    }

    private void registerSessionListenerIfNeeded() {
        if (isListenerRegistered || sessionManager == null) return;
        try {
            ComponentName component = MediaAccessService.getComponentName(appContext);
            sessionManager.addOnActiveSessionsChangedListener(sessionsChangedListener, component, mainHandler);
            isListenerRegistered = true;
        } catch (SecurityException e) {
            Log.w(TAG, "SecurityException registering session listener", e);
            onPermissionRevoked();
        }
    }

    public void refreshSessions() {
        if (sessionManager == null || !MediaAccessService.isNotificationAccessEnabled(appContext)) {
            onPermissionRevoked();
            return;
        }
        try {
            ComponentName component = MediaAccessService.getComponentName(appContext);
            List<MediaController> controllers = sessionManager.getActiveSessions(component);
            onActiveSessionsChanged(controllers);
        } catch (SecurityException e) {
            Log.w(TAG, "SecurityException querying active sessions", e);
            onPermissionRevoked();
        }
    }

    public void onPermissionRevoked() {
        if (isListenerRegistered && sessionManager != null) {
            try {
                sessionManager.removeOnActiveSessionsChangedListener(sessionsChangedListener);
            } catch (Exception ignored) {
            }
            isListenerRegistered = false;
        }
        permissionGrantedLiveData.postValue(false);
        clearActiveController();
    }

    private void onActiveSessionsChanged(@Nullable List<MediaController> controllers) {
        if (controllers == null || controllers.isEmpty()) {
            ambiguousSessionsLiveData.postValue(new ArrayList<>());
            clearActiveController();
            return;
        }

        List<MediaController> braveControllers = new ArrayList<>();
        for (MediaController controller : controllers) {
            if (BrowserLauncher.SUPPORTED_BRAVE_PACKAGES.contains(controller.getPackageName())) {
                braveControllers.add(controller);
            }
        }

        if (braveControllers.isEmpty()) {
            ambiguousSessionsLiveData.postValue(new ArrayList<>());
            clearActiveController();
            return;
        }

        ambiguousSessionsLiveData.postValue(braveControllers.size() > 1 ? braveControllers : new ArrayList<>());

        // Deterministic selection: prefer actively playing session, else keep current if still valid, else first
        MediaController selected = null;
        for (MediaController c : braveControllers) {
            PlaybackState ps = c.getPlaybackState();
            if (ps != null && (ps.getState() == PlaybackState.STATE_PLAYING
                    || ps.getState() == PlaybackState.STATE_BUFFERING)) {
                selected = c;
                break;
            }
        }

        if (selected == null && activeController != null) {
            for (MediaController c : braveControllers) {
                if (c.getSessionToken().equals(activeController.getSessionToken())) {
                    selected = c;
                    break;
                }
            }
        }

        if (selected == null) {
            selected = braveControllers.get(0);
        }

        selectController(selected);
    }

    public void selectController(@NonNull MediaController controller) {
        if (activeController != null && activeController.getSessionToken().equals(controller.getSessionToken())) {
            publishCurrentState();
            return;
        }
        clearActiveController();
        activeController = controller;
        activeController.registerCallback(controllerCallback, mainHandler);
        publishCurrentState();
    }

    private void clearActiveController() {
        if (activeController != null) {
            try {
                activeController.unregisterCallback(controllerCallback);
            } catch (Exception ignored) {
            }
            activeController = null;
        }
        nowPlayingLiveData.postValue(NowPlaying.empty());
    }

    private void publishCurrentState() {
        if (activeController == null) {
            nowPlayingLiveData.postValue(NowPlaying.empty());
            return;
        }

        MediaMetadata metadata = activeController.getMetadata();
        PlaybackState state = activeController.getPlaybackState();

        String title = null;
        String artist = null;
        String album = null;
        Bitmap artwork = null;
        long duration = 0L;

        if (metadata != null) {
            title = metadata.getString(MediaMetadata.METADATA_KEY_TITLE);
            artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST);
            if (artist == null) {
                artist = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST);
            }
            album = metadata.getString(MediaMetadata.METADATA_KEY_ALBUM);
            artwork = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
            if (artwork == null) {
                artwork = metadata.getBitmap(MediaMetadata.METADATA_KEY_ART);
            }
            duration = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION);
        }

        int pbState = state != null ? state.getState() : PlaybackState.STATE_NONE;
        long position = state != null ? state.getPosition() : 0L;
        long updateTime = state != null ? state.getLastPositionUpdateTime() : SystemClock.elapsedRealtime();
        float speed = state != null ? state.getPlaybackSpeed() : 1.0f;
        long actions = state != null ? state.getActions() : 0L;

        NowPlaying snapshot = new NowPlaying(
                true,
                activeController.getPackageName(),
                title,
                artist,
                album,
                artwork,
                pbState,
                position,
                duration,
                updateTime,
                speed,
                actions
        );

        nowPlayingLiveData.postValue(snapshot);

        // Deduplicated local history recording (FR-039)
        if (snapshot.isPlaying() && !"Unknown Title".equals(snapshot.title)) {
            String currentKey = snapshot.getTrackKey();
            if (!currentKey.equals(lastLoggedTrackKey)) {
                lastLoggedTrackKey = currentKey;
                libraryRepository.recordTrackPlay(snapshot);
            }
        }
    }

    // Transport Controls (FR-022 to FR-028)
    public void play() {
        if (activeController != null) {
            activeController.getTransportControls().play();
        }
    }

    public void pause() {
        if (activeController != null) {
            activeController.getTransportControls().pause();
        }
    }

    public void togglePlayPause() {
        NowPlaying current = nowPlayingLiveData.getValue();
        if (current == null || !current.isActive) return;
        if (current.isPlaying()) {
            pause();
        } else {
            play();
        }
    }

    public void skipToNext() {
        if (activeController != null) {
            activeController.getTransportControls().skipToNext();
        }
    }

    public void skipToPrevious() {
        if (activeController != null) {
            activeController.getTransportControls().skipToPrevious();
        }
    }

    public void seekTo(long positionMs) {
        NowPlaying current = nowPlayingLiveData.getValue();
        if (activeController != null && current != null && current.canSeek) {
            activeController.getTransportControls().seekTo(positionMs);
        }
    }
}
