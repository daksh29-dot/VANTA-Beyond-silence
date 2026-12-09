package com.dakshdeep.bravemusic.playback;

import android.content.Context;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MediatorLiveData;

import com.dakshdeep.bravemusic.data.local.TrackEntity;
import com.dakshdeep.bravemusic.media.MediaSessionRepository;
import com.dakshdeep.bravemusic.models.NowPlaying;
import com.dakshdeep.bravemusic.playback.nativeplayer.NativePlayerController;

import java.util.List;

public class PlaybackCoordinator {

    public interface WebControlDelegate {
        void toggleWebPlayPause();
    }

    private static volatile PlaybackCoordinator instance;

    private final NativePlayerController nativePlayer;
    private final MediaSessionRepository externalSessionRepo;
    private final MediatorLiveData<NowPlaying> unifiedNowPlaying = new MediatorLiveData<>();

    @Nullable private NowPlaying latestNative;
    @Nullable private NowPlaying latestWeb;
    @Nullable private NowPlaying latestExternal;
    @Nullable private WebControlDelegate webDelegate;

    private PlaybackCoordinator(@NonNull Context context) {
        Context app = context.getApplicationContext();
        this.nativePlayer = NativePlayerController.getInstance(app);
        this.externalSessionRepo = MediaSessionRepository.getInstance(app);

        unifiedNowPlaying.setValue(NowPlaying.empty());

        unifiedNowPlaying.addSource(nativePlayer.getNowPlaying(), np -> {
            latestNative = np;
            reconcile();
        });
        unifiedNowPlaying.addSource(externalSessionRepo.getNowPlaying(), np -> {
            latestExternal = np;
            reconcile();
        });
    }

    public static PlaybackCoordinator getInstance(@NonNull Context context) {
        if (instance == null) {
            synchronized (PlaybackCoordinator.class) {
                if (instance == null) {
                    instance = new PlaybackCoordinator(context);
                }
            }
        }
        return instance;
    }

    public LiveData<NowPlaying> getNowPlaying() {
        return unifiedNowPlaying;
    }

    public NativePlayerController getNativePlayer() {
        return nativePlayer;
    }

    public MediaSessionRepository getExternalSessionRepo() {
        return externalSessionRepo;
    }

    public void setWebControlDelegate(@Nullable WebControlDelegate delegate) {
        this.webDelegate = delegate;
    }

    public void updateWebSession(@NonNull String url, @NonNull String pageTitle, boolean isPlaying) {
        if (url.isEmpty()) {
            latestWeb = null;
            reconcile();
            return;
        }
        String cleanTitle = pageTitle.isEmpty() ? "In-App Web Player" : pageTitle;
        latestWeb = new NowPlaying(
                true,
                PlaybackSource.Type.WEB,
                "In-App Web",
                "",
                url,
                cleanTitle,
                extractHost(url),
                "",
                null,
                "",
                isPlaying
                        ? android.media.session.PlaybackState.STATE_PLAYING
                        : android.media.session.PlaybackState.STATE_PAUSED,
                0L,
                0L,
                SystemClock.elapsedRealtime(),
                1.0f,
                true,
                true,
                false,
                false,
                false,
                false,
                null
        );
        reconcile();
    }

    public void clearWebSession() {
        latestWeb = null;
        reconcile();
    }

    public void playLocalTrack(@NonNull TrackEntity track) {
        if (latestWeb != null && latestWeb.isPlaying() && webDelegate != null) {
            webDelegate.toggleWebPlayPause();
        }
        nativePlayer.playTrack(track);
    }

    public void playQueue(@NonNull List<TrackEntity> tracks, int startIndex) {
        if (latestWeb != null && latestWeb.isPlaying() && webDelegate != null) {
            webDelegate.toggleWebPlayPause();
        }
        nativePlayer.playQueue(tracks, startIndex);
    }

    public void playDirectStream(@NonNull String url, @Nullable String title) {
        if (latestWeb != null && latestWeb.isPlaying() && webDelegate != null) {
            webDelegate.toggleWebPlayPause();
        }
        nativePlayer.playDirectStream(url, title);
    }

    public void togglePlayPause() {
        NowPlaying active = unifiedNowPlaying.getValue();
        if (active == null || !active.isActive) return;

        switch (active.sourceType) {
            case LOCAL:
            case DIRECT_STREAM:
                nativePlayer.togglePlayPause();
                break;
            case WEB:
                if (webDelegate != null) {
                    webDelegate.toggleWebPlayPause();
                }
                break;
            case EXTERNAL:
                externalSessionRepo.togglePlayPause();
                break;
        }
    }

    public void skipToNext() {
        NowPlaying active = unifiedNowPlaying.getValue();
        if (active == null || !active.isActive) return;
        if (active.sourceType == PlaybackSource.Type.EXTERNAL) {
            externalSessionRepo.skipToNext();
        } else if (active.sourceType != PlaybackSource.Type.WEB) {
            nativePlayer.skipToNext();
        }
    }

    public void skipToPrevious() {
        NowPlaying active = unifiedNowPlaying.getValue();
        if (active == null || !active.isActive) return;
        if (active.sourceType == PlaybackSource.Type.EXTERNAL) {
            externalSessionRepo.skipToPrevious();
        } else if (active.sourceType != PlaybackSource.Type.WEB) {
            nativePlayer.skipToPrevious();
        }
    }

    public void seekTo(long posMs) {
        NowPlaying active = unifiedNowPlaying.getValue();
        if (active == null || !active.isActive) return;
        if (active.sourceType == PlaybackSource.Type.EXTERNAL) {
            externalSessionRepo.seekTo(posMs);
        } else if (active.sourceType != PlaybackSource.Type.WEB) {
            nativePlayer.seekTo(posMs);
        }
    }

    private void reconcile() {
        // Prefer actively playing native -> actively playing web -> active external -> paused native -> paused web
        if (latestNative != null && latestNative.isActive && latestNative.isPlaying()) {
            unifiedNowPlaying.setValue(latestNative);
            return;
        }
        if (latestWeb != null && latestWeb.isActive && latestWeb.isPlaying()) {
            unifiedNowPlaying.setValue(latestWeb);
            return;
        }
        if (latestExternal != null && latestExternal.isActive && latestExternal.isPlaying()) {
            unifiedNowPlaying.setValue(latestExternal);
            return;
        }
        if (latestNative != null && latestNative.isActive) {
            unifiedNowPlaying.setValue(latestNative);
            return;
        }
        if (latestWeb != null && latestWeb.isActive) {
            unifiedNowPlaying.setValue(latestWeb);
            return;
        }
        if (latestExternal != null && latestExternal.isActive) {
            unifiedNowPlaying.setValue(latestExternal);
            return;
        }
        unifiedNowPlaying.setValue(NowPlaying.empty());
    }

    @NonNull
    private static String extractHost(@NonNull String url) {
        try {
            String host = android.net.Uri.parse(url).getHost();
            return host != null ? host : "In-App Web Player";
        } catch (Exception e) {
            return "In-App Web Player";
        }
    }
}
