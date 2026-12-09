package com.dakshdeep.bravemusic.ui.library;

import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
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
import com.dakshdeep.bravemusic.data.local.PlaylistEntity;
import com.dakshdeep.bravemusic.data.local.PlaylistEntryEntity;
import com.dakshdeep.bravemusic.data.local.TrackEntity;
import com.dakshdeep.bravemusic.data.repository.LibraryRepository;
import com.dakshdeep.bravemusic.data.repository.LocalMediaScanner;
import com.dakshdeep.bravemusic.databinding.FragmentLibraryBinding;
import com.dakshdeep.bravemusic.playback.PlaybackCoordinator;
import com.dakshdeep.bravemusic.ui.home.PortalCardAdapter;
import com.dakshdeep.bravemusic.ui.video.NativeVideoActivity;

import java.util.ArrayList;
import java.util.List;

public class LibraryFragment extends Fragment {

    private static final String STATE_FILTER_ID = "library_filter_id";

    private FragmentLibraryBinding binding;
    private LibraryRepository libraryRepository;
    private LocalMediaScanner mediaScanner;
    private PlaybackCoordinator coordinator;
    private int selectedChipId = R.id.chip_lib_all;
    private List<PlaylistEntity> currentPlaylists = new ArrayList<>();

    private final ActivityResultLauncher<String> audioPermLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), g -> mediaScanner.refreshAll());

    private final ActivityResultLauncher<String> videoPermLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), g -> mediaScanner.refreshAll());

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentLibraryBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        libraryRepository = LibraryRepository.getInstance(requireContext());
        mediaScanner = LocalMediaScanner.getInstance(requireContext());
        coordinator = PlaybackCoordinator.getInstance(requireContext());

        applySystemInsets();

        if (savedInstanceState != null) {
            selectedChipId = savedInstanceState.getInt(STATE_FILTER_ID, R.id.chip_lib_all);
        }

        binding.btnOpenSettings.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openSettings();
            }
        });

        binding.chipGroupLibraryFilter.check(selectedChipId);
        binding.chipGroupLibraryFilter.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (!checkedIds.isEmpty()) {
                selectedChipId = checkedIds.get(0);
                applyCategoryFilter();
            }
        });
        applyCategoryFilter();

        // Local Audio
        TrackListAdapter localAdapter = new TrackListAdapter(false, null);
        localAdapter.setOnTrackClickListener((track, pos) -> {
            List<TrackEntity> list = localAdapter.getItems();
            if (!list.isEmpty()) {
                coordinator.playQueue(list, pos);
                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).openFullPlayer();
                }
            }
        });
        localAdapter.setOnAddClickListener(this::promptAddToPlaylist);
        binding.rvLocalSongs.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvLocalSongs.setAdapter(localAdapter);

        binding.btnLibScanAudio.setOnClickListener(v ->
                audioPermLauncher.launch(LocalMediaScanner.getRequiredAudioPermission())
        );
        binding.btnLibPlayAllLocal.setOnClickListener(v -> {
            List<TrackEntity> list = localAdapter.getItems();
            if (!list.isEmpty()) {
                coordinator.playQueue(list, 0);
                if (getActivity() instanceof MainActivity) {
                    ((MainActivity) getActivity()).openFullPlayer();
                }
            }
        });

        mediaScanner.getLocalAudioTracks().observe(getViewLifecycleOwner(), tracks -> {
            boolean granted = mediaScanner.isAudioPermissionGranted();
            boolean hasTracks = tracks != null && !tracks.isEmpty();
            localAdapter.submitList(tracks);
            if (!granted) {
                binding.cardLibLocalPermission.setVisibility(View.VISIBLE);
                binding.tvLibLocalStatus.setText("Allow audio permission to list and play music stored on your phone.");
                binding.btnLibScanAudio.setVisibility(View.VISIBLE);
                binding.rvLocalSongs.setVisibility(View.GONE);
                binding.btnLibPlayAllLocal.setVisibility(View.GONE);
            } else if (!hasTracks) {
                binding.cardLibLocalPermission.setVisibility(View.VISIBLE);
                binding.tvLibLocalStatus.setText("No local audio files detected on this device.");
                binding.btnLibScanAudio.setVisibility(View.GONE);
                binding.rvLocalSongs.setVisibility(View.GONE);
                binding.btnLibPlayAllLocal.setVisibility(View.GONE);
            } else {
                binding.cardLibLocalPermission.setVisibility(View.GONE);
                binding.rvLocalSongs.setVisibility(View.VISIBLE);
                binding.btnLibPlayAllLocal.setVisibility(View.VISIBLE);
            }
        });

        // Playlists
        PlaylistAdapter playlistAdapter = new PlaylistAdapter(new PlaylistAdapter.Listener() {
            @Override
            public void onOpenPlaylist(@NonNull PlaylistEntity playlist) {
                openPlaylistDialog(playlist);
            }

            @Override
            public void onDeletePlaylist(@NonNull PlaylistEntity playlist) {
                new AlertDialog.Builder(requireContext())
                        .setTitle("Delete Playlist")
                        .setMessage("Delete \"" + playlist.name + "\"?")
                        .setPositiveButton("Delete", (d, w) -> libraryRepository.deletePlaylist(playlist.playlistId))
                        .setNegativeButton("Cancel", null)
                        .show();
            }
        });
        binding.rvPlaylists.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvPlaylists.setAdapter(playlistAdapter);
        binding.btnNewPlaylist.setOnClickListener(v -> showCreatePlaylistDialog());

        libraryRepository.getAllPlaylists().observe(getViewLifecycleOwner(), playlists -> {
            currentPlaylists = playlists != null ? playlists : new ArrayList<>();
            playlistAdapter.submitList(currentPlaylists);
            boolean empty = currentPlaylists.isEmpty();
            binding.tvEmptyPlaylists.setVisibility(empty ? View.VISIBLE : View.GONE);
            binding.rvPlaylists.setVisibility(empty ? View.GONE : View.VISIBLE);
        });

        // Favourites
        TrackListAdapter favAdapter = new TrackListAdapter(true, track ->
                libraryRepository.removeFavourite(track.trackId)
        );
        favAdapter.setOnTrackClickListener((track, pos) -> handleSavedTrackClick(track));
        binding.rvFavourites.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvFavourites.setAdapter(favAdapter);

        libraryRepository.getFavourites().observe(getViewLifecycleOwner(), list -> {
            favAdapter.submitList(list);
            int count = list == null ? 0 : list.size();
            binding.tvFavsCount.setText(String.valueOf(count));
            binding.tvEmptyFavs.setVisibility(count == 0 ? View.VISIBLE : View.GONE);
            binding.rvFavourites.setVisibility(count == 0 ? View.GONE : View.VISIBLE);
        });

        // Bookmarks / Web Portals
        PortalCardAdapter portalAdapter = new PortalCardAdapter(bm -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openInAppBrowser(bm.url);
            }
        });
        binding.rvLibraryBookmarks.setLayoutManager(
                new LinearLayoutManager(requireContext(), LinearLayoutManager.HORIZONTAL, false)
        );
        binding.rvLibraryBookmarks.setAdapter(portalAdapter);
        libraryRepository.getAllBookmarks().observe(getViewLifecycleOwner(), portalAdapter::submitList);

        // Local Videos
        VideoListAdapter videoAdapter = new VideoListAdapter(video -> {
            Intent intent = new Intent(requireContext(), NativeVideoActivity.class);
            intent.putExtra(NativeVideoActivity.EXTRA_URI, video.uri);
            intent.putExtra(NativeVideoActivity.EXTRA_TITLE, video.title);
            startActivity(intent);
        });
        binding.rvLocalVideos.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvLocalVideos.setAdapter(videoAdapter);
        binding.btnScanVideos.setOnClickListener(v ->
                videoPermLauncher.launch(LocalMediaScanner.getRequiredVideoPermission())
        );

        mediaScanner.getLocalVideos().observe(getViewLifecycleOwner(), videos -> {
            boolean hasVideos = videos != null && !videos.isEmpty();
            videoAdapter.submitList(videos);
            binding.tvEmptyVideos.setVisibility(hasVideos ? View.GONE : View.VISIBLE);
            binding.rvLocalVideos.setVisibility(hasVideos ? View.VISIBLE : View.GONE);
            if (mediaScanner.isVideoPermissionGranted() && !hasVideos) {
                binding.tvEmptyVideos.setText("No local video files found on this device.");
            }
        });

        // History
        TrackListAdapter historyAdapter = new TrackListAdapter(false, null);
        historyAdapter.setOnTrackClickListener((track, pos) -> handleSavedTrackClick(track));
        binding.rvHistory.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvHistory.setAdapter(historyAdapter);

        libraryRepository.getRecentHistory().observe(getViewLifecycleOwner(), list -> {
            historyAdapter.submitList(list);
            boolean empty = list == null || list.isEmpty();
            binding.tvEmptyHistory.setVisibility(empty ? View.VISIBLE : View.GONE);
            binding.rvHistory.setVisibility(empty ? View.GONE : View.VISIBLE);
        });

        binding.btnClearHistory.setOnClickListener(v ->
                new AlertDialog.Builder(requireContext())
                        .setTitle("Clear Listening History")
                        .setMessage("Remove all recorded listening history? Favourites and playlists will be kept.")
                        .setPositiveButton("Clear", (d, w) -> libraryRepository.clearHistoryOnly())
                        .setNegativeButton("Cancel", null)
                        .show()
        );

        mediaScanner.refreshAll();
    }

    private void showCreatePlaylistDialog() {
        EditText input = new EditText(requireContext());
        input.setHint("Playlist name");
        input.setPadding(48, 32, 48, 16);
        new AlertDialog.Builder(requireContext())
                .setTitle("Create Playlist")
                .setView(input)
                .setPositiveButton("Create", (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (!name.isEmpty()) {
                        libraryRepository.createPlaylist(name);
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void promptAddToPlaylist(@NonNull TrackEntity track) {
        if (currentPlaylists.isEmpty()) {
            showCreatePlaylistDialog();
            Toast.makeText(requireContext(), "Create a playlist first, then tap + to add tracks.", Toast.LENGTH_SHORT).show();
            return;
        }
        String[] names = new String[currentPlaylists.size()];
        for (int i = 0; i < currentPlaylists.size(); i++) {
            names[i] = currentPlaylists.get(i).name;
        }
        new AlertDialog.Builder(requireContext())
                .setTitle("Add \"" + track.title + "\" to:")
                .setItems(names, (d, which) -> {
                    PlaylistEntity selected = currentPlaylists.get(which);
                    libraryRepository.addTrackToPlaylist(selected.playlistId, track);
                    Toast.makeText(requireContext(), "Added to " + selected.name, Toast.LENGTH_SHORT).show();
                })
                .show();
    }

    private void openPlaylistDialog(@NonNull PlaylistEntity playlist) {
        libraryRepository.getPlaylistEntries(playlist.playlistId).observe(getViewLifecycleOwner(), entries -> {
            if (!isAdded()) return;
            if (entries == null) entries = new ArrayList<>();
            String[] labels = new String[entries.size()];
            final List<TrackEntity> playable = new ArrayList<>();
            for (int i = 0; i < entries.size(); i++) {
                PlaylistEntryEntity e = entries.get(i);
                labels[i] = (i + 1) + ". " + e.title + " — " + e.artist;
                playable.add(new TrackEntity(
                        e.trackId, e.title, e.artist, e.album, e.durationMs,
                        requireContext().getPackageName(), e.addedAt, e.uri, e.artworkUri, e.sourceType
                ));
            }
            AlertDialog.Builder builder = new AlertDialog.Builder(requireContext())
                    .setTitle(playlist.name + " (" + entries.size() + " tracks)");
            if (entries.isEmpty()) {
                builder.setMessage("This playlist is empty. Tap + next to any song in your Library to add tracks.");
            } else {
                builder.setItems(labels, (d, idx) -> {
                    coordinator.playQueue(playable, idx);
                    if (getActivity() instanceof MainActivity) {
                        ((MainActivity) getActivity()).openFullPlayer();
                    }
                });
                builder.setPositiveButton("Play All", (d, w) -> {
                    coordinator.playQueue(playable, 0);
                    if (getActivity() instanceof MainActivity) {
                        ((MainActivity) getActivity()).openFullPlayer();
                    }
                });
            }
            builder.setNeutralButton("Rename", (d, w) -> {
                EditText input = new EditText(requireContext());
                input.setText(playlist.name);
                input.setPadding(48, 32, 48, 16);
                new AlertDialog.Builder(requireContext())
                        .setTitle("Rename Playlist")
                        .setView(input)
                        .setPositiveButton("Save", (d2, w2) -> {
                            String n = input.getText().toString().trim();
                            if (!n.isEmpty()) libraryRepository.renamePlaylist(playlist.playlistId, n);
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            });
            builder.setNegativeButton("Close", null);
            builder.show();
            // Remove observer right after opening dialog so subsequent Room updates don't reopen dialogs
            libraryRepository.getPlaylistEntries(playlist.playlistId).removeObservers(getViewLifecycleOwner());
        });
    }

    private void handleSavedTrackClick(@NonNull TrackEntity track) {
        if (!track.uri.isEmpty()) {
            coordinator.playLocalTrack(track);
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openFullPlayer();
            }
        } else if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).openInAppBrowser(
                    "https://music.youtube.com/search?q=" + Uri.encode(track.title + " " + track.artist)
            );
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_FILTER_ID, selectedChipId);
    }

    private void applyCategoryFilter() {
        if (binding == null) return;
        boolean showAll = selectedChipId == R.id.chip_lib_all;
        binding.sectionLocalAudio.setVisibility(showAll || selectedChipId == R.id.chip_lib_local ? View.VISIBLE : View.GONE);
        binding.sectionPlaylists.setVisibility(showAll || selectedChipId == R.id.chip_lib_playlists ? View.VISIBLE : View.GONE);
        binding.sectionFavourites.setVisibility(showAll || selectedChipId == R.id.chip_lib_favourites ? View.VISIBLE : View.GONE);
        binding.sectionBookmarks.setVisibility(showAll || selectedChipId == R.id.chip_lib_bookmarks ? View.VISIBLE : View.GONE);
        binding.sectionVideos.setVisibility(showAll || selectedChipId == R.id.chip_lib_videos ? View.VISIBLE : View.GONE);
        binding.sectionHistory.setVisibility(showAll || selectedChipId == R.id.chip_lib_history ? View.VISIBLE : View.GONE);
    }

    private void applySystemInsets() {
        final int baseTop = binding.libraryContent.getPaddingTop();
        final int baseBottom = binding.libraryContent.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(binding.libraryContent, (v, insets) -> {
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
