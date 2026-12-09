package com.dakshdeep.bravemusic.playback.nativeplayer;

import android.content.ComponentName;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.LruCache;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;

import com.dakshdeep.bravemusic.data.local.TrackEntity;
import com.dakshdeep.bravemusic.data.repository.LibraryRepository;
import com.dakshdeep.bravemusic.models.NowPlaying;
import com.dakshdeep.bravemusic.playback.PlaybackSource;
import com.dakshdeep.bravemusic.service.MediaPlaybackService;
import com.google.common.util.concurrent.ListenableFuture;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class NativePlayerController {

    private static volatile NativePlayerController instance;

    private final Context appContext;
    private final LibraryRepository libraryRepository;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final ExecutorService artworkExecutor = Executors.newSingleThreadExecutor();
    private final LruCache<String, Bitmap> artworkCache = new LruCache<>(24);

    private final MutableLiveData<NowPlaying> nowPlayingLiveData = new MutableLiveData<>(NowPlaying.empty());
    private final MutableLiveData<Boolean> shuffleLiveData = new MutableLiveData<>(false);
    private final MutableLiveData<Integer> repeatModeLiveData = new MutableLiveData<>(Player.REPEAT_MODE_OFF);
    private final MutableLiveData<List<TrackEntity>> queueLiveData = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Integer> currentQueueIndexLiveData = new MutableLiveData<>(-1);

    @Nullable private MediaController mediaController;
    @Nullable private ListenableFuture<MediaController> controllerFuture;
    @Nullable private Runnable pendingAction;
    @Nullable private String lastError;
    private String lastLoggedKey = "";

    private final List<TrackEntity> currentQueue = new ArrayList<>();

    private final Player.Listener playerListener = new Player.Listener() {
        @Override
        public void onEvents(@NonNull Player player, @NonNull Player.Events events) {
            if (events.containsAny(
                    Player.EVENT_PLAYBACK_STATE_CHANGED,
                    Player.EVENT_IS_PLAYING_CHANGED,
                    Player.EVENT_MEDIA_ITEM_TRANSITION,
                    Player.EVENT_MEDIA_METADATA_CHANGED,
                    Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED,
                    Player.EVENT_REPEAT_MODE_CHANGED,
                    Player.EVENT_POSITION_DISCONTINUITY
            )) {
                if (player.getPlaybackState() == Player.STATE_READY || player.getPlaybackState() == Player.STATE_BUFFERING) {
                    lastError = null;
                }
                publishState();
            }
        }

        @Override
        public void onPlayerError(@NonNull PlaybackException error) {
            lastError = error.getMessage() != null
                    ? "Playback error: " + error.getMessage()
                    : "Unable to play this media source.";
            publishState();
        }
    };

    private NativePlayerController(@NonNull Context context) {
        this.appContext = context.getApplicationContext();
        this.libraryRepository = LibraryRepository.getInstance(appContext);
    }

    public static NativePlayerController getInstance(@NonNull Context context) {
        if (instance == null) {
            synchronized (NativePlayerController.class) {
                if (instance == null) {
                    instance = new NativePlayerController(context);
                }
            }
        }
        return instance;
    }

    public LiveData<NowPlaying> getNowPlaying() {
        return nowPlayingLiveData;
    }

    public LiveData<Boolean> getShuffleEnabled() {
        return shuffleLiveData;
    }

    public LiveData<Integer> getRepeatMode() {
        return repeatModeLiveData;
    }

    public LiveData<List<TrackEntity>> getQueue() {
        return queueLiveData;
    }

    public LiveData<Integer> getCurrentQueueIndex() {
        return currentQueueIndexLiveData;
    }

    public void ensureConnected(@Nullable Runnable onReady) {
        if (mediaController != null) {
            if (onReady != null) onReady.run();
            return;
        }
        pendingAction = onReady;
        if (controllerFuture != null && !controllerFuture.isDone()) {
            return;
        }
        SessionToken token = new SessionToken(
                appContext,
                new ComponentName(appContext, MediaPlaybackService.class)
        );
        controllerFuture = new MediaController.Builder(appContext, token).buildAsync();
        controllerFuture.addListener(() -> {
            try {
                mediaController = controllerFuture.get();
                mediaController.addListener(playerListener);
                publishState();
                if (pendingAction != null) {
                    Runnable r = pendingAction;
                    pendingAction = null;
                    r.run();
                }
            } catch (Exception e) {
                lastError = "Failed to initialize native player service.";
                publishState();
            }
        }, ContextCompat.getMainExecutor(appContext));
    }

    public void playTrack(@NonNull TrackEntity track) {
        List<TrackEntity> single = new ArrayList<>();
        single.add(track);
        playQueue(single, 0);
    }

    public void playQueue(@NonNull List<TrackEntity> tracks, int startIndex) {
        if (tracks.isEmpty()) return;
        final int safeIndex = Math.max(0, Math.min(startIndex, tracks.size() - 1));
        final List<TrackEntity> snapshot = new ArrayList<>(tracks);

        ensureConnected(() -> {
            if (mediaController == null) return;
            currentQueue.clear();
            currentQueue.addAll(snapshot);
            queueLiveData.postValue(new ArrayList<>(currentQueue));

            List<MediaItem> mediaItems = new ArrayList<>(snapshot.size());
            for (TrackEntity t : snapshot) {
                mediaItems.add(toMediaItem(t));
            }
            lastError = null;
            mediaController.setMediaItems(mediaItems, safeIndex, 0L);
            mediaController.prepare();
            mediaController.play();
        });
    }

    public void playDirectStream(@NonNull String url, @Nullable String title) {
        String safeTitle = (title == null || title.trim().isEmpty()) ? "Direct Stream" : title.trim();
        TrackEntity streamTrack = new TrackEntity(
                url,
                safeTitle,
                Uri.parse(url).getHost() != null ? Uri.parse(url).getHost() : "Network Stream",
                "",
                0L,
                appContext.getPackageName(),
                System.currentTimeMillis(),
                url,
                "",
                PlaybackSource.Type.DIRECT_STREAM.name()
        );
        playTrack(streamTrack);
    }

    public void skipToQueueIndex(int index) {
        if (mediaController == null || index < 0 || index >= mediaController.getMediaItemCount()) return;
        mediaController.seekToDefaultPosition(index);
        mediaController.play();
    }

    public void play() {
        if (mediaController != null) mediaController.play();
    }

    public void pause() {
        if (mediaController != null) mediaController.pause();
    }

    public void togglePlayPause() {
        if (mediaController == null) return;
        if (mediaController.isPlaying()) {
            mediaController.pause();
        } else {
            mediaController.play();
        }
    }

    public void skipToNext() {
        if (mediaController != null && mediaController.hasNextMediaItem()) {
            mediaController.seekToNextMediaItem();
        }
    }

    public void skipToPrevious() {
        if (mediaController != null) {
            if (mediaController.getCurrentPosition() > 3000L || !mediaController.hasPreviousMediaItem()) {
                mediaController.seekTo(0L);
            } else {
                mediaController.seekToPreviousMediaItem();
            }
        }
    }

    public void seekTo(long positionMs) {
        if (mediaController != null && mediaController.isCurrentMediaItemSeekable()) {
            mediaController.seekTo(Math.max(0L, positionMs));
        }
    }

    public void toggleShuffle() {
        if (mediaController == null) return;
        boolean next = !mediaController.getShuffleModeEnabled();
        mediaController.setShuffleModeEnabled(next);
        shuffleLiveData.postValue(next);
    }

    public void cycleRepeatMode() {
        if (mediaController == null) return;
        int cur = mediaController.getRepeatMode();
        int next = (cur == Player.REPEAT_MODE_OFF)
                ? Player.REPEAT_MODE_ALL
                : (cur == Player.REPEAT_MODE_ALL ? Player.REPEAT_MODE_ONE : Player.REPEAT_MODE_OFF);
        mediaController.setRepeatMode(next);
        repeatModeLiveData.postValue(next);
    }

    public boolean hasActiveMedia() {
        return mediaController != null && mediaController.getMediaItemCount() > 0;
    }

    private MediaItem toMediaItem(@NonNull TrackEntity t) {
        Bundle extras = new Bundle();
        extras.putString("sourceType", t.sourceType);
        extras.putString("artworkUri", t.artworkUri);
        extras.putString("mediaUri", t.uri);

        MediaMetadata.Builder md = new MediaMetadata.Builder()
                .setTitle(t.title)
                .setArtist(t.artist)
                .setAlbumTitle(t.album)
                .setExtras(extras);

        if (!t.artworkUri.isEmpty()) {
            md.setArtworkUri(Uri.parse(t.artworkUri));
        }

        String uri = !t.uri.isEmpty() ? t.uri : t.trackId;
        return new MediaItem.Builder()
                .setMediaId(t.trackId)
                .setUri(Uri.parse(uri))
                .setMediaMetadata(md.build())
                .build();
    }

    private void publishState() {
        if (mediaController == null || mediaController.getMediaItemCount() == 0) {
            nowPlayingLiveData.postValue(NowPlaying.empty());
            return;
        }

        MediaItem item = mediaController.getCurrentMediaItem();
        MediaMetadata md = mediaController.getMediaMetadata();
        int index = mediaController.getCurrentMediaItemIndex();
        currentQueueIndexLiveData.postValue(index);
        shuffleLiveData.postValue(mediaController.getShuffleModeEnabled());
        repeatModeLiveData.postValue(mediaController.getRepeatMode());

        String mediaUri = "";
        String artworkUri = "";
        PlaybackSource.Type sourceType = PlaybackSource.Type.LOCAL;
        if (md.extras != null) {
            mediaUri = md.extras.getString("mediaUri", "");
            artworkUri = md.extras.getString("artworkUri", "");
            String st = md.extras.getString("sourceType", PlaybackSource.Type.LOCAL.name());
            try {
                sourceType = PlaybackSource.Type.valueOf(st);
            } catch (IllegalArgumentException ignored) {
            }
        }
        if (mediaUri.isEmpty() && item != null && item.localConfiguration != null) {
            mediaUri = item.localConfiguration.uri.toString();
        }
        if (artworkUri.isEmpty() && md.artworkUri != null) {
            artworkUri = md.artworkUri.toString();
        }

        String title = md.title != null ? md.title.toString() : "Unknown Title";
        String artist = md.artist != null ? md.artist.toString() : "Unknown Artist";
        String album = md.albumTitle != null ? md.albumTitle.toString() : "";

        int legacyState = mapPlaybackState(mediaController);
        long pos = Math.max(0L, mediaController.getCurrentPosition());
        long dur = Math.max(0L, mediaController.getDuration());
        boolean seekable = mediaController.isCurrentMediaItemSeekable() && dur > 0;
        boolean hasNext = mediaController.hasNextMediaItem();
        boolean hasPrev = mediaController.hasPreviousMediaItem() || pos > 3000L;

        Bitmap cachedArt = !artworkUri.isEmpty() ? artworkCache.get(artworkUri) : null;
        if (cachedArt == null && !artworkUri.isEmpty()) {
            loadArtworkAsync(artworkUri);
        }

        String sourceLabel = sourceType == PlaybackSource.Type.DIRECT_STREAM
                ? "Native • Stream"
                : "Native • On Device";

        NowPlaying np = new NowPlaying(
                true,
                sourceType,
                sourceLabel,
                appContext.getPackageName(),
                mediaUri,
                title,
                artist,
                album,
                cachedArt,
                artworkUri,
                legacyState,
                pos,
                dur,
                SystemClock.elapsedRealtime(),
                mediaController.getPlaybackParameters().speed,
                true,
                true,
                hasNext,
                hasPrev,
                seekable,
                true,
                lastError
        );
        nowPlayingLiveData.postValue(np);

        if (np.isPlaying() && !"Unknown Title".equals(np.title)) {
            String key = np.getTrackKey();
            if (!key.equals(lastLoggedKey)) {
                lastLoggedKey = key;
                libraryRepository.recordTrackPlay(np);
            }
        }
    }

    private void loadArtworkAsync(@NonNull String artworkUri) {
        artworkExecutor.execute(() -> {
            if (artworkCache.get(artworkUri) != null) return;
            try (InputStream is = appContext.getContentResolver().openInputStream(Uri.parse(artworkUri))) {
                if (is == null) return;
                BitmapFactory.Options opts = new BitmapFactory.Options();
                opts.inSampleSize = 2;
                Bitmap bmp = BitmapFactory.decodeStream(is, null, opts);
                if (bmp != null) {
                    artworkCache.put(artworkUri, bmp);
                    mainHandler.post(this::publishState);
                }
            } catch (Exception ignored) {
            }
        });
    }

    private int mapPlaybackState(@NonNull MediaController controller) {
        if (lastError != null) {
            return android.media.session.PlaybackState.STATE_ERROR;
        }
        int pState = controller.getPlaybackState();
        if (pState == Player.STATE_BUFFERING) {
            return android.media.session.PlaybackState.STATE_BUFFERING;
        }
        if (controller.isPlaying()) {
            return android.media.session.PlaybackState.STATE_PLAYING;
        }
        if (pState == Player.STATE_READY || pState == Player.STATE_ENDED) {
            return android.media.session.PlaybackState.STATE_PAUSED;
        }
        return android.media.session.PlaybackState.STATE_NONE;
    }
}
