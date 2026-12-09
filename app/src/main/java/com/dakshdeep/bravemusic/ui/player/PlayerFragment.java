package com.dakshdeep.bravemusic.ui.player;

import android.app.AlertDialog;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.SeekBar;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.LiveData;
import androidx.media3.common.Player;

import com.dakshdeep.bravemusic.MainActivity;
import com.dakshdeep.bravemusic.R;
import com.dakshdeep.bravemusic.data.local.PlaylistEntity;
import com.dakshdeep.bravemusic.data.local.TrackEntity;
import com.dakshdeep.bravemusic.data.repository.LibraryRepository;
import com.dakshdeep.bravemusic.data.repository.PreferenceManager;
import com.dakshdeep.bravemusic.databinding.FragmentPlayerBinding;
import com.dakshdeep.bravemusic.models.NowPlaying;
import com.dakshdeep.bravemusic.playback.PlaybackCoordinator;
import com.dakshdeep.bravemusic.playback.PlaybackSource;
import com.dakshdeep.bravemusic.playback.nativeplayer.NativePlayerController;
import com.dakshdeep.bravemusic.utils.ArtworkLoader;
import com.dakshdeep.bravemusic.utils.ThemePaletteExtractor;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;

public class PlayerFragment extends Fragment {

    private FragmentPlayerBinding binding;
    private PlaybackCoordinator coordinator;
    private NativePlayerController nativePlayer;
    private LibraryRepository libraryRepository;
    private PreferenceManager preferenceManager;

    private NowPlaying currentSnapshot = NowPlaying.empty();
    private boolean isCurrentFav = false;
    private String observedTrackKey = "";
    private String lastArtKey = "";
    private int currentAccentColor = ThemePaletteExtractor.DEFAULT_ACCENT;
    private LiveData<Boolean> favLiveData;
    private boolean userSeeking = false;
    private List<PlaylistEntity> cachedPlaylists = new ArrayList<>();

    private final Handler progressHandler = new Handler(Looper.getMainLooper());
    private final Runnable progressTicker = new Runnable() {
        @Override
        public void run() {
            updateLivePosition();
            progressHandler.postDelayed(this, 500L);
        }
    };

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentPlayerBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        coordinator = PlaybackCoordinator.getInstance(requireContext());
        nativePlayer = coordinator.getNativePlayer();
        libraryRepository = LibraryRepository.getInstance(requireContext());
        preferenceManager = new PreferenceManager(requireContext());

        final int baseTop = binding.playerContent.getPaddingTop();
        final int baseBottom = binding.playerContent.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(binding.playerContent, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(v.getPaddingLeft(), baseTop + bars.top, v.getPaddingRight(), baseBottom + bars.bottom);
            return insets;
        });

        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(ContextCompat.getColor(requireContext(), R.color.spotify_green));
        binding.viewSourceDot.setBackground(dot);

        binding.btnBack.setOnClickListener(v -> requireActivity().getSupportFragmentManager().popBackStack());
        binding.btnPlayPause.setOnClickListener(v -> coordinator.togglePlayPause());
        binding.btnNext.setOnClickListener(v -> coordinator.skipToNext());
        binding.btnPrevious.setOnClickListener(v -> coordinator.skipToPrevious());
        binding.btnShuffle.setOnClickListener(v -> nativePlayer.toggleShuffle());
        binding.btnRepeat.setOnClickListener(v -> nativePlayer.cycleRepeatMode());
        binding.btnAddToPlaylist.setOnClickListener(v -> showAddToPlaylistDialog());

        binding.btnPlayerMore.setOnClickListener(v -> showMoreMenu());
        binding.cardLyrics.setOnClickListener(v -> showLyricsAndQueueSheet());
        binding.barStreamSource.setOnClickListener(v -> showStreamSourcePicker());

        binding.btnFavourite.setOnClickListener(v -> {
            if (currentSnapshot.isActive) {
                libraryRepository.toggleFavourite(currentSnapshot, isCurrentFav);
            }
        });

        binding.seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (fromUser) {
                    binding.tvPosition.setText(ThemePaletteExtractor.formatDuration(progress));
                    if (currentSnapshot.durationMs > 0) {
                        binding.waveformView.setProgressFraction((float) progress / currentSnapshot.durationMs);
                    }
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {
                userSeeking = true;
            }

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {
                userSeeking = false;
                coordinator.seekTo(seekBar.getProgress());
            }
        });

        coordinator.getNowPlaying().observe(getViewLifecycleOwner(), this::renderSnapshot);

        nativePlayer.getShuffleEnabled().observe(getViewLifecycleOwner(), enabled -> {
            if (binding == null) return;
            boolean on = Boolean.TRUE.equals(enabled);
            binding.btnShuffle.setImageTintList(ColorStateList.valueOf(
                    on ? currentAccentColor : ContextCompat.getColor(requireContext(), R.color.text_secondary)
            ));
        });

        nativePlayer.getRepeatMode().observe(getViewLifecycleOwner(), mode -> {
            if (binding == null) return;
            int m = mode != null ? mode : Player.REPEAT_MODE_OFF;
            boolean on = m != Player.REPEAT_MODE_OFF;
            binding.btnRepeat.setImageTintList(ColorStateList.valueOf(
                    on ? currentAccentColor : ContextCompat.getColor(requireContext(), R.color.text_secondary)
            ));
            binding.btnRepeat.setAlpha(m == Player.REPEAT_MODE_ONE ? 1.0f : (on ? 0.9f : 0.65f));
        });

        libraryRepository.getAllPlaylists().observe(getViewLifecycleOwner(), playlists ->
                cachedPlaylists = playlists != null ? playlists : new ArrayList<>()
        );
    }

    @Override
    public void onResume() {
        super.onResume();
        progressHandler.post(progressTicker);
    }

    @Override
    public void onPause() {
        super.onPause();
        progressHandler.removeCallbacks(progressTicker);
    }

    private void renderSnapshot(@NonNull NowPlaying np) {
        currentSnapshot = np;
        binding.tvPlayerTitle.setText(np.title);
        binding.tvPlayerArtist.setText(np.artist);
        binding.tvPlayerAlbum.setText(np.album);
        binding.tvPlayerAlbum.setVisibility(np.album.isEmpty() ? View.GONE : View.VISIBLE);
        binding.tvDuration.setText(ThemePaletteExtractor.formatDuration(np.durationMs));
        binding.tvPlayerSource.setText(np.sourceLabel);

        binding.waveformView.setPlaying(np.isPlaying());

        if (np.errorMessage != null && !np.errorMessage.isEmpty()) {
            binding.tvPlayerError.setVisibility(View.VISIBLE);
            binding.tvPlayerError.setText(np.errorMessage);
        } else {
            binding.tvPlayerError.setVisibility(View.GONE);
        }

        if (np.artwork != null) {
            binding.ivPlayerArtwork.setImageBitmap(np.artwork);
            applyArtworkEffects(np.artwork, np.getTrackKey());
        } else if (!np.artworkUri.isEmpty()) {
            ArtworkLoader.loadInto(requireContext(), np.artworkUri, binding.ivPlayerArtwork);
            loadArtworkForEffects(np.artworkUri, np.getTrackKey());
        } else {
            binding.ivPlayerArtwork.setImageResource(R.drawable.ic_music_note);
            applyArtworkEffects(null, np.getTrackKey());
        }

        // White Play/Pause button (matches Screen 2)
        binding.btnPlayPause.setImageResource(np.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play);
        boolean playPauseEnabled = np.isActive && (np.isPlaying() ? np.canPause : np.canPlay);
        binding.btnPlayPause.setEnabled(playPauseEnabled);
        binding.btnPlayPause.setAlpha(playPauseEnabled ? 1.0f : 0.4f);

        binding.btnNext.setEnabled(np.isActive && np.canSkipNext);
        binding.btnNext.setAlpha(np.isActive && np.canSkipNext ? 1.0f : 0.35f);

        binding.btnPrevious.setEnabled(np.isActive && np.canSkipPrevious);
        binding.btnPrevious.setAlpha(np.isActive && np.canSkipPrevious ? 1.0f : 0.35f);

        binding.btnShuffle.setEnabled(np.isActive && np.canShuffleRepeat);
        binding.btnShuffle.setAlpha(np.isActive && np.canShuffleRepeat ? 1.0f : 0.35f);
        binding.btnRepeat.setEnabled(np.isActive && np.canShuffleRepeat);
        binding.btnRepeat.setAlpha(np.isActive && np.canShuffleRepeat ? 1.0f : 0.35f);

        binding.seekBar.setEnabled(np.isActive && np.canSeek);
        binding.seekBar.setMax((int) Math.max(1L, np.durationMs));
        updateLivePosition();

        String key = np.getTrackKey();
        if (!key.equals(observedTrackKey)) {
            observedTrackKey = key;
            if (favLiveData != null) {
                favLiveData.removeObservers(getViewLifecycleOwner());
            }
            favLiveData = libraryRepository.isFavourite(key);
            favLiveData.observe(getViewLifecycleOwner(), fav -> {
                if (binding == null) return;
                isCurrentFav = Boolean.TRUE.equals(fav);
                binding.btnFavourite.setImageResource(
                        isCurrentFav ? R.drawable.ic_favorite_filled : R.drawable.ic_favorite_border
                );
            });
        }
    }

    private void loadArtworkForEffects(@NonNull String uri, @NonNull String key) {
        if (key.equals(lastArtKey)) return;
        final android.content.Context app = requireContext().getApplicationContext();
        Executors.newSingleThreadExecutor().execute(() -> {
            Bitmap bmp = null;
            try (InputStream is = app.getContentResolver().openInputStream(Uri.parse(uri))) {
                if (is != null) {
                    BitmapFactory.Options opts = new BitmapFactory.Options();
                    opts.inSampleSize = 2;
                    bmp = BitmapFactory.decodeStream(is, null, opts);
                }
            } catch (Exception ignored) {
            }
            final Bitmap loaded = bmp;
            if (isAdded()) {
                requireActivity().runOnUiThread(() -> {
                    if (binding != null) {
                        applyArtworkEffects(loaded, key);
                    }
                });
            }
        });
    }

    private void applyArtworkEffects(@Nullable Bitmap artwork, @NonNull String artKey) {
        if (artKey.equals(lastArtKey) && artwork == null) return;
        lastArtKey = artKey;

        ThemePaletteExtractor.extractAccentAsync(
                artwork,
                preferenceManager.isDynamicThemeEnabled(),
                (accent, bgTint) -> {
                    if (binding == null) return;
                    currentAccentColor = accent;
                    binding.playerRoot.setBackgroundColor(bgTint);
                    binding.waveformView.setAccentColor(0xFFFFFFFF);
                }
        );

        if (artwork != null && preferenceManager.isDynamicThemeEnabled()) {
            ThemePaletteExtractor.createBlurredBackgroundAsync(artwork, blurred -> {
                if (binding == null) return;
                if (blurred != null) {
                    binding.ivPlayerBgBlur.setImageBitmap(blurred);
                    binding.ivPlayerBgBlur.setVisibility(View.VISIBLE);
                } else {
                    binding.ivPlayerBgBlur.setVisibility(View.GONE);
                }
            });
        } else {
            binding.ivPlayerBgBlur.setVisibility(View.GONE);
        }
    }

    private void showMoreMenu() {
        String[] options = {"View Queue", "Add to Playlist", "Switch Stream Source", "Play Stream URL"};
        new AlertDialog.Builder(requireContext())
                .setTitle(currentSnapshot.title)
                .setItems(options, (d, which) -> {
                    if (which == 0) showLyricsAndQueueSheet();
                    else if (which == 1) showAddToPlaylistDialog();
                    else if (which == 2) showStreamSourcePicker();
                    else if (getActivity() instanceof MainActivity) {
                        ((MainActivity) getActivity()).showPlayStreamDialog();
                    }
                })
                .show();
    }

    private void showLyricsAndQueueSheet() {
        List<TrackEntity> queue = nativePlayer.getQueue().getValue();
        if (queue != null && !queue.isEmpty()) {
            String[] titles = new String[queue.size()];
            Integer curIdx = nativePlayer.getCurrentQueueIndex().getValue();
            int active = curIdx != null ? curIdx : -1;
            for (int i = 0; i < queue.size(); i++) {
                TrackEntity t = queue.get(i);
                titles[i] = (i == active ? "▶ " : (i + 1) + ". ") + t.title + " — " + t.artist;
            }
            new AlertDialog.Builder(requireContext())
                    .setTitle("Up Next (" + queue.size() + " tracks)")
                    .setItems(titles, (d, which) -> nativePlayer.skipToQueueIndex(which))
                    .setNegativeButton("Close", null)
                    .show();
        } else {
            new AlertDialog.Builder(requireContext())
                    .setTitle("Track Info & Lyrics")
                    .setMessage("Title: " + currentSnapshot.title
                            + "\nArtist: " + currentSnapshot.artist
                            + (currentSnapshot.album.isEmpty() ? "" : "\nAlbum: " + currentSnapshot.album)
                            + "\nSource: " + currentSnapshot.sourceLabel
                            + "\n\nSynchronized lyrics are displayed when supplied by a media track or connected lyric provider.")
                    .setPositiveButton("OK", null)
                    .show();
        }
    }

    private void showStreamSourcePicker() {
        String[] sources = {
                "YouTube Music (In-App Web)",
                "SoundCloud (In-App Web)",
                "Nightride FM (Native Stream)",
                "Radio Paradise (Native Stream)",
                "Play Direct Stream URL",
                "Manage Connected Services"
        };
        new AlertDialog.Builder(requireContext())
                .setTitle("Select Stream Source")
                .setItems(sources, (d, which) -> {
                    if (!(getActivity() instanceof MainActivity)) return;
                    MainActivity act = (MainActivity) getActivity();
                    if (which == 0) {
                        act.openInAppBrowser("https://music.youtube.com/");
                    } else if (which == 1) {
                        act.openInAppBrowser("https://soundcloud.com/");
                    } else if (which == 2) {
                        coordinator.playDirectStream("https://stream.nightride.fm/nightride.m4a", "Nightride FM");
                    } else if (which == 3) {
                        coordinator.playDirectStream("https://stream.radioparadise.com/aac-320", "Radio Paradise");
                    } else if (which == 4) {
                        act.showPlayStreamDialog();
                    } else {
                        requireActivity().getSupportFragmentManager().popBackStack();
                        act.navigateToTab(R.id.nav_connections);
                    }
                })
                .show();
    }

    private void showAddToPlaylistDialog() {
        if (!currentSnapshot.isActive) return;
        if (cachedPlaylists.isEmpty()) {
            Toast.makeText(requireContext(), "Create a playlist in Music tab first.", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] names = new String[cachedPlaylists.size()];
        for (int i = 0; i < cachedPlaylists.size(); i++) {
            names[i] = cachedPlaylists.get(i).name;
        }
        new AlertDialog.Builder(requireContext())
                .setTitle("Add to Playlist")
                .setItems(names, (d, which) -> {
                    PlaylistEntity p = cachedPlaylists.get(which);
                    libraryRepository.addNowPlayingToPlaylist(p.playlistId, currentSnapshot);
                    Toast.makeText(requireContext(), "Added to " + p.name, Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void updateLivePosition() {
        if (binding == null || userSeeking || !currentSnapshot.isActive) return;
        long pos = currentSnapshot.positionMs;
        if (currentSnapshot.isPlaying() && currentSnapshot.lastPositionUpdateTime > 0) {
            long delta = SystemClock.elapsedRealtime() - currentSnapshot.lastPositionUpdateTime;
            pos += (long) (delta * currentSnapshot.playbackSpeed);
        }
        if (currentSnapshot.durationMs > 0) {
            pos = Math.min(pos, currentSnapshot.durationMs);
            binding.seekBar.setProgress((int) pos);
            binding.waveformView.setProgressFraction((float) pos / currentSnapshot.durationMs);
        } else {
            binding.waveformView.setProgressFraction(0.5f);
        }
        binding.tvPosition.setText(ThemePaletteExtractor.formatDuration(pos));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
