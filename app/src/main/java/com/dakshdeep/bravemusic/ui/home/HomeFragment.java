package com.dakshdeep.bravemusic.ui.home;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.dakshdeep.bravemusic.MainActivity;
import com.dakshdeep.bravemusic.R;
import com.dakshdeep.bravemusic.data.local.TrackEntity;
import com.dakshdeep.bravemusic.data.repository.LibraryRepository;
import com.dakshdeep.bravemusic.data.repository.LocalMediaScanner;
import com.dakshdeep.bravemusic.databinding.FragmentHomeBinding;
import com.dakshdeep.bravemusic.models.NowPlaying;
import com.dakshdeep.bravemusic.playback.PlaybackCoordinator;
import com.dakshdeep.bravemusic.playback.PlaybackSource;
import com.dakshdeep.bravemusic.ui.library.TrackListAdapter;
import com.dakshdeep.bravemusic.utils.ArtworkLoader;

import java.util.Calendar;
import java.util.List;

public class HomeFragment extends Fragment {

    private FragmentHomeBinding binding;
    private PlaybackCoordinator coordinator;
    private LocalMediaScanner mediaScanner;
    private TrackListAdapter localAdapter;
    private TrackListAdapter recentAdapter;
    private TrackListAdapter favsAdapter;

    private final ActivityResultLauncher<String> audioPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {
                mediaScanner.refreshAll();
                if (!granted && isAdded()) {
                    Toast.makeText(
                            requireContext(),
                            "Audio permission denied. You can still play streams and web players inside BraveMusic.",
                            Toast.LENGTH_SHORT
                    ).show();
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        coordinator = PlaybackCoordinator.getInstance(requireContext());
        mediaScanner = LocalMediaScanner.getInstance(requireContext());
        LibraryRepository libraryRepository = LibraryRepository.getInstance(requireContext());

        applySystemInsets();
        binding.tvHomeGreeting.setText(getContextualGreeting());

        binding.btnOpenSettings.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openSettings();
            }
        });

        binding.btnLaunchYtm.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openInAppBrowser("https://music.youtube.com/");
            }
        });

        binding.tvPortalsOpenBrowser.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).navigateToTab(R.id.nav_browser);
            }
        });

        binding.btnPlayStreamUrl.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).showPlayStreamDialog();
            }
        });

        binding.btnScanLocalAudio.setOnClickListener(v ->
                audioPermissionLauncher.launch(LocalMediaScanner.getRequiredAudioPermission())
        );

        binding.tvPlayAllLocal.setOnClickListener(v -> {
            List<TrackEntity> tracks = localAdapter.getItems();
            if (!tracks.isEmpty()) {
                coordinator.playQueue(tracks, 0);
                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).openFullPlayer();
                }
            }
        });

        binding.cardNowPlaying.setOnClickListener(v -> {
            NowPlaying np = coordinator.getNowPlaying().getValue();
            if (np != null && np.isActive && np.sourceType == PlaybackSource.Type.WEB) {
                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).navigateToTab(R.id.nav_browser);
                }
            } else if (np != null && np.isActive) {
                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).openFullPlayer();
                }
            } else if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openInAppBrowser("https://music.youtube.com/");
            }
        });
        binding.btnHomePlayPause.setOnClickListener(v -> coordinator.togglePlayPause());

        binding.tvRecentSeeAll.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).navigateToTab(R.id.nav_library);
            }
        });
        binding.tvFavsSeeAll.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).navigateToTab(R.id.nav_library);
            }
        });

        // Portals Carousel
        PortalCardAdapter portalAdapter = new PortalCardAdapter(bookmark -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openInAppBrowser(bookmark.url);
            }
        });
        binding.rvHomePortals.setLayoutManager(
                new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        );
        binding.rvHomePortals.setAdapter(portalAdapter);

        // Local Tracks Preview
        localAdapter = new TrackListAdapter(false, null);
        localAdapter.setOnTrackClickListener((track, pos) -> {
            List<TrackEntity> fullList = mediaScanner.getLocalAudioTracks().getValue();
            if (fullList != null && !fullList.isEmpty()) {
                coordinator.playQueue(fullList, pos);
                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).openFullPlayer();
                }
            }
        });
        binding.rvHomeLocalTracks.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvHomeLocalTracks.setAdapter(localAdapter);

        // Recent & Favourites
        recentAdapter = new TrackListAdapter(false, null);
        recentAdapter.setOnTrackClickListener((track, pos) -> handleSavedTrackClick(track));
        binding.rvRecentTracks.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvRecentTracks.setAdapter(recentAdapter);

        favsAdapter = new TrackListAdapter(false, null);
        favsAdapter.setOnTrackClickListener((track, pos) -> handleSavedTrackClick(track));
        binding.rvHomeFavourites.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvHomeFavourites.setAdapter(favsAdapter);

        coordinator.getNowPlaying().observe(getViewLifecycleOwner(), this::renderNowPlaying);

        libraryRepository.getAllBookmarks().observe(getViewLifecycleOwner(), portalAdapter::submitList);

        mediaScanner.getLocalAudioTracks().observe(getViewLifecycleOwner(), tracks -> {
            boolean granted = mediaScanner.isAudioPermissionGranted();
            boolean hasTracks = tracks != null && !tracks.isEmpty();
            if (!granted) {
                binding.cardLocalPermission.setVisibility(View.VISIBLE);
                binding.tvLocalPromptTitle.setText("Play Audio Saved on This Device");
                binding.tvLocalPromptDesc.setText("Grant audio library permission to index and play MP3, FLAC, M4A, and OGG tracks directly inside BraveMusic.");
                binding.btnScanLocalAudio.setVisibility(View.VISIBLE);
                binding.rvHomeLocalTracks.setVisibility(View.GONE);
                binding.tvPlayAllLocal.setVisibility(View.GONE);
            } else if (!hasTracks) {
                binding.cardLocalPermission.setVisibility(View.VISIBLE);
                binding.tvLocalPromptTitle.setText("No Local Audio Files Found");
                binding.tvLocalPromptDesc.setText("Add MP3 or M4A files to your device, or launch YouTube Music / Jamendo above to stream right inside BraveMusic.");
                binding.btnScanLocalAudio.setVisibility(View.GONE);
                binding.rvHomeLocalTracks.setVisibility(View.GONE);
                binding.tvPlayAllLocal.setVisibility(View.GONE);
            } else {
                binding.cardLocalPermission.setVisibility(View.GONE);
                binding.rvHomeLocalTracks.setVisibility(View.VISIBLE);
                binding.tvPlayAllLocal.setVisibility(View.VISIBLE);
                List<TrackEntity> preview = tracks.size() > 6 ? tracks.subList(0, 6) : tracks;
                localAdapter.submitList(preview);
            }
        });

        libraryRepository.getRecentHistory().observe(getViewLifecycleOwner(), tracks -> {
            boolean empty = tracks == null || tracks.isEmpty();
            binding.sectionHomeRecent.setVisibility(empty ? View.GONE : View.VISIBLE);
            if (!empty) {
                recentAdapter.submitList(tracks.size() > 5 ? tracks.subList(0, 5) : tracks);
            }
        });

        libraryRepository.getFavourites().observe(getViewLifecycleOwner(), favs -> {
            boolean empty = favs == null || favs.isEmpty();
            binding.sectionHomeFavourites.setVisibility(empty ? View.GONE : View.VISIBLE);
            if (!empty) {
                favsAdapter.submitList(favs.size() > 4 ? favs.subList(0, 4) : favs);
            }
        });

        mediaScanner.refreshAll();
    }

    private void renderNowPlaying(@NonNull NowPlaying np) {
        if (!np.isActive) {
            binding.tvHomeSourceBadge.setText("IN-APP STUDIO");
            binding.tvHomeTrackTitle.setText("BraveMusic Studio");
            binding.tvHomeTrackArtist.setText("Tap to open YouTube Music inside the app, or pick a portal below");
            binding.tvSourceStatus.setText("All-in-app playback ready");
            binding.ivHomeArtwork.setImageResource(R.drawable.ic_music_note);
            binding.btnHomePlayPause.setVisibility(View.GONE);
            return;
        }

        binding.tvHomeSourceBadge.setText(np.sourceLabel.toUpperCase(java.util.Locale.US));
        binding.tvHomeTrackTitle.setText(np.title);
        binding.tvHomeTrackArtist.setText(np.artist);
        binding.tvSourceStatus.setText("Playing via " + np.sourceLabel);

        if (np.artwork != null) {
            binding.ivHomeArtwork.setImageBitmap(np.artwork);
        } else if (!np.artworkUri.isEmpty()) {
            ArtworkLoader.loadInto(requireContext(), np.artworkUri, binding.ivHomeArtwork);
        } else {
            binding.ivHomeArtwork.setImageResource(R.drawable.ic_music_note);
        }

        binding.btnHomePlayPause.setVisibility(View.VISIBLE);
        binding.btnHomePlayPause.setImageResource(np.isPlaying() ? R.drawable.ic_pause : R.drawable.ic_play);
        binding.btnHomePlayPause.setEnabled(np.isPlaying() ? np.canPause : np.canPlay);
    }

    private void handleSavedTrackClick(@NonNull TrackEntity track) {
        if (!track.uri.isEmpty()) {
            coordinator.playLocalTrack(track);
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openFullPlayer();
            }
        } else if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).openInAppBrowser("https://music.youtube.com/search?q=" + android.net.Uri.encode(track.title + " " + track.artist));
        }
    }

    private int getContextualGreeting() {
        int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (hour < 12) return R.string.greeting_morning;
        if (hour < 17) return R.string.greeting_afternoon;
        return R.string.greeting_evening;
    }

    private void applySystemInsets() {
        final int baseTop = binding.homeContent.getPaddingTop();
        final int baseBottom = binding.homeContent.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(binding.homeContent, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(v.getPaddingLeft(), baseTop + bars.top, v.getPaddingRight(), baseBottom + bars.bottom);
            return insets;
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
