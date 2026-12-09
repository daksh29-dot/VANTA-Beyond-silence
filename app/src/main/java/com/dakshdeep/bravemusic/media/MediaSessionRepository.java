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
import com.dakshdeep.bravemusic.data.repository.PreferenceManager;
import com.dakshdeep.bravemusic.models.NowPlaying;
import com.dakshdeep.bravemusic.playback.PlaybackSource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MediaSessionRepository {

    private static final String TAG = "MediaSessionRepo";
    private static volatile MediaSessionRepository instance;

    private static final Map<String, String> PACKAGE_SERVICE_MAP = new HashMap<>();
    static {
        PACKAGE_SERVICE_MAP.put("com.spotify.music", "spotify");
        PACKAGE_SERVICE_MAP.put("com.google.android.apps.youtube.music", "ytm");
        PACKAGE_SERVICE_MAP.put("com.google.android.youtube", "youtube");
        PACKAGE_SERVICE_MAP.put("com.apple.android.music", "apple");
        PACKAGE_SERVICE_MAP.put("com.netflix.mediaclient", "netflix");
        PACKAGE_SERVICE_MAP.put("com.amazon.avod.thirdpartyclient", "prime");
        PACKAGE_SERVICE_MAP.put("com.soundcloud.android", "soundcloud");
        for (String pkg : BrowserLauncher.SUPPORTED_BRAVE_PACKAGES) {
            PACKAGE_SERVICE_MAP.put(pkg, "brave");
        }
    }

    private final Context appContext;
    private final MediaSessionManager sessionManager;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final LibraryRepository libraryRepository;
    private final PreferenceManager preferenceManager;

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
        this.preferenceManager = new PreferenceManager(appContext);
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

    private boolean isPackageEnabled(@NonNull String pkg) {
        if (appContext.getPackageName().equals(pkg)) return false;
        String serviceKey = PACKAGE_SERVICE_MAP.get(pkg);
        if (serviceKey != null) {
            return preferenceManager.isServiceConnected(serviceKey, true);
        }
        return true;
    }

    private void onActiveSessionsChanged(@Nullable List<MediaController> controllers) {
        if (controllers == null || controllers.isEmpty()) {
            ambiguousSessionsLiveData.postValue(new ArrayList<>());
            clearActiveController();
            return;
        }

        List<MediaController> eligible = new ArrayList<>();
        for (MediaController controller : controllers) {
            if (isPackageEnabled(controller.getPackageName())) {
                eligible.add(controller);
            }
        }

        if (eligible.isEmpty()) {
            ambiguousSessionsLiveData.postValue(new ArrayList<>());
            clearActiveController();
            return;
        }

        ambiguousSessionsLiveData.postValue(eligible.size() > 1 ? eligible : new ArrayList<>());

        MediaController selected = null;
        for (MediaController c : eligible) {
            PlaybackState ps = c.getPlaybackState();
            if (ps != null && (ps.getState() == PlaybackState.STATE_PLAYING
                    || ps.getState() == PlaybackState.STATE_BUFFERING)) {
                selected = c;
                break;
            }
        }

        if (selected == null && activeController != null) {
            for (MediaController c : eligible) {
                if (c.getSessionToken().equals(activeController.getSessionToken())) {
                    selected = c;
                    break;
                }
            }
        }

        if (selected == null) {
            selected = eligible.get(0);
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

        String pkg = activeController.getPackageName();
        String label = formatExternalSourceLabel(pkg);

        boolean canPlay = (actions & PlaybackState.ACTION_PLAY) != 0
                || (actions & PlaybackState.ACTION_PLAY_PAUSE) != 0;
        boolean canPause = (actions & PlaybackState.ACTION_PAUSE) != 0
                || (actions & PlaybackState.ACTION_PLAY_PAUSE) != 0;
        boolean canNext = (actions & PlaybackState.ACTION_SKIP_TO_NEXT) != 0;
        boolean canPrev = (actions & PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0;
        boolean canSeek = (actions & PlaybackState.ACTION_SEEK_TO) != 0 && duration > 0;

        NowPlaying snapshot = new NowPlaying(
                true,
                PlaybackSource.Type.EXTERNAL,
                label,
                pkg,
                "",
                title,
                artist,
                album,
                artwork,
                "",
                pbState,
                position,
                duration,
                updateTime,
                speed,
                canPlay,
                canPause,
                canNext,
                canPrev,
                canSeek,
                false,
                null
        );

        nowPlayingLiveData.postValue(snapshot);

        if (snapshot.isPlaying() && !"Unknown Title".equals(snapshot.title)) {
            String currentKey = snapshot.getTrackKey();
            if (!currentKey.equals(lastLoggedTrackKey)) {
                lastLoggedTrackKey = currentKey;
                libraryRepository.recordTrackPlay(snapshot);
            }
        }
    }

    @NonNull
    private static String formatExternalSourceLabel(@NonNull String pkg) {
        if (pkg.contains("spotify")) return "Streaming via Spotify";
        if (pkg.contains("youtube.music")) return "Streaming via YT Music";
        if (pkg.contains("youtube")) return "Streaming via YouTube";
        if (pkg.contains("apple")) return "Streaming via Apple Music";
        if (pkg.contains("netflix")) return "Watching via Netflix";
        if (pkg.contains("avod")) return "Watching via Prime Video";
        if (pkg.contains("soundcloud")) return "Streaming via SoundCloud";
        if (pkg.contains("brave")) return "Streaming via Brave";
        return "External Session";
    }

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
